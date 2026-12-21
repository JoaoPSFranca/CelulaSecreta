package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import br.edu.ifsp.pep.protocol.ProtocolException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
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
import java.util.function.BiFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Transporte multiplayer baseado em {@link java.net.http.WebSocket} + JSON tipado ({@link MessageCodec}).
 * Delega acumulação de frames a {@link FragmentedFrameAccumulator}, envio FIFO a {@link SerializedFrameSender},
 * heartbeat a {@link TransportHeartbeat} e estado/replay a {@link TransportSessionState}.
 * Nunca registra {@code resumeToken} ou carta secreta em logs.
 */
public final class RelayWebSocketTransport implements GameTransport {

    public static final int RING_BUFFER_SIZE = ProtocolConstants.DEFAULT_RING_BUFFER_SIZE;

    private static final Logger LOG = Logger.getLogger(RelayWebSocketTransport.class.getName());
    private static final long DISCONNECT_FLUSH_MS = 250L;

    private final NetConfig config;
    private final ReconnectPolicy reconnectPolicy;
    private final MessageCodec codec = new MessageCodec();
    private final ExecutorService httpExecutor;
    private final HttpClient httpClient;
    private final BiFunction<URI, WebSocket.Listener, CompletableFuture<WebSocket>> socketOpener;
    private final ScheduledExecutorService scheduler;

    private final Object lifecycleLock = new Object();
    private final AtomicReference<ConnectionState> state = new AtomicReference<>(ConnectionState.DISCONNECTED);
    private final AtomicLong socketEpoch = new AtomicLong(0L);
    private final TransportSessionState session = new TransportSessionState(RING_BUFFER_SIZE);
    private final SerializedFrameSender frameSender;
    private final TransportHeartbeat heartbeat;

    private volatile TransportListener listener;
    private volatile WebSocket activeSocket;
    private volatile boolean closedExplicitly;
    private ScheduledFuture<?> reconnectTask;

    public RelayWebSocketTransport(NetConfig config) {
        this(config, new ReconnectPolicy());
    }

    public RelayWebSocketTransport(NetConfig config, ReconnectPolicy reconnectPolicy) {
        this(config, reconnectPolicy, null);
    }

    RelayWebSocketTransport(
            NetConfig config,
            ReconnectPolicy reconnectPolicy,
            BiFunction<URI, WebSocket.Listener, CompletableFuture<WebSocket>> customSocketOpener
    ) {
        this.config = Objects.requireNonNull(config, "config não pode ser nulo.");
        this.reconnectPolicy = Objects.requireNonNull(reconnectPolicy, "reconnectPolicy não pode ser nulo.");
        if (customSocketOpener == null) {
            this.httpExecutor = Executors.newCachedThreadPool(r -> daemonThread("relay-http-client", r));
            this.httpClient = HttpClient.newBuilder()
                    .connectTimeout(config.connectTimeout())
                    .executor(httpExecutor)
                    .build();
            this.socketOpener = (uri, wsListener) -> httpClient.newWebSocketBuilder()
                    .connectTimeout(config.connectTimeout())
                    .buildAsync(uri, wsListener);
        } else {
            this.httpExecutor = null;
            this.httpClient = null;
            this.socketOpener = customSocketOpener;
        }
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> daemonThread("relay-transport-io", r));
        this.frameSender = new SerializedFrameSender(socketEpoch::get, (e, r) -> handleSocketLost(e, r, false));
        this.heartbeat = new TransportHeartbeat(scheduler, config.pingInterval(), config.pongTimeout(), socketEpoch::get);
    }

    @Override public void setListener(TransportListener listener) { this.listener = listener; }
    @Override public ConnectionState getState() { return state.get(); }
    @Override public String getRole() { return session.getRole(); }
    @Override public String getRoomCode() { return session.getRoomCode(); }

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
        NetEnvelope envelope = session.buildGameEnvelope(payload);
        if (envelope == null) {
            notifyError(ErrorCode.INVALID_STATE, "Sessão de sala ainda não está ativa.");
            return;
        }

        String json = codec.encode(envelope);
        WebSocket ws = activeSocket;
        long epoch = socketEpoch.get();
        if (payload instanceof NetPayload.GameAborted) {
            endSessionLocally();
            if (ws != null && !ws.isOutputClosed()) {
                frameSender.enqueue(epoch, ws, json, () -> finishCloseSocket(epoch, ws));
                scheduleCloseFallback(epoch, ws);
            }
            transitionTo(ConnectionState.DISCONNECTED);
            return;
        }
        if (ws != null && !ws.isOutputClosed() && state.get() != ConnectionState.RECONNECTING) {
            frameSender.enqueue(epoch, ws, json, null);
        }
    }

    @Override
    public void disconnect(String reason) {
        final WebSocket ws;
        final long epoch;
        final String leaveJson;
        final boolean wasActive;

        synchronized (lifecycleLock) {
            if (state.get() == ConnectionState.CLOSED) return;
            wasActive = state.get() != ConnectionState.DISCONNECTED;
            closedExplicitly = true;
            cancelTimersLocked();
            ws = activeSocket;
            epoch = socketEpoch.get();

            NetEnvelope leaveEnv = (ws != null && !ws.isOutputClosed()) ? session.buildLeaveEnvelope(reason) : null;
            leaveJson = leaveEnv == null ? null : codec.encode(leaveEnv);
            session.reset();
        }

        if (leaveJson != null) {
            frameSender.enqueue(epoch, ws, leaveJson, () -> finishCloseSocket(epoch, ws));
            scheduleCloseFallback(epoch, ws);
        } else if (ws != null) {
            finishCloseSocket(epoch, ws);
        }

        if (wasActive) {
            transitionTo(ConnectionState.DISCONNECTED);
            notifyDisconnected(reason == null ? "Desconectado." : reason);
        }
    }

    @Override
    public void close() {
        final WebSocket ws;
        final ConnectionState prev;
        synchronized (lifecycleLock) {
            if (state.get() == ConnectionState.CLOSED) return;
            closedExplicitly = true;
            socketEpoch.incrementAndGet();
            cancelTimersLocked();
            ws = activeSocket;
            activeSocket = null;
            session.reset();
            prev = state.getAndSet(ConnectionState.CLOSED);
        }

        if (prev != ConnectionState.CLOSED) {
            TransportListener l = listener;
            if (l != null) l.onStateChanged(ConnectionState.CLOSED);
        }

        frameSender.reset(-1L);
        if (ws != null) {
            try { ws.abort(); } catch (RuntimeException ignored) {}
        }
        scheduler.shutdownNow();
        if (httpClient != null) httpClient.shutdownNow();
        if (httpExecutor != null) httpExecutor.shutdownNow();
    }

    List<NetEnvelope> pendingOutboundSnapshot() {
        return session.pendingOutboundSnapshot();
    }

    private void startSession(NetPayload initialRequest, String targetRoomCode) {
        final long epoch;
        synchronized (lifecycleLock) {
            if (state.get() == ConnectionState.CLOSED) {
                throw new IllegalStateException("Transporte já foi encerrado.");
            }
            closedExplicitly = false;
            cancelTimersLocked();
            session.beginSession(initialRequest, targetRoomCode);
            epoch = socketEpoch.incrementAndGet();
        }
        transitionTo(ConnectionState.CONNECTING);
        frameSender.reset(epoch);
        openWebSocket(epoch, false);
    }

    private void openWebSocket(long epoch, boolean isResuming) {
        CompletableFuture<WebSocket> future;
        try {
            future = socketOpener.apply(config.relayUri(), new SocketListener(epoch, isResuming));
        } catch (RuntimeException e) {
            handleSocketLost(epoch, "Falha ao abrir conexão WebSocket: " + e.getMessage(), false);
            return;
        }
        future.whenComplete((ws, error) -> {
            if (error != null) {
                handleSocketLost(epoch, "Falha ao conectar ao relay: " + error.getMessage(), false);
            } else if (ws != null && epoch != socketEpoch.get()) {
                try { ws.abort(); } catch (RuntimeException ignored) {}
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
            heartbeat.start(epoch, this::sendHeartbeatPing, this::onPongTimeout);
            firstEnvelope = session.buildOpenEnvelope(isResuming);
        }
        frameSender.reset(epoch);
        if (firstEnvelope != null) {
            frameSender.enqueue(epoch, ws, codec.encode(firstEnvelope), null);
        }
        ws.request(1);
    }

    private void sendHeartbeatPing(long epoch) {
        if (closedExplicitly) return;
        WebSocket ws = activeSocket;
        if (ws == null || ws.isOutputClosed()) return;
        frameSender.enqueue(epoch, ws, codec.encode(session.buildPingEnvelope(System.currentTimeMillis())), null);
    }

    private void onPongTimeout(long epoch) {
        if (closedExplicitly) return;
        LOG.warning("Timeout de PONG atingido; iniciando reconexão.");
        handleSocketLost(epoch, "Timeout de resposta do servidor (PONG).", true);
    }

    private void handleDecodedEnvelope(long epoch, WebSocket ws, NetEnvelope envelope) {
        if (epoch != socketEpoch.get()) return;
        heartbeat.touch();
        session.ackOutbound(envelope.lastAckSeq());

        TransportListener l = listener;
        switch (envelope.payload()) {
            case NetPayload.Pong ignored -> {}
            case NetPayload.Ping ping ->
                    frameSender.enqueue(epoch, ws, codec.encode(session.buildPongEnvelope(ping.timestampMs())), null);
            case NetPayload.RoomCreated created -> {
                if (epoch != socketEpoch.get()) return;
                session.onRoomCreated(created);
                transitionTo(ConnectionState.WAITING_PEER);
                if (l != null) l.onRoomCreated(created.roomCode(), created.contentVersion(), created.ttlSeconds());
            }
            case NetPayload.PeerJoined joined -> {
                if (epoch != socketEpoch.get()) return;
                session.onPeerJoined(joined);
                if (l != null) l.onPeerJoined(joined.role(), joined.roomCode());
            }
            case NetPayload.RoomReady ready -> {
                if (epoch != socketEpoch.get()) return;
                session.onRoomReady();
                transitionTo(ConnectionState.CONNECTED);
                if (l != null) l.onRoomReady(ready.startingRole(), ready.roomCode());
            }
            case NetPayload.SessionResumed resumed -> handleSessionResumed(epoch, ws, resumed);
            case NetPayload.PeerReconnecting p -> { if (l != null) l.onPeerReconnecting(p.role(), p.graceSeconds()); }
            case NetPayload.PeerReconnected p -> { if (l != null) l.onPeerReconnected(p.role()); }
            case NetPayload.PeerDisconnected p -> {
                endSessionLocally();
                transitionTo(ConnectionState.DISCONNECTED);
                if (l != null) l.onPeerDisconnected(p.role(), p.reason());
            }
            case NetPayload.StateResyncRequired resync -> {
                session.resetRetry();
                transitionTo(session.isRoomReady() ? ConnectionState.CONNECTED : ConnectionState.WAITING_PEER);
                if (l != null) l.onResyncRequired(resync.reason());
            }
            case NetPayload.ErrorPayload err -> handleErrorPayload(epoch, err);
            default -> handleInboundGameEvent(envelope);
        }
    }

    private void handleSessionResumed(long epoch, WebSocket ws, NetPayload.SessionResumed resumed) {
        if (epoch != socketEpoch.get()) return;
        session.resetRetry();
        TransportSessionState.ResumedBatch batch = session.applySessionResumed(resumed);

        if (batch.replayContainsAbort()) {
            endSessionLocally();
            transitionTo(ConnectionState.DISCONNECTED);
        } else {
            for (NetEnvelope pending : batch.toResend()) {
                frameSender.enqueue(epoch, ws, codec.encode(pending), null);
            }
            transitionTo(batch.roomReady() ? ConnectionState.CONNECTED : ConnectionState.WAITING_PEER);
        }

        TransportListener l = listener;
        if (l != null) {
            l.onReconnected(resumed.role());
            for (NetEnvelope replay : batch.toDeliver()) {
                l.onGameMessage(replay);
            }
        }
    }

    private void handleErrorPayload(long epoch, NetPayload.ErrorPayload err) {
        if (epoch != socketEpoch.get()) return;
        notifyError(err.code(), err.message());
        if (state.get() == ConnectionState.RECONNECTING
                && (err.code() == ErrorCode.ROOM_NOT_FOUND || err.code() == ErrorCode.INVALID_TOKEN)) {
            synchronized (lifecycleLock) {
                closedExplicitly = true;
                cancelTimersLocked();
                session.reset();
            }
            transitionTo(ConnectionState.DISCONNECTED);
            notifyDisconnected(err.message());
        }
    }

    private void handleInboundGameEvent(NetEnvelope envelope) {
        if (!session.acceptInboundGame(envelope.seq())) {
            return;
        }
        if (envelope.payload() instanceof NetPayload.GameAborted) {
            endSessionLocally();
            transitionTo(ConnectionState.DISCONNECTED);
        }
        TransportListener l = listener;
        if (l != null) l.onGameMessage(envelope);
    }

    private void handleSocketLost(long epoch, String reason, boolean abortSocket) {
        final WebSocket lostSocket;
        final TransportSessionState.RetryDecision retry;
        final String disconnectMessage;

        synchronized (lifecycleLock) {
            if (epoch != socketEpoch.get()) return;
            socketEpoch.incrementAndGet();
            lostSocket = activeSocket;
            activeSocket = null;
            heartbeat.stop();

            if (closedExplicitly || state.get() == ConnectionState.CLOSED || state.get() == ConnectionState.DISCONNECTED) {
                frameSender.reset(-1L);
                return;
            }
            boolean couldResume = session.canResume();
            retry = session.nextRetry(reconnectPolicy, config.reconnectGraceWindow());
            disconnectMessage = retry != null ? null
                    : (couldResume ? "Tempo limite de reconexão excedido." : (reason == null ? "Conexão encerrada." : reason));
        }

        frameSender.reset(-1L);
        if (abortSocket && lostSocket != null) {
            try { lostSocket.abort(); } catch (RuntimeException ignored) {}
        }
        if (retry == null) {
            transitionTo(ConnectionState.DISCONNECTED);
            notifyDisconnected(disconnectMessage);
            return;
        }

        transitionTo(ConnectionState.RECONNECTING);
        TransportListener l = listener;
        if (l != null) l.onReconnecting(retry.attempt(), retry.delay());

        synchronized (lifecycleLock) {
            if (closedExplicitly || state.get() == ConnectionState.CLOSED) return;
            if (reconnectTask != null) reconnectTask.cancel(false);
            reconnectTask = scheduler.schedule(this::attemptReconnect, retry.delay().toMillis(), TimeUnit.MILLISECONDS);
        }
    }

    private void attemptReconnect() {
        final long epoch;
        synchronized (lifecycleLock) {
            if (closedExplicitly || state.get() == ConnectionState.CLOSED || !session.canResume()) return;
            epoch = socketEpoch.incrementAndGet();
        }
        frameSender.reset(epoch);
        openWebSocket(epoch, true);
    }

    private void finishCloseSocket(long epoch, WebSocket ws) {
        SerializedFrameSender.closeGracefully(ws);
        if (epoch == socketEpoch.get()) {
            socketEpoch.incrementAndGet();
            activeSocket = null;
        }
    }

    private void scheduleCloseFallback(long epoch, WebSocket ws) {
        if (!scheduler.isShutdown()) {
            scheduler.schedule(() -> finishCloseSocket(epoch, ws), DISCONNECT_FLUSH_MS, TimeUnit.MILLISECONDS);
        }
    }

    private void endSessionLocally() {
        synchronized (lifecycleLock) {
            closedExplicitly = true;
            session.clearResumeCredentials();
            cancelTimersLocked();
        }
    }

    private void cancelTimersLocked() {
        heartbeat.stop();
        if (reconnectTask != null) {
            reconnectTask.cancel(false);
            reconnectTask = null;
        }
    }

    private void transitionTo(ConnectionState next) {
        ConnectionState prev = state.getAndSet(next);
        if (prev != next) {
            TransportListener l = listener;
            if (l != null) l.onStateChanged(next);
        }
    }

    private void notifyDisconnected(String reason) {
        TransportListener l = listener;
        if (l != null) l.onDisconnected(reason);
    }

    private void notifyError(ErrorCode code, String message) {
        TransportListener l = listener;
        if (l != null) l.onError(code, message);
    }

    private static Thread daemonThread(String name, Runnable task) {
        Thread t = new Thread(task, name);
        t.setDaemon(true);
        return t;
    }

    private final class SocketListener implements WebSocket.Listener {
        private final long epoch;
        private final boolean isResuming;
        private final FragmentedFrameAccumulator accumulator = new FragmentedFrameAccumulator(config.maxFrameBytes());

        SocketListener(long epoch, boolean isResuming) {
            this.epoch = epoch;
            this.isResuming = isResuming;
        }

        @Override public void onOpen(WebSocket webSocket) { onSocketOpen(epoch, webSocket, isResuming); }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            if (epoch != socketEpoch.get()) return null;
            FragmentedFrameAccumulator.Result res = accumulator.append(data, last);
            if (res.complete()) {
                if (res.oversized()) {
                    notifyError(ErrorCode.PAYLOAD_TOO_LARGE,
                            "Mensagem recebida excede o limite de " + config.maxFrameBytes() + " bytes.");
                } else {
                    try {
                        handleDecodedEnvelope(epoch, webSocket, codec.decode(res.frame()));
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
            handleSocketLost(epoch, (reason == null || reason.isBlank()) ? "Conexão fechada (" + statusCode + ")." : reason, false);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            handleSocketLost(epoch, error == null ? "Erro de comunicação WebSocket." : error.getMessage(), false);
        }
    }
}
