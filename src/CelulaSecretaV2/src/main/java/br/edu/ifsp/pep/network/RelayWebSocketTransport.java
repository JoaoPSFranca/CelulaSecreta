package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolException;

import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Transporte multiplayer baseado em {@link java.net.http.WebSocket} + JSON tipado ({@link MessageCodec}).
 * <ul>
 *   <li>Reagrupa fragmentos de {@code onText} com limite estrito de {@link NetConfig#maxFrameBytes()}.</li>
 *   <li>Serializa envios em fila FIFO (sem sobrepor chamadas a {@code sendText}).</li>
 *   <li>Executa heartbeat {@code PING}/{@code PONG} de aplicação e reconexão via {@link ReconnectPolicy}.</li>
 *   <li>Mantém {@code seq}/{@code lastAckSeq}, ring buffer outbound ({@value #RING_BUFFER_SIZE}) e deduplicação inbound.</li>
 *   <li>Nunca registra {@code resumeToken} ou carta secreta em logs.</li>
 * </ul>
 */
public final class RelayWebSocketTransport implements GameTransport {

    public static final int RING_BUFFER_SIZE = 128;

    private static final Logger LOG = Logger.getLogger(RelayWebSocketTransport.class.getName());
    private static final long DISCONNECT_FLUSH_MS = 250L;

    private final NetConfig config;
    private final ReconnectPolicy reconnectPolicy;
    private final MessageCodec codec;
    private final ExecutorService httpExecutor;
    private final HttpClient httpClient;
    private final ScheduledExecutorService scheduler;

    private final Object lifecycleLock = new Object();
    private final Object seqLock = new Object();
    private final Object sendLock = new Object();

    private final AtomicReference<ConnectionState> state = new AtomicReference<>(ConnectionState.DISCONNECTED);
    private final AtomicLong socketEpoch = new AtomicLong(0L);

    private volatile TransportListener listener;
    private volatile WebSocket activeSocket;
    private volatile String roomCode;
    private volatile String role;
    private volatile String resumeToken;
    private volatile boolean wasInRoom;
    private volatile boolean roomReadyReceived;
    private volatile boolean closedExplicitly;
    private volatile long lastInboundActivityNanos;

    // Controle de reconexão (protegido por lifecycleLock)
    private NetPayload pendingInitialRequest;
    private long reconnectStartedNanos;
    private int reconnectAttempt;
    private ScheduledFuture<?> pingTask;
    private ScheduledFuture<?> reconnectTask;

    // Sequenciamento e replay (protegido por seqLock)
    private long nextOutboundSeq = 1L;
    private long lastReceivedSeq = 0L;
    private long lastAckedOutboundSeq = 0L;
    private final Deque<NetEnvelope> outboundBuffer = new ArrayDeque<>();

    // Fila serializada de envio (protegida por sendLock)
    private final Deque<PendingSend> sendQueue = new ArrayDeque<>();
    private boolean sendInFlight = false;
    private long sendEpoch = -1L;

    private record PendingSend(String json, Runnable afterSent) {}

    public RelayWebSocketTransport(NetConfig config) {
        this(config, new ReconnectPolicy());
    }

    public RelayWebSocketTransport(NetConfig config, ReconnectPolicy reconnectPolicy) {
        this.config = Objects.requireNonNull(config, "config não pode ser nulo.");
        this.reconnectPolicy = Objects.requireNonNull(reconnectPolicy, "reconnectPolicy não pode ser nulo.");
        this.codec = new MessageCodec();
        this.httpExecutor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "relay-http-client");
            t.setDaemon(true);
            return t;
        });
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(config.connectTimeout())
                .executor(httpExecutor)
                .build();
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "relay-transport-io");
            t.setDaemon(true);
            return t;
        });
    }

    @Override
    public void setListener(TransportListener listener) {
        this.listener = listener;
    }

    @Override
    public ConnectionState getState() {
        return state.get();
    }

    @Override
    public String getRole() {
        return role;
    }

    @Override
    public String getRoomCode() {
        return roomCode;
    }

    @Override
    public void hostRoom() {
        startSession(new NetPayload.CreateRoom(), null);
    }

    @Override
    public void joinRoom(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            throw new IllegalArgumentException("roomCode não pode ser nulo ou vazio.");
        }
        String normalized = roomCode.trim().toUpperCase(Locale.ROOT);
        startSession(new NetPayload.JoinRoom(normalized), normalized);
    }

    @Override
    public void sendGame(NetPayload payload) {
        Objects.requireNonNull(payload, "payload não pode ser nulo.");
        if (state.get() == ConnectionState.CLOSED) {
            throw new IllegalStateException("Transporte já foi encerrado.");
        }
        final String currentRoom = this.roomCode;
        final String currentToken = this.resumeToken;
        if (currentRoom == null || currentToken == null) {
            notifyError(ErrorCode.INVALID_STATE, "Sessão de sala ainda não está ativa.");
            return;
        }

        final String json;
        final boolean aborting = payload instanceof NetPayload.GameAborted;
        synchronized (seqLock) {
            long seq = nextOutboundSeq++;
            NetEnvelope envelope = NetEnvelope.game(currentRoom, seq, lastReceivedSeq, currentToken, payload);
            enqueueOutboundBuffer(envelope);
            json = codec.encode(envelope);
        }

        if (aborting) {
            synchronized (lifecycleLock) {
                closedExplicitly = true;
                wasInRoom = false;
                resumeToken = null;
                cancelTimersLocked();
            }
            WebSocket ws = activeSocket;
            long epoch = socketEpoch.get();
            if (ws != null && !ws.isOutputClosed()) {
                enqueueRawSend(epoch, ws, json, () -> finishCloseSocket(epoch, ws));
                scheduler.schedule(() -> finishCloseSocket(epoch, ws), DISCONNECT_FLUSH_MS, TimeUnit.MILLISECONDS);
            }
            transitionTo(ConnectionState.DISCONNECTED);
            return;
        }

        WebSocket ws = activeSocket;
        long epoch = socketEpoch.get();
        if (ws != null && !ws.isOutputClosed() && state.get() != ConnectionState.RECONNECTING) {
            enqueueRawSend(epoch, ws, json, null);
        }
    }

    @Override
    public void disconnect(String reason) {
        final WebSocket ws;
        final long epoch;
        final String leaveJson;
        final boolean wasConnectedOrActive;

        synchronized (lifecycleLock) {
            if (state.get() == ConnectionState.CLOSED) {
                return;
            }
            wasConnectedOrActive = state.get() != ConnectionState.DISCONNECTED;
            closedExplicitly = true;
            cancelTimersLocked();

            ws = activeSocket;
            epoch = socketEpoch.get();

            if (wasInRoom && roomCode != null && resumeToken != null && ws != null && !ws.isOutputClosed()) {
                long ack;
                synchronized (seqLock) {
                    ack = lastReceivedSeq;
                }
                NetEnvelope leaveEnv = NetEnvelope.control(
                        roomCode,
                        ack,
                        resumeToken,
                        new NetPayload.LeaveRoom(reason == null ? "Saída do jogador" : reason)
                );
                leaveJson = codec.encode(leaveEnv);
            } else {
                leaveJson = null;
            }

            clearSessionStateLocked();
        }

        if (leaveJson != null) {
            enqueueRawSend(epoch, ws, leaveJson, () -> finishCloseSocket(epoch, ws));
            scheduler.schedule(() -> finishCloseSocket(epoch, ws), DISCONNECT_FLUSH_MS, TimeUnit.MILLISECONDS);
        } else if (ws != null) {
            finishCloseSocket(epoch, ws);
        }

        if (wasConnectedOrActive) {
            transitionTo(ConnectionState.DISCONNECTED);
            notifyDisconnected(reason == null ? "Desconectado." : reason);
        }
    }

    @Override
    public void close() {
        final WebSocket ws;
        final ConnectionState prev;
        synchronized (lifecycleLock) {
            if (state.get() == ConnectionState.CLOSED) {
                return;
            }
            closedExplicitly = true;
            socketEpoch.incrementAndGet();
            cancelTimersLocked();
            ws = activeSocket;
            activeSocket = null;
            clearSessionStateLocked();
            prev = state.getAndSet(ConnectionState.CLOSED);
        }

        if (prev != ConnectionState.CLOSED) {
            TransportListener l = listener;
            if (l != null) {
                l.onStateChanged(ConnectionState.CLOSED);
            }
        }

        resetSendQueue(-1L);
        if (ws != null) {
            try {
                ws.abort();
            } catch (RuntimeException ignored) {
                // Socket já encerrado
            }
        }
        scheduler.shutdownNow();
        httpClient.shutdownNow();
        httpExecutor.shutdownNow();
    }

    private void startSession(NetPayload initialRequest, String targetRoomCode) {
        final long epoch;
        synchronized (lifecycleLock) {
            if (state.get() == ConnectionState.CLOSED) {
                throw new IllegalStateException("Transporte já foi encerrado.");
            }
            closedExplicitly = false;
            cancelTimersLocked();
            clearSessionStateLocked();
            this.roomCode = targetRoomCode;
            this.pendingInitialRequest = initialRequest;
            epoch = socketEpoch.incrementAndGet();
            transitionTo(ConnectionState.CONNECTING);
        }
        resetSendQueue(epoch);
        openWebSocket(epoch, false);
    }

    private void openWebSocket(long epoch, boolean isResuming) {
        CompletableFuture<WebSocket> future;
        try {
            future = httpClient.newWebSocketBuilder()
                    .connectTimeout(config.connectTimeout())
                    .buildAsync(config.relayUri(), new SocketListener(epoch, isResuming));
        } catch (RuntimeException e) {
            handleSocketLost(epoch, "Falha ao abrir conexão WebSocket: " + e.getMessage());
            return;
        }

        future.whenComplete((ws, error) -> {
            if (error != null) {
                handleSocketLost(epoch, "Falha ao conectar ao relay: " + error.getMessage());
            } else if (epoch != socketEpoch.get()) {
                try {
                    ws.abort();
                } catch (RuntimeException ignored) {
                    // Ignora socket descartado
                }
            }
        });
    }

    private void onSocketOpen(long epoch, WebSocket ws, boolean isResuming) {
        final NetEnvelope firstEnvelope;
        synchronized (lifecycleLock) {
            if (closedExplicitly || state.get() == ConnectionState.CLOSED || epoch != socketEpoch.get()) {
                ws.abort();
                return;
            }
            this.activeSocket = ws;
            this.lastInboundActivityNanos = System.nanoTime();
            startPingLoopLocked(epoch);

            if (isResuming && wasInRoom && roomCode != null && resumeToken != null) {
                long lastRecv;
                synchronized (seqLock) {
                    lastRecv = lastReceivedSeq;
                }
                firstEnvelope = NetEnvelope.control(
                        roomCode,
                        lastRecv,
                        resumeToken,
                        new NetPayload.ResumeRoom(roomCode, resumeToken, lastRecv)
                );
            } else if (pendingInitialRequest != null) {
                firstEnvelope = NetEnvelope.control(roomCode, 0L, null, pendingInitialRequest);
                pendingInitialRequest = null;
            } else {
                firstEnvelope = null;
            }
        }

        resetSendQueue(epoch);
        if (firstEnvelope != null) {
            enqueueRawSend(epoch, ws, codec.encode(firstEnvelope), null);
        }
        ws.request(1);
    }

    private void handleDecodedEnvelope(long epoch, WebSocket ws, NetEnvelope envelope) {
        if (epoch != socketEpoch.get()) {
            return;
        }
        this.lastInboundActivityNanos = System.nanoTime();

        // Atualiza ACK de saída em qualquer envelope recebido
        if (envelope.lastAckSeq() > 0) {
            synchronized (seqLock) {
                ackOutboundLocked(envelope.lastAckSeq());
            }
        }

        NetPayload payload = envelope.payload();
        switch (payload) {
            case NetPayload.Pong ignored -> {
                // Heartbeat recebido; lastInboundActivityNanos já foi atualizado
            }
            case NetPayload.Ping ping -> {
                long ack;
                synchronized (seqLock) {
                    ack = lastReceivedSeq;
                }
                NetEnvelope pong = NetEnvelope.control(roomCode, ack, null, new NetPayload.Pong(ping.timestampMs()));
                enqueueRawSend(epoch, ws, codec.encode(pong), null);
            }
            case NetPayload.RoomCreated created -> {
                synchronized (lifecycleLock) {
                    if (epoch != socketEpoch.get()) {
                        return;
                    }
                    this.roomCode = created.roomCode();
                    this.resumeToken = created.resumeToken();
                    this.role = "HOST";
                    this.wasInRoom = true;
                    this.roomReadyReceived = false;
                }
                transitionTo(ConnectionState.WAITING_PEER);
                TransportListener l = listener;
                if (l != null) {
                    l.onRoomCreated(created.roomCode(), created.contentVersion(), created.ttlSeconds());
                }
            }
            case NetPayload.PeerJoined joined -> {
                synchronized (lifecycleLock) {
                    if (epoch != socketEpoch.get()) {
                        return;
                    }
                    this.roomCode = joined.roomCode();
                    this.resumeToken = joined.resumeToken();
                    this.role = joined.role();
                    this.wasInRoom = true;
                }
                TransportListener l = listener;
                if (l != null) {
                    l.onPeerJoined(joined.role(), joined.roomCode());
                }
            }
            case NetPayload.RoomReady ready -> {
                synchronized (lifecycleLock) {
                    if (epoch != socketEpoch.get()) {
                        return;
                    }
                    this.roomReadyReceived = true;
                }
                transitionTo(ConnectionState.CONNECTED);
                TransportListener l = listener;
                if (l != null) {
                    l.onRoomReady(ready.startingRole(), ready.roomCode());
                }
            }
            case NetPayload.SessionResumed resumed -> handleSessionResumed(epoch, ws, resumed);
            case NetPayload.PeerReconnecting peerRec -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onPeerReconnecting(peerRec.role(), peerRec.graceSeconds());
                }
            }
            case NetPayload.PeerReconnected peerOk -> {
                TransportListener l = listener;
                if (l != null) {
                    l.onPeerReconnected(peerOk.role());
                }
            }
            case NetPayload.PeerDisconnected peerDisc -> {
                synchronized (lifecycleLock) {
                    closedExplicitly = true;
                    wasInRoom = false;
                    resumeToken = null;
                    cancelTimersLocked();
                }
                transitionTo(ConnectionState.DISCONNECTED);
                TransportListener l = listener;
                if (l != null) {
                    l.onPeerDisconnected(peerDisc.role(), peerDisc.reason());
                }
            }
            case NetPayload.StateResyncRequired resync -> {
                synchronized (lifecycleLock) {
                    reconnectStartedNanos = 0L;
                    reconnectAttempt = 0;
                }
                transitionTo(roomReadyReceived ? ConnectionState.CONNECTED : ConnectionState.WAITING_PEER);
                TransportListener l = listener;
                if (l != null) {
                    l.onResyncRequired(resync.reason());
                }
            }
            case NetPayload.ErrorPayload err -> handleErrorPayload(epoch, err);
            default -> handleInboundGameEvent(envelope);
        }
    }

    private void handleSessionResumed(long epoch, WebSocket ws, NetPayload.SessionResumed resumed) {
        final List<NetEnvelope> toResend;
        final List<NetEnvelope> toDeliver = new ArrayList<>();
        synchronized (lifecycleLock) {
            if (epoch != socketEpoch.get()) {
                return;
            }
            this.role = resumed.role();
            this.reconnectStartedNanos = 0L;
            this.reconnectAttempt = 0;
        }

        synchronized (seqLock) {
            ackOutboundLocked(resumed.lastServerAckSeq());
            toResend = new ArrayList<>(outboundBuffer);
            for (NetEnvelope replay : resumed.replayedEvents()) {
                if (replay.seq() > lastReceivedSeq) {
                    lastReceivedSeq = replay.seq();
                    toDeliver.add(replay);
                }
            }
        }

        // Reenvia eventos outbound pendentes ANTES de notificar a UI para preservar ordem FIFO de seq
        for (NetEnvelope pending : toResend) {
            NetEnvelope refreshed = refreshEnvelopeForResend(pending);
            enqueueRawSend(epoch, ws, codec.encode(refreshed), null);
        }

        transitionTo(roomReadyReceived ? ConnectionState.CONNECTED : ConnectionState.WAITING_PEER);
        TransportListener l = listener;
        if (l != null) {
            l.onReconnected(resumed.role());
            for (NetEnvelope replay : toDeliver) {
                if (replay.payload() instanceof NetPayload.GameAborted) {
                    synchronized (lifecycleLock) {
                        closedExplicitly = true;
                        wasInRoom = false;
                        resumeToken = null;
                        cancelTimersLocked();
                    }
                }
                l.onGameMessage(replay);
            }
        }
    }

    private NetEnvelope refreshEnvelopeForResend(NetEnvelope pending) {
        long ack;
        synchronized (seqLock) {
            ack = lastReceivedSeq;
        }
        return NetEnvelope.game(pending.roomCode(), pending.seq(), ack, resumeToken, pending.payload());
    }

    private void handleErrorPayload(long epoch, NetPayload.ErrorPayload err) {
        if (epoch != socketEpoch.get()) {
            return;
        }
        TransportListener l = listener;
        if (l != null) {
            l.onError(err.code(), err.message());
        }
        // Erros terminais de retomada encerram o loop de reconexão imediatamente
        if (state.get() == ConnectionState.RECONNECTING
                && (err.code() == ErrorCode.ROOM_NOT_FOUND || err.code() == ErrorCode.INVALID_TOKEN)) {
            synchronized (lifecycleLock) {
                closedExplicitly = true;
                cancelTimersLocked();
                clearSessionStateLocked();
            }
            transitionTo(ConnectionState.DISCONNECTED);
            notifyDisconnected(err.message());
        }
    }

    private void handleInboundGameEvent(NetEnvelope envelope) {
        synchronized (seqLock) {
            if (envelope.seq() > 0) {
                if (envelope.seq() <= lastReceivedSeq) {
                    return; // Duplicata idempotente
                }
                lastReceivedSeq = envelope.seq();
            }
        }

        if (envelope.payload() instanceof NetPayload.GameAborted) {
            synchronized (lifecycleLock) {
                closedExplicitly = true;
                wasInRoom = false;
                resumeToken = null;
                cancelTimersLocked();
            }
            transitionTo(ConnectionState.DISCONNECTED);
        }

        TransportListener l = listener;
        if (l != null) {
            l.onGameMessage(envelope);
        }
    }

    private void handleSocketLost(long epoch, String reason) {
        final Duration retryDelay;
        final int attemptNumber;
        final boolean terminalDisconnect;
        final String disconnectMessage;

        synchronized (lifecycleLock) {
            if (epoch != socketEpoch.get()) {
                return;
            }
            socketEpoch.incrementAndGet();
            activeSocket = null;
            cancelPingTaskLocked();

            if (closedExplicitly || state.get() == ConnectionState.CLOSED || state.get() == ConnectionState.DISCONNECTED) {
                resetSendQueue(-1L);
                return;
            }

            if (!wasInRoom || resumeToken == null) {
                clearSessionStateLocked();
                retryDelay = null;
                attemptNumber = 0;
                terminalDisconnect = true;
                disconnectMessage = reason == null ? "Conexão encerrada." : reason;
            } else {
                long now = System.nanoTime();
                if (reconnectStartedNanos == 0L) {
                    reconnectStartedNanos = now;
                    reconnectAttempt = 0;
                }
                Duration elapsed = Duration.ofNanos(now - reconnectStartedNanos);
                if (!reconnectPolicy.shouldRetry(elapsed) || elapsed.compareTo(config.reconnectGraceWindow()) >= 0) {
                    clearSessionStateLocked();
                    retryDelay = null;
                    attemptNumber = 0;
                    terminalDisconnect = true;
                    disconnectMessage = "Tempo limite de reconexão excedido.";
                } else {
                    retryDelay = reconnectPolicy.nextDelay(reconnectAttempt++);
                    attemptNumber = reconnectAttempt;
                    terminalDisconnect = false;
                    disconnectMessage = null;
                }
            }
        }

        resetSendQueue(-1L);

        if (terminalDisconnect) {
            transitionTo(ConnectionState.DISCONNECTED);
            notifyDisconnected(disconnectMessage);
            return;
        }

        transitionTo(ConnectionState.RECONNECTING);
        TransportListener l = listener;
        if (l != null) {
            l.onReconnecting(attemptNumber, retryDelay);
        }
        synchronized (lifecycleLock) {
            if (closedExplicitly || state.get() == ConnectionState.CLOSED) {
                return;
            }
            if (reconnectTask != null) {
                reconnectTask.cancel(false);
            }
            reconnectTask = scheduler.schedule(this::attemptReconnect, retryDelay.toMillis(), TimeUnit.MILLISECONDS);
        }
    }

    private void attemptReconnect() {
        final long epoch;
        synchronized (lifecycleLock) {
            if (closedExplicitly || state.get() == ConnectionState.CLOSED || !wasInRoom || resumeToken == null) {
                return;
            }
            epoch = socketEpoch.incrementAndGet();
        }
        resetSendQueue(epoch);
        openWebSocket(epoch, true);
    }

    private void startPingLoopLocked(long epoch) {
        cancelPingTaskLocked();
        long intervalMs = Math.max(100L, config.pingInterval().toMillis());
        long pongTimeoutNanos = config.pongTimeout().toNanos();
        pingTask = scheduler.scheduleAtFixedRate(() -> {
            if (epoch != socketEpoch.get() || closedExplicitly) {
                return;
            }
            long idleNanos = System.nanoTime() - lastInboundActivityNanos;
            if (idleNanos >= pongTimeoutNanos) {
                LOG.warning("Timeout de PONG atingido; iniciando reconexão.");
                WebSocket stale = activeSocket;
                handleSocketLost(epoch, "Timeout de resposta do servidor (PONG).");
                if (stale != null) {
                    try {
                        stale.abort();
                    } catch (RuntimeException ignored) {
                        // Ignora erro ao abortar socket zumbi
                    }
                }
                return;
            }
            WebSocket ws = activeSocket;
            if (ws == null || ws.isOutputClosed()) {
                return;
            }
            long ack;
            synchronized (seqLock) {
                ack = lastReceivedSeq;
            }
            NetEnvelope ping = NetEnvelope.control(roomCode, ack, null, new NetPayload.Ping(System.currentTimeMillis()));
            enqueueRawSend(epoch, ws, codec.encode(ping), null);
        }, intervalMs, intervalMs, TimeUnit.MILLISECONDS);
    }

    private void enqueueRawSend(long epoch, WebSocket ws, String json, Runnable afterSent) {
        PendingSend toStart = null;
        synchronized (sendLock) {
            if (epoch != socketEpoch.get() || sendEpoch != epoch) {
                return;
            }
            sendQueue.addLast(new PendingSend(json, afterSent));
            if (!sendInFlight) {
                sendInFlight = true;
                toStart = sendQueue.pollFirst();
            }
        }
        if (toStart != null) {
            dispatchSend(epoch, ws, toStart);
        }
    }

    private void dispatchSend(long epoch, WebSocket ws, PendingSend item) {
        CompletableFuture<WebSocket> future;
        try {
            future = ws.sendText(item.json(), true);
        } catch (RuntimeException e) {
            onSendComplete(epoch, ws, item, e);
            return;
        }
        future.whenComplete((ignored, err) -> onSendComplete(epoch, ws, item, err));
    }

    private void onSendComplete(long epoch, WebSocket ws, PendingSend item, Throwable err) {
        if (err != null) {
            resetSendQueue(-1L);
            if (item.afterSent() != null) {
                item.afterSent().run();
            } else {
                handleSocketLost(epoch, "Erro ao enviar mensagem: " + err.getMessage());
            }
            return;
        }

        if (item.afterSent() != null) {
            item.afterSent().run();
        }

        PendingSend next = null;
        synchronized (sendLock) {
            if (epoch != socketEpoch.get() || sendEpoch != epoch) {
                sendQueue.clear();
                sendInFlight = false;
                return;
            }
            next = sendQueue.pollFirst();
            if (next == null) {
                sendInFlight = false;
            }
        }
        if (next != null) {
            dispatchSend(epoch, ws, next);
        }
    }

    private void resetSendQueue(long newEpoch) {
        synchronized (sendLock) {
            sendQueue.clear();
            sendInFlight = false;
            sendEpoch = newEpoch;
        }
    }

    private void finishCloseSocket(long epoch, WebSocket ws) {
        if (ws == null) {
            return;
        }
        try {
            if (!ws.isOutputClosed()) {
                ws.sendClose(WebSocket.NORMAL_CLOSURE, "disconnect");
            }
        } catch (RuntimeException ignored) {
            try {
                ws.abort();
            } catch (RuntimeException ignoredAgain) {
                // Ignora
            }
        }
        if (epoch == socketEpoch.get()) {
            socketEpoch.incrementAndGet();
            activeSocket = null;
        }
    }

    private void enqueueOutboundBuffer(NetEnvelope envelope) {
        while (outboundBuffer.size() >= RING_BUFFER_SIZE) {
            outboundBuffer.pollFirst();
        }
        outboundBuffer.addLast(envelope);
    }

    private void ackOutboundLocked(long ackSeq) {
        if (ackSeq <= lastAckedOutboundSeq) {
            return;
        }
        lastAckedOutboundSeq = ackSeq;
        while (!outboundBuffer.isEmpty() && outboundBuffer.peekFirst().seq() <= ackSeq) {
            outboundBuffer.pollFirst();
        }
    }

    private void cancelTimersLocked() {
        cancelPingTaskLocked();
        if (reconnectTask != null) {
            reconnectTask.cancel(false);
            reconnectTask = null;
        }
    }

    private void cancelPingTaskLocked() {
        if (pingTask != null) {
            pingTask.cancel(false);
            pingTask = null;
        }
    }

    private void clearSessionStateLocked() {
        roomCode = null;
        role = null;
        resumeToken = null;
        wasInRoom = false;
        roomReadyReceived = false;
        pendingInitialRequest = null;
        reconnectStartedNanos = 0L;
        reconnectAttempt = 0;
        synchronized (seqLock) {
            nextOutboundSeq = 1L;
            lastReceivedSeq = 0L;
            lastAckedOutboundSeq = 0L;
            outboundBuffer.clear();
        }
    }

    private void transitionTo(ConnectionState next) {
        ConnectionState prev = state.getAndSet(next);
        if (prev != next) {
            TransportListener l = listener;
            if (l != null) {
                l.onStateChanged(next);
            }
        }
    }

    private void notifyDisconnected(String reason) {
        TransportListener l = listener;
        if (l != null) {
            l.onDisconnected(reason);
        }
    }

    private void notifyError(ErrorCode code, String message) {
        TransportListener l = listener;
        if (l != null) {
            l.onError(code, message);
        }
    }

    private final class SocketListener implements WebSocket.Listener {
        private final long epoch;
        private final boolean isResuming;
        private final StringBuilder partial = new StringBuilder();
        private int partialUtf8Bytes = 0;
        private boolean droppingOversized = false;

        SocketListener(long epoch, boolean isResuming) {
            this.epoch = epoch;
            this.isResuming = isResuming;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            onSocketOpen(epoch, webSocket, isResuming);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            if (epoch != socketEpoch.get()) {
                return null;
            }
            if (!droppingOversized) {
                String chunk = data.toString();
                partialUtf8Bytes += chunk.getBytes(StandardCharsets.UTF_8).length;
                if (partialUtf8Bytes > config.maxFrameBytes()) {
                    partial.setLength(0);
                    partialUtf8Bytes = 0;
                    droppingOversized = true;
                } else {
                    partial.append(chunk);
                }
            }
            if (last) {
                if (droppingOversized) {
                    droppingOversized = false;
                    notifyError(ErrorCode.PAYLOAD_TOO_LARGE,
                            "Mensagem recebida excede o limite de " + config.maxFrameBytes() + " bytes.");
                } else {
                    String json = partial.toString();
                    partial.setLength(0);
                    partialUtf8Bytes = 0;
                    try {
                        NetEnvelope envelope = codec.decode(json);
                        handleDecodedEnvelope(epoch, webSocket, envelope);
                    } catch (ProtocolException e) {
                        notifyError(e.getCode(), e.getMessage());
                    } catch (RuntimeException e) {
                        LOG.log(Level.WARNING, "Erro processando mensagem recebida: {0}", e.getMessage());
                        notifyError(ErrorCode.INTERNAL_ERROR, "Falha ao processar mensagem do servidor.");
                    }
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            handleSocketLost(epoch, (reason == null || reason.isBlank()) ? "Conexão fechada (" + statusCode + ")." : reason);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            handleSocketLost(epoch, error == null ? "Erro de comunicação WebSocket." : error.getMessage());
        }
    }
}
