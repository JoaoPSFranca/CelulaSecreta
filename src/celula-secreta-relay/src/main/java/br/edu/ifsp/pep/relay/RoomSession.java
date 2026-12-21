package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ChallengeValidator;
import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolException;
import br.edu.ifsp.pep.protocol.SeqReplayBuffer;
import org.java_websocket.WebSocket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Coordena ciclo de vida, assentos ({@link RoomSeat}), replay via {@link SeqReplayBuffer}
 * e delegação das máquinas de estado para {@link Phase1RoomHandler} e {@link ChallengeRoomHandler}.
 * <p>
 * Regra de segurança: nunca registrar {@code resumeToken} ou carta secreta em logs.
 */
public final class RoomSession {

    public static final String ROLE_HOST = "HOST";
    public static final String ROLE_GUEST = "GUEST";

    private static final Logger LOG = LoggerFactory.getLogger(RoomSession.class);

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

        default void sendRaw(WebSocket socket, String encodedJson) {
            throw new UnsupportedOperationException("sendRaw não suportado por este EnvelopeSender.");
        }
    }

    private final String roomCode;
    private final RelayConfig config;
    private final MessageCodec codec;
    private final EnvelopeSender sender;
    private final ScheduledExecutorService scheduler;
    private final Runnable onRoomClosed;
    private final Phase1RoomHandler phase1Handler = new Phase1RoomHandler();
    private final ChallengeRoomHandler challengeHandler;
    private final long createdAtMs;

    private final RoomSeat host;
    private RoomSeat guest;

    private Phase phase = Phase.WAITING_FOR_GUEST;
    private long lastActivityMs;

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
        this.challengeHandler = new ChallengeRoomHandler(roomCode);
        this.createdAtMs = System.currentTimeMillis();
        this.lastActivityMs = this.createdAtMs;
        this.host = new RoomSeat(roomCode, ROLE_HOST, RoomCodeGenerator.generateResumeToken(), hostSocket, config.ringBufferSize());
    }

    public String getRoomCode() { return roomCode; }
    public String getHostResumeToken() { return host.resumeToken; }
    public synchronized Phase getPhase() { return phase; }

    public synchronized boolean isExpired(long nowMs) {
        if (phase == Phase.CLOSED) {
            return true;
        }
        long elapsed = phase == Phase.WAITING_FOR_GUEST ? (nowMs - createdAtMs) : (nowMs - lastActivityMs);
        long limit = phase == Phase.WAITING_FOR_GUEST ? config.waitingTtl().toMillis() : config.idleTtl().toMillis();
        return elapsed >= limit;
    }

    public synchronized String joinGuest(WebSocket guestSocket) {
        if (phase == Phase.CLOSED) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala encerrada ou inexistente.");
        }
        if (guest != null) {
            throw new ProtocolException(ErrorCode.ROOM_FULL, "A sala já está cheia.");
        }

        String guestToken = RoomCodeGenerator.generateResumeToken();
        this.guest = new RoomSeat(roomCode, ROLE_GUEST, guestToken, guestSocket, config.ringBufferSize());
        String startingRole = RoomCodeGenerator.pickStartingRole();
        this.phase1Handler.start(startingRole);
        this.phase = Phase.PHASE1_ACTIVE;
        touch();

        guest.sendControl(sender, new NetPayload.PeerJoined(ROLE_GUEST, roomCode, guestToken));
        NetPayload.RoomReady ready = new NetPayload.RoomReady(startingRole, roomCode);
        host.sendControl(sender, ready);
        guest.sendControl(sender, ready);

        LOG.info("Sala {}: GUEST conectado (startingRole={}).", roomCode, startingRole);
        return guestToken;
    }

    public synchronized String resume(WebSocket newSocket, NetPayload.ResumeRoom request) {
        if (phase == Phase.CLOSED) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala encerrada ou inexistente.");
        }
        RoomSeat seat = findSeatByToken(request.resumeToken());
        if (seat == null) {
            throw new ProtocolException(ErrorCode.INVALID_TOKEN, "Token de retomada inválido.");
        }

        seat.reattach(newSocket);
        touch();

        SeqReplayBuffer.ReplayResult replay = seat.seqBuffer.replayAfter(request.lastReceivedSeq());
        boolean resyncNeeded = replay.resyncRequired();
        if (!resyncNeeded) {
            NetPayload.SessionResumed resumed = new NetPayload.SessionResumed(
                    roomCode, seat.role, seat.seqBuffer.getLastInboundSeq(), replay.events());
            NetEnvelope env = NetEnvelope.control(roomCode, seat.seqBuffer.getLastInboundSeq(), null, resumed);
            try {
                sender.sendRaw(newSocket, codec.encode(env));
            } catch (ProtocolException e) {
                if (e.getCode() == ErrorCode.PAYLOAD_TOO_LARGE) {
                    resyncNeeded = true;
                } else {
                    throw e;
                }
            } catch (UnsupportedOperationException ignored) {
                sender.send(newSocket, env);
            }
        }

        if (resyncNeeded) {
            seat.seqBuffer.clearOverflow();
            seat.sendControl(sender, new NetPayload.StateResyncRequired("Buffer de reenvio expirado ou excedeu limite de tamanho."));
            LOG.warn("Sala {}: {} exigiu resync na retomada.", roomCode, seat.role);
        } else {
            LOG.info("Sala {}: {} retomou sessão ({} evento(s) reenviados).", roomCode, seat.role, replay.events().size());
        }

        RoomSeat other = otherSeat(seat);
        if (other != null) {
            other.sendControl(sender, new NetPayload.PeerReconnected(seat.role));
        }
        return seat.role;
    }

    public synchronized void handleEnvelope(WebSocket conn, String boundRole, NetEnvelope envelope) {
        if (phase == Phase.CLOSED) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala encerrada ou inexistente.");
        }
        RoomSeat from = seatForRole(boundRole);
        if (from == null || !from.ownsSession(conn, envelope.resumeToken())) {
            throw new ProtocolException(ErrorCode.INVALID_TOKEN, "Sessão ou token inválido.");
        }

        touch();
        from.seqBuffer.ackOutbound(envelope.lastAckSeq());

        NetPayload payload = envelope.payload();
        RoomSeat other = otherSeat(from);
        if (payload instanceof NetPayload.LeaveRoom leave) {
            LOG.info("Sala {}: {} saiu voluntariamente.", roomCode, from.role);
            if (other != null) {
                other.sendControl(sender, new NetPayload.PeerDisconnected(from.role, leave.reason()));
            }
            closeRoom();
            return;
        }

        if (envelope.seq() <= 0) {
            throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Eventos de jogo exigem seq > 0.");
        }
        if (envelope.seq() <= from.seqBuffer.getLastInboundSeq()) {
            return; // Duplicata já processada
        }

        dispatchGamePayload(from, other, envelope.seq(), payload);
    }

    private void dispatchGamePayload(RoomSeat from, RoomSeat other, long seq, NetPayload payload) {
        switch (payload) {
            case NetPayload.AskQuestion ask -> {
                phase1Handler.handleAskQuestion(phase, from.role);
                acceptAndForward(from, other, seq, ask);
            }
            case NetPayload.AnswerQuestion answer -> {
                phase1Handler.handleAnswerQuestion(phase, from.role);
                acceptAndForward(from, other, seq, answer);
            }
            case NetPayload.GuessCard guess -> {
                phase1Handler.handleGuessCard(phase, from.role);
                acceptAndForward(from, other, seq, guess);
            }
            case NetPayload.GuessResult result -> {
                phase1Handler.handleGuessResult(phase, from.role);
                this.phase = Phase.PHASE1_FINISHED;
                acceptAndForward(from, other, seq, result);
            }
            case NetPayload.ChallengeRequest req -> {
                ChallengeRoomHandler.RequestAction action = challengeHandler.handleRequest(phase, from.role, req);
                from.seqBuffer.acceptInbound(seq);
                this.phase = Phase.CHALLENGE_PENDING;
                if (action.forwardToOther() && other != null) {
                    other.sendGameEvent(sender, req);
                }
            }
            case NetPayload.ChallengeAccept accept -> {
                NetPayload.ChallengeSetup setup = challengeHandler.handleAccept(phase, from.role, accept);
                from.seqBuffer.acceptInbound(seq);
                if (setup != null) {
                    this.phase = Phase.CHALLENGE_ACTIVE;
                    host.sendGameEvent(sender, setup);
                    guest.sendGameEvent(sender, setup);
                }
            }
            case NetPayload.ChallengeDecline decline -> {
                challengeHandler.handleDecline(phase, from.role);
                this.phase = Phase.PHASE1_FINISHED;
                acceptAndForward(from, other, seq, decline);
            }
            case NetPayload.ChallengeCancel cancel -> {
                challengeHandler.handleCancel(phase);
                this.phase = Phase.PHASE1_FINISHED;
                acceptAndForward(from, other, seq, cancel);
            }
            case NetPayload.ChallengeSubmit submit -> {
                ChallengeValidator.ChallengeOutcome outcome = challengeHandler.handleSubmit(phase, from.role, submit);
                from.seqBuffer.acceptInbound(seq);
                if (outcome != null) {
                    this.phase = Phase.CHALLENGE_FINISHED;
                    host.sendGameEvent(sender, outcome.resultForA());
                    guest.sendGameEvent(sender, outcome.resultForB());
                }
            }
            case NetPayload.GameAborted aborted -> {
                acceptAndForward(from, other, seq, aborted);
                LOG.info("Sala {}: {} abortou a partida.", roomCode, from.role);
                closeRoom();
            }
            default -> throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "Tipo de payload não permitido nesta operação.");
        }
    }

    public synchronized void handleDisconnect(WebSocket closingSocket, String boundRole, String reason) {
        if (phase == Phase.CLOSED) {
            return;
        }
        RoomSeat seat = seatForRole(boundRole);
        if (seat == null || seat.socket != closingSocket) {
            return;
        }

        seat.detach();
        touch();

        int graceSeconds = Math.max(1, (int) Math.ceil(config.graceWindow().toMillis() / 1000.0));
        RoomSeat other = otherSeat(seat);
        if (other != null) {
            other.sendControl(sender, new NetPayload.PeerReconnecting(seat.role, graceSeconds));
        }

        seat.cancelGraceTask();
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
        host.sendControl(sender, msg);
        if (guest != null) {
            guest.sendControl(sender, msg);
        }
        closeRoom();
    }

    public synchronized void forceShutdown() {
        if (phase == Phase.CLOSED) {
            return;
        }
        cancelAllGraceTasks();
        phase = Phase.CLOSED;
    }

    private void onGraceExpired(String role, String reason) {
        boolean notify = false;
        synchronized (this) {
            if (phase == Phase.CLOSED) {
                return;
            }
            RoomSeat seat = seatForRole(role);
            if (seat == null || seat.connected) {
                return;
            }
            LOG.info("Sala {}: janela de reconexão expirada para {}.", roomCode, role);
            RoomSeat other = otherSeat(seat);
            if (other != null) {
                other.sendControl(sender, new NetPayload.PeerDisconnected(role, reason));
            }
            cancelAllGraceTasks();
            phase = Phase.CLOSED;
            notify = true;
        }
        if (notify) {
            onRoomClosed.run();
        }
    }

    private void closeRoom() {
        if (phase == Phase.CLOSED) {
            return;
        }
        cancelAllGraceTasks();
        phase = Phase.CLOSED;
        onRoomClosed.run();
    }

    private void acceptAndForward(RoomSeat from, RoomSeat other, long seq, NetPayload payload) {
        from.seqBuffer.acceptInbound(seq);
        if (other != null) {
            other.sendGameEvent(sender, payload);
        }
    }

    private RoomSeat findSeatByToken(String token) {
        if (host.matchesToken(token)) {
            return host;
        }
        return (guest != null && guest.matchesToken(token)) ? guest : null;
    }

    private RoomSeat seatForRole(String role) {
        if (ROLE_HOST.equals(role)) {
            return host;
        }
        return ROLE_GUEST.equals(role) ? guest : null;
    }

    private RoomSeat otherSeat(RoomSeat seat) {
        return seat == host ? guest : host;
    }

    private void cancelAllGraceTasks() {
        host.cancelGraceTask();
        if (guest != null) {
            guest.cancelGraceTask();
        }
    }

    private void touch() {
        this.lastActivityMs = System.currentTimeMillis();
    }
}
