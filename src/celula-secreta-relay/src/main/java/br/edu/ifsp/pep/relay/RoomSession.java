package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ChallengeValidator;
import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import br.edu.ifsp.pep.protocol.ProtocolException;
import org.java_websocket.WebSocket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Estado sincronizado de uma sala com dois assentos (HOST e GUEST),
 * sequenciamento independente por peer, ring buffer de replay e validação autoritativa da Fase 2.
 * <p>
 * Regra de segurança: nunca registrar {@code resumeToken} ou carta secreta em logs.
 */
public final class RoomSession {

    public static final String ROLE_HOST = "HOST";
    public static final String ROLE_GUEST = "GUEST";

    private static final Logger LOG = LoggerFactory.getLogger(RoomSession.class);
    private static final ChallengeValidator VALIDATOR = new ChallengeValidator();

    public enum Phase {
        WAITING_FOR_GUEST,
        PHASE1_ACTIVE,
        PHASE1_FINISHED,
        CHALLENGE_PENDING,
        CHALLENGE_ACTIVE,
        CHALLENGE_FINISHED,
        CLOSED
    }

    @FunctionalInterface
    public interface EnvelopeSender {
        void send(WebSocket socket, NetEnvelope envelope);
    }

    private static final class SeatState {
        final String role;
        final String resumeToken;
        WebSocket socket;
        boolean connected;
        long nextOutboundSeq = 1L;
        long lastInboundSeq = 0L;
        long peerAckedOutboundSeq = 0L;
        boolean overflowed = false;
        final Deque<NetEnvelope> outboundBuffer = new ArrayDeque<>();
        ScheduledFuture<?> graceTask;

        SeatState(String role, String resumeToken, WebSocket socket) {
            this.role = role;
            this.resumeToken = resumeToken;
            this.socket = socket;
            this.connected = socket != null;
        }
    }

    private final String roomCode;
    private final RelayConfig config;
    private final MessageCodec codec;
    private final EnvelopeSender sender;
    private final ScheduledExecutorService scheduler;
    private final Runnable onRoomClosed;
    private final long createdAtMs;

    private final SeatState host;
    private SeatState guest;

    private Phase phase = Phase.WAITING_FOR_GUEST;
    private String startingRole;
    private long lastActivityMs;

    // Estado da Fase 2 (autoridade do servidor)
    private String challengeRequester;
    private boolean challengeCronometrado;
    private NetPayload.ChallengeSetup currentChallengeSetup;
    private long challengeStartNanos;
    private ChallengeValidator.EvaluatedSubmission hostChallengeEval;
    private ChallengeValidator.EvaluatedSubmission guestChallengeEval;

    public RoomSession(
            String roomCode,
            WebSocket hostSocket,
            RelayConfig config,
            MessageCodec codec,
            EnvelopeSender sender,
            ScheduledExecutorService scheduler,
            Runnable onRoomClosed
    ) {
        this.roomCode = Objects.requireNonNull(roomCode, "roomCode");
        this.config = Objects.requireNonNull(config, "config");
        this.codec = Objects.requireNonNull(codec, "codec");
        this.sender = Objects.requireNonNull(sender, "sender");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.onRoomClosed = Objects.requireNonNull(onRoomClosed, "onRoomClosed");
        this.createdAtMs = System.currentTimeMillis();
        this.lastActivityMs = this.createdAtMs;
        this.host = new SeatState(ROLE_HOST, RoomCodeGenerator.generateResumeToken(), hostSocket);
    }

    public String getRoomCode() {
        return roomCode;
    }

    public String getHostResumeToken() {
        return host.resumeToken;
    }

    public synchronized Phase getPhase() {
        return phase;
    }

    public synchronized long getCreatedAtMs() {
        return createdAtMs;
    }

    public synchronized long getLastActivityMs() {
        return lastActivityMs;
    }

    public synchronized boolean isExpired(long nowMs) {
        if (phase == Phase.CLOSED) {
            return true;
        }
        if (phase == Phase.WAITING_FOR_GUEST) {
            return (nowMs - createdAtMs) >= config.waitingTtl().toMillis();
        }
        return (nowMs - lastActivityMs) >= config.idleTtl().toMillis();
    }

    /**
     * Tenta ocupar o assento GUEST. Lança {@link ProtocolException} com {@link ErrorCode#ROOM_FULL}
     * ou {@link ErrorCode#ROOM_NOT_FOUND} se indisponível.
     *
     * @return token de retomada gerado exclusivamente para o GUEST.
     */
    public synchronized String joinGuest(WebSocket guestSocket) {
        if (phase == Phase.CLOSED) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala encerrada ou inexistente.");
        }
        if (guest != null) {
            throw new ProtocolException(ErrorCode.ROOM_FULL, "A sala já está cheia.");
        }

        String guestToken = RoomCodeGenerator.generateResumeToken();
        this.guest = new SeatState(ROLE_GUEST, guestToken, guestSocket);
        this.startingRole = RoomCodeGenerator.pickStartingRole();
        this.phase = Phase.PHASE1_ACTIVE;
        touch();

        sendControl(guest, new NetPayload.PeerJoined(ROLE_GUEST, roomCode, guestToken));
        NetPayload.RoomReady ready = new NetPayload.RoomReady(startingRole, roomCode);
        sendControl(host, ready);
        sendControl(guest, ready);

        LOG.info("Sala {}: GUEST conectado (startingRole={}).", roomCode, startingRole);
        return guestToken;
    }

    /**
     * Reatacha um peer desconectado validando {@code resumeToken} em tempo constante e
     * reenviando eventos pendentes do ring buffer.
     *
     * @return papel ({@code HOST} ou {@code GUEST}) atribuído à sessão retomada.
     */
    public synchronized String resume(WebSocket newSocket, NetPayload.ResumeRoom request) {
        if (phase == Phase.CLOSED) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala encerrada ou inexistente.");
        }

        SeatState seat = findSeatByToken(request.resumeToken());
        if (seat == null) {
            throw new ProtocolException(ErrorCode.INVALID_TOKEN, "Token de retomada inválido.");
        }

        cancelGraceTask(seat);
        WebSocket previous = seat.socket;
        seat.socket = newSocket;
        seat.connected = true;
        touch();

        if (previous != null && previous != newSocket && previous.isOpen()) {
            try {
                previous.close(1000, "Session resumed");
            } catch (RuntimeException ignored) {
                // Socket antigo já em encerramento
            }
        }

        ackOutbound(seat, request.lastReceivedSeq());

        boolean gap = seat.overflowed;
        if (!gap && !seat.outboundBuffer.isEmpty()) {
            long oldestSeq = seat.outboundBuffer.peekFirst().seq();
            if (request.lastReceivedSeq() < oldestSeq - 1L) {
                gap = true;
            }
        } else if (!gap && request.lastReceivedSeq() < seat.nextOutboundSeq - 1L) {
            // Buffer vazio mas havia eventos não confirmados
            gap = true;
        }

        List<NetEnvelope> toReplay = new ArrayList<>();
        if (!gap) {
            for (NetEnvelope env : seat.outboundBuffer) {
                if (env.seq() > request.lastReceivedSeq()) {
                    toReplay.add(env);
                }
            }
        }

        boolean resyncNeeded = gap;
        if (!resyncNeeded) {
            NetPayload.SessionResumed resumed = new NetPayload.SessionResumed(
                    roomCode,
                    seat.role,
                    seat.lastInboundSeq,
                    toReplay
            );
            NetEnvelope env = NetEnvelope.control(roomCode, seat.lastInboundSeq, null, resumed);
            try {
                // Verifica se o replay cabe no limite de frame antes de enviar
                codec.encode(env);
                sender.send(newSocket, env);
            } catch (ProtocolException e) {
                if (e.getCode() == ErrorCode.PAYLOAD_TOO_LARGE) {
                    resyncNeeded = true;
                } else {
                    throw e;
                }
            }
        }

        if (resyncNeeded) {
            seat.overflowed = false;
            sendControl(seat, new NetPayload.StateResyncRequired("Buffer de reenvio expirado ou excedeu limite de tamanho."));
            LOG.warn("Sala {}: {} exigiu resync na retomada.", roomCode, seat.role);
        } else {
            LOG.info("Sala {}: {} retomou sessão ({} evento(s) reenviados).", roomCode, seat.role, toReplay.size());
        }

        SeatState other = otherSeat(seat);
        if (other != null && other.connected) {
            sendControl(other, new NetPayload.PeerReconnected(seat.role));
        }

        return seat.role;
    }

    /**
     * Processa mensagens de jogo ou {@link NetPayload.LeaveRoom} de um peer já vinculado.
     */
    public synchronized void handleEnvelope(WebSocket conn, String boundRole, NetEnvelope envelope) {
        if (phase == Phase.CLOSED) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala encerrada ou inexistente.");
        }

        SeatState from = seatForRole(boundRole);
        if (from == null || from.socket != conn) {
            throw new ProtocolException(ErrorCode.INVALID_TOKEN, "Conexão não vinculada à sessão.");
        }
        if (!tokenEquals(from.resumeToken, envelope.resumeToken())) {
            throw new ProtocolException(ErrorCode.INVALID_TOKEN, "Token de sessão inválido.");
        }

        touch();
        ackOutbound(from, envelope.lastAckSeq());

        NetPayload payload = envelope.payload();
        if (payload instanceof NetPayload.LeaveRoom leave) {
            handleLeave(from, leave.reason());
            return;
        }

        // Eventos de jogo exigem seq > 0 e deduplicação idempotente
        if (envelope.seq() <= 0) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Eventos de jogo exigem seq > 0.");
        }
        if (envelope.seq() <= from.lastInboundSeq) {
            return; // Duplicata já processada
        }

        SeatState other = otherSeat(from);
        switch (payload) {
            case NetPayload.AskQuestion ask -> {
                requirePhase(Phase.PHASE1_ACTIVE, "Perguntas só são permitidas durante a Fase 1.");
                from.lastInboundSeq = envelope.seq();
                forwardGameEvent(other, ask);
            }
            case NetPayload.AnswerQuestion answer -> {
                requirePhase(Phase.PHASE1_ACTIVE, "Respostas só são permitidas durante a Fase 1.");
                from.lastInboundSeq = envelope.seq();
                forwardGameEvent(other, answer);
            }
            case NetPayload.GuessCard guess -> {
                requirePhase(Phase.PHASE1_ACTIVE, "Palpites só são permitidos durante a Fase 1.");
                from.lastInboundSeq = envelope.seq();
                forwardGameEvent(other, guess);
            }
            case NetPayload.GuessResult result -> {
                requirePhase(Phase.PHASE1_ACTIVE, "Resultado de palpite inválido fora da Fase 1.");
                from.lastInboundSeq = envelope.seq();
                phase = Phase.PHASE1_FINISHED;
                forwardGameEvent(other, result);
            }
            case NetPayload.ChallengeRequest req -> handleChallengeRequest(from, other, envelope.seq(), req);
            case NetPayload.ChallengeAccept accept -> handleChallengeAccept(from, other, envelope.seq(), accept);
            case NetPayload.ChallengeDecline decline -> handleChallengeDecline(from, other, envelope.seq(), decline);
            case NetPayload.ChallengeCancel cancel -> handleChallengeCancel(from, other, envelope.seq(), cancel);
            case NetPayload.ChallengeSubmit submit -> handleChallengeSubmit(from, other, envelope.seq(), submit);
            case NetPayload.GameAborted aborted -> {
                from.lastInboundSeq = envelope.seq();
                LOG.info("Sala {}: {} abortou a partida.", roomCode, from.role);
                if (other != null) {
                    sendGameEvent(other, aborted);
                }
                closeRoom();
            }
            default -> throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Tipo de payload não permitido nesta operação.");
        }
    }

    /**
     * Marca queda abrupta de socket e inicia janela de reconexão ({@code graceWindow}).
     * Ignora encerramento de socket antigo já substituído por {@link #resume}.
     */
    public synchronized void handleDisconnect(WebSocket closingSocket, String boundRole, String reason) {
        if (phase == Phase.CLOSED) {
            return;
        }
        SeatState seat = seatForRole(boundRole);
        if (seat == null || seat.socket != closingSocket) {
            return; // Socket já substituído por reconexão
        }

        seat.socket = null;
        seat.connected = false;
        touch();

        int graceSeconds = Math.max(1, (int) Math.ceil(config.graceWindow().toMillis() / 1000.0));
        SeatState other = otherSeat(seat);
        if (other != null && other.connected) {
            sendControl(other, new NetPayload.PeerReconnecting(seat.role, graceSeconds));
        }

        cancelGraceTask(seat);
        String disconnectReason = (reason == null || reason.isBlank()) ? "Tempo limite de reconexão excedido." : reason;
        seat.graceTask = scheduler.schedule(
                () -> onGraceExpired(seat.role, disconnectReason),
                config.graceWindow().toMillis(),
                TimeUnit.MILLISECONDS
        );
        LOG.info("Sala {}: {} desconectou; aguardando reconexão por {}ms.", roomCode, seat.role, config.graceWindow().toMillis());
    }

    public synchronized void closeExpired() {
        if (phase == Phase.CLOSED) {
            return;
        }
        NetPayload.PeerDisconnected msg = new NetPayload.PeerDisconnected("SERVER", "Sala expirada por inatividade.");
        if (host.connected) {
            sendControl(host, msg);
        }
        if (guest != null && guest.connected) {
            sendControl(guest, msg);
        }
        closeRoom();
    }

    public synchronized void forceShutdown() {
        if (phase == Phase.CLOSED) {
            return;
        }
        cancelGraceTask(host);
        if (guest != null) {
            cancelGraceTask(guest);
        }
        phase = Phase.CLOSED;
    }

    private void handleLeave(SeatState from, String reason) {
        LOG.info("Sala {}: {} saiu voluntariamente.", roomCode, from.role);
        SeatState other = otherSeat(from);
        if (other != null && other.connected) {
            sendControl(other, new NetPayload.PeerDisconnected(from.role, reason));
        }
        closeRoom();
    }

    private void handleChallengeRequest(SeatState from, SeatState other, long seq, NetPayload.ChallengeRequest req) {
        if (phase == Phase.PHASE1_FINISHED || phase == Phase.CHALLENGE_FINISHED) {
            from.lastInboundSeq = seq;
            this.phase = Phase.CHALLENGE_PENDING;
            this.challengeRequester = from.role;
            this.challengeCronometrado = req.cronometrado();
            resetChallengeProgress();
            forwardGameEvent(other, req);
            return;
        }
        if (phase == Phase.CHALLENGE_PENDING) {
            if (from.role.equals(challengeRequester)) {
                throw new ProtocolException(ErrorCode.INVALID_STATE, "Você já possui uma solicitação de desafio pendente.");
            }
            // Tie-break determinístico: HOST prevalece em solicitação simultânea
            from.lastInboundSeq = seq;
            if (ROLE_HOST.equals(from.role)) {
                this.challengeRequester = ROLE_HOST;
                this.challengeCronometrado = req.cronometrado();
                forwardGameEvent(other, req);
                LOG.info("Sala {}: tie-break de CHALLENGE_REQUEST resolvido a favor do HOST.", roomCode);
            } else {
                // GUEST perde o tie-break: mantém pedido do HOST sem reencaminhar
                LOG.info("Sala {}: CHALLENGE_REQUEST simultâneo do GUEST ignorado (HOST prevalece).", roomCode);
            }
            return;
        }
        throw new ProtocolException(ErrorCode.INVALID_STATE, "Desafio não pode ser solicitado na fase " + phase + ".");
    }

    private void handleChallengeAccept(SeatState from, SeatState other, long seq, NetPayload.ChallengeAccept accept) {
        requirePhase(Phase.CHALLENGE_PENDING, "Não há solicitação de desafio pendente.");
        if (from.role.equals(challengeRequester)) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "O solicitante não pode aceitar o próprio desafio.");
        }
        from.lastInboundSeq = seq;

        NetPayload.ChallengeSetup setup = VALIDATOR.gerarSetup(10, null, challengeCronometrado);
        this.currentChallengeSetup = setup;
        this.challengeStartNanos = System.nanoTime();
        this.hostChallengeEval = null;
        this.guestChallengeEval = null;
        this.phase = Phase.CHALLENGE_ACTIVE;

        sendGameEvent(host, setup);
        sendGameEvent(guest, setup);
        LOG.info("Sala {}: Fase 2 iniciada (cronometrado={}, questoes={}).", roomCode, challengeCronometrado, setup.questoes().size());
    }

    private void handleChallengeDecline(SeatState from, SeatState other, long seq, NetPayload.ChallengeDecline decline) {
        requirePhase(Phase.CHALLENGE_PENDING, "Não há solicitação de desafio pendente.");
        if (from.role.equals(challengeRequester)) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Use CHALLENGE_CANCEL para cancelar sua própria solicitação.");
        }
        from.lastInboundSeq = seq;
        this.challengeRequester = null;
        this.phase = Phase.PHASE1_FINISHED;
        forwardGameEvent(other, decline);
    }

    private void handleChallengeCancel(SeatState from, SeatState other, long seq, NetPayload.ChallengeCancel cancel) {
        if (phase != Phase.CHALLENGE_PENDING && phase != Phase.CHALLENGE_ACTIVE) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "Nenhum desafio pendente ou ativo para cancelar.");
        }
        from.lastInboundSeq = seq;
        this.challengeRequester = null;
        resetChallengeProgress();
        this.phase = Phase.PHASE1_FINISHED;
        forwardGameEvent(other, cancel);
    }

    private void handleChallengeSubmit(SeatState from, SeatState other, long seq, NetPayload.ChallengeSubmit submit) {
        requirePhase(Phase.CHALLENGE_ACTIVE, "Submissão de desafio só é permitida durante a Fase 2.");
        if (ROLE_HOST.equals(from.role) && hostChallengeEval != null) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "HOST já submeteu as respostas do desafio.");
        }
        if (ROLE_GUEST.equals(from.role) && guestChallengeEval != null) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, "GUEST já submeteu as respostas do desafio.");
        }

        // Tempo medido no servidor prevalece quando cronometrado (anti-cheat)
        Double serverElapsed = currentChallengeSetup.cronometrado()
                ? Math.max(0.0, (System.nanoTime() - challengeStartNanos) / 1_000_000_000.0)
                : null;
        ChallengeValidator.EvaluatedSubmission evaluated = VALIDATOR.avaliarSubmissao(currentChallengeSetup, submit, serverElapsed);

        from.lastInboundSeq = seq;
        if (ROLE_HOST.equals(from.role)) {
            hostChallengeEval = evaluated;
        } else {
            guestChallengeEval = evaluated;
        }

        // Só revela gabarito/explicações quando ambos tiverem concluído
        if (hostChallengeEval != null && guestChallengeEval != null) {
            ChallengeValidator.ChallengeOutcome outcome = VALIDATOR.compararEConstruirResultadoFinal(
                    ROLE_HOST, hostChallengeEval,
                    ROLE_GUEST, guestChallengeEval
            );
            this.phase = Phase.CHALLENGE_FINISHED;
            this.challengeRequester = null;
            resetChallengeProgress();
            sendGameEvent(host, outcome.resultForA());
            sendGameEvent(guest, outcome.resultForB());
            LOG.info("Sala {}: Fase 2 concluída (vencedor={}).", roomCode, outcome.vencedorRole());
        }
    }

    private void onGraceExpired(String role, String reason) {
        boolean shouldNotifyCallback = false;
        synchronized (this) {
            if (phase == Phase.CLOSED) {
                return;
            }
            SeatState seat = seatForRole(role);
            if (seat == null || seat.connected) {
                return;
            }
            LOG.info("Sala {}: janela de reconexão expirada para {}.", roomCode, role);
            SeatState other = otherSeat(seat);
            if (other != null && other.connected) {
                sendControl(other, new NetPayload.PeerDisconnected(role, reason));
            }
            cancelGraceTask(host);
            if (guest != null) {
                cancelGraceTask(guest);
            }
            phase = Phase.CLOSED;
            shouldNotifyCallback = true;
        }
        if (shouldNotifyCallback) {
            onRoomClosed.run();
        }
    }

    private void closeRoom() {
        if (phase == Phase.CLOSED) {
            return;
        }
        cancelGraceTask(host);
        if (guest != null) {
            cancelGraceTask(guest);
        }
        phase = Phase.CLOSED;
        onRoomClosed.run();
    }

    private void resetChallengeProgress() {
        this.currentChallengeSetup = null;
        this.challengeStartNanos = 0L;
        this.hostChallengeEval = null;
        this.guestChallengeEval = null;
    }

    private void requirePhase(Phase expected, String message) {
        if (phase != expected) {
            throw new ProtocolException(ErrorCode.INVALID_STATE, message);
        }
    }

    private void forwardGameEvent(SeatState target, NetPayload payload) {
        if (target == null) {
            return;
        }
        sendGameEvent(target, payload);
    }

    private void sendControl(SeatState target, NetPayload payload) {
        if (target == null || !target.connected || target.socket == null) {
            return;
        }
        NetEnvelope envelope = NetEnvelope.control(roomCode, target.lastInboundSeq, null, payload);
        sender.send(target.socket, envelope);
    }

    private void sendGameEvent(SeatState target, NetPayload payload) {
        if (target == null) {
            return;
        }
        long seq = target.nextOutboundSeq++;
        NetEnvelope envelope = NetEnvelope.game(roomCode, seq, target.lastInboundSeq, null, payload);
        enqueueOutbound(target, envelope);
        if (target.connected && target.socket != null) {
            sender.send(target.socket, envelope);
        }
    }

    private void enqueueOutbound(SeatState target, NetEnvelope envelope) {
        while (target.outboundBuffer.size() >= config.ringBufferSize()) {
            target.outboundBuffer.pollFirst();
            target.overflowed = true;
        }
        target.outboundBuffer.addLast(envelope);
    }

    private void ackOutbound(SeatState seat, long ackSeq) {
        if (ackSeq <= seat.peerAckedOutboundSeq) {
            return;
        }
        seat.peerAckedOutboundSeq = ackSeq;
        while (!seat.outboundBuffer.isEmpty() && seat.outboundBuffer.peekFirst().seq() <= ackSeq) {
            seat.outboundBuffer.pollFirst();
        }
        if (seat.outboundBuffer.isEmpty() && seat.peerAckedOutboundSeq >= seat.nextOutboundSeq - 1L) {
            seat.overflowed = false;
        }
    }

    private SeatState findSeatByToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        if (tokenEquals(host.resumeToken, token)) {
            return host;
        }
        if (guest != null && tokenEquals(guest.resumeToken, token)) {
            return guest;
        }
        return null;
    }

    private SeatState seatForRole(String role) {
        if (ROLE_HOST.equals(role)) {
            return host;
        }
        if (ROLE_GUEST.equals(role)) {
            return guest;
        }
        return null;
    }

    private SeatState otherSeat(SeatState seat) {
        if (seat == host) {
            return guest;
        }
        return host;
    }

    private void cancelGraceTask(SeatState seat) {
        if (seat.graceTask != null) {
            seat.graceTask.cancel(false);
            seat.graceTask = null;
        }
    }

    private void touch() {
        this.lastActivityMs = System.currentTimeMillis();
    }

    private static boolean tokenEquals(String expected, String provided) {
        if (expected == null || provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8)
        );
    }
}
