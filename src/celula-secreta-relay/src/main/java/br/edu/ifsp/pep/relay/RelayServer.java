package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import br.edu.ifsp.pep.protocol.ProtocolException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.java_websocket.WebSocket;
import org.java_websocket.exceptions.WebsocketNotConnectedException;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Servidor relay WebSocket em Java 21 (sem TLS interno — TLS é terminado pelo proxy reverso em produção).
 * Aceita conexões apenas no path configurado ({@code /ws}), impõe limite de payload UTF-8 antes da decodificação,
 * rate limit por conexão e por IP, validação de versão e healthcheck HTTP opcional em {@code /healthz}.
 */
public final class RelayServer extends WebSocketServer {

    private static final Logger LOG = LoggerFactory.getLogger(RelayServer.class);
    private static final long ONE_SECOND_NANOS = 1_000_000_000L;
    private static final long ONE_MINUTE_NANOS = 60_000_000_000L;
    private static final int MAX_IP_LIMITER_ENTRIES = 10_000;

    private static final class SlidingWindowLimiter {
        private final int maxEvents;
        private final long windowNanos;
        private final Deque<Long> timestamps = new ArrayDeque<>();
        private volatile long lastSeenNanos;

        SlidingWindowLimiter(int maxEvents, long windowNanos) {
            this.maxEvents = maxEvents;
            this.windowNanos = windowNanos;
            this.lastSeenNanos = System.nanoTime();
        }

        synchronized boolean tryAcquire(long nowNanos) {
            this.lastSeenNanos = nowNanos;
            long cutoff = nowNanos - windowNanos;
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxEvents) {
                return false;
            }
            timestamps.addLast(nowNanos);
            return true;
        }

        boolean isStale(long nowNanos) {
            return (nowNanos - lastSeenNanos) > (windowNanos * 2L);
        }
    }

    private static final class ConnectionContext {
        final String remoteIp;
        final SlidingWindowLimiter messageLimiter;
        volatile String roomCode;
        volatile String role;

        ConnectionContext(String remoteIp, int maxMessagesPerSecond) {
            this.remoteIp = remoteIp;
            this.messageLimiter = new SlidingWindowLimiter(maxMessagesPerSecond, ONE_SECOND_NANOS);
        }

        void bind(String roomCode, String role) {
            this.roomCode = roomCode;
            this.role = role;
        }

        void unbind() {
            this.roomCode = null;
            this.role = null;
        }
    }

    private final RelayConfig config;
    private final MessageCodec codec;
    private final RoomRegistry registry;
    private final ConcurrentHashMap<String, SlidingWindowLimiter> createLimitersByIp = new ConcurrentHashMap<>();
    private final CountDownLatch startedLatch = new CountDownLatch(1);
    private volatile Exception startupFailure;
    private HttpServer healthServer;

    public RelayServer(RelayConfig config) {
        this(config, false);
    }

    /**
     * @param enableEphemeralHealthServer se {@code true} e {@code config.healthPort() == 0},
     *                                    sobe {@code /healthz} em porta efêmera para testes.
     */
    public RelayServer(RelayConfig config, boolean enableEphemeralHealthServer) {
        super(new InetSocketAddress(config.host(), config.port()));
        this.config = config;
        this.codec = new MessageCodec();
        this.registry = new RoomRegistry(config, codec, this::sendEnvelope);
        setReuseAddr(true);
        setTcpNoDelay(true);
        if (config.healthPort() > 0 || enableEphemeralHealthServer) {
            initHealthServer(config.host(), config.healthPort());
        }
    }

    public void startAndAwait(Duration timeout) throws InterruptedException, IOException {
        start();
        if (!startedLatch.await(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
            throw new IOException("Timeout aguardando inicialização do RelayServer.");
        }
        if (startupFailure != null) {
            throw new IOException("Falha ao iniciar RelayServer: " + startupFailure.getMessage(), startupFailure);
        }
    }

    public int getActualPort() {
        return getPort();
    }

    public int getActualHealthPort() {
        return healthServer == null ? -1 : healthServer.getAddress().getPort();
    }

    public RoomRegistry getRegistry() {
        return registry;
    }

    public void stopRelay(int timeoutMs) {
        if (healthServer != null) {
            healthServer.stop(0);
            healthServer = null;
        }
        registry.shutdown();
        try {
            stop(timeoutMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        LOG.info("RelayServer encerrado.");
    }

    @Override
    public void onStart() {
        LOG.info("RelayServer iniciado em ws://{}:{}{} (maxRooms={}, healthPort={}).",
                config.host(), getPort(), config.wsPath(), config.maxRooms(), getActualHealthPort());
        startedLatch.countDown();
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        String rawDescriptor = handshake.getResourceDescriptor();
        String path = extractPath(rawDescriptor);
        if (!config.wsPath().equals(path)) {
            LOG.warn("Conexão rejeitada em path inválido: {}", path);
            conn.close(1008, "Invalid WebSocket path");
            return;
        }
        String remoteIp = extractRemoteIp(conn);
        conn.setAttachment(new ConnectionContext(remoteIp, config.maxMessagesPerSecond()));
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        ConnectionContext ctx = conn.getAttachment();
        if (ctx == null) {
            conn.close(1008, "Connection context missing");
            return;
        }

        // 1. Checar tamanho UTF-8 ANTES da desserialização JSON
        if (message == null) {
            sendError(conn, null, ErrorCode.INVALID_PAYLOAD, "Mensagem vazia.");
            return;
        }
        int payloadBytes = message.getBytes(StandardCharsets.UTF_8).length;
        if (payloadBytes > config.maxPayloadBytes()) {
            sendError(conn, ctx.roomCode, ErrorCode.PAYLOAD_TOO_LARGE,
                    "Mensagem excede o limite de " + config.maxPayloadBytes() + " bytes.");
            return;
        }

        // 2. Rate limit por conexão
        long nowNanos = System.nanoTime();
        if (!ctx.messageLimiter.tryAcquire(nowNanos)) {
            sendError(conn, ctx.roomCode, ErrorCode.RATE_LIMITED, "Limite de mensagens por segundo excedido.");
            return;
        }

        // 3. Decodificação fechada (Jackson sem default typing)
        final NetEnvelope envelope;
        try {
            envelope = codec.decode(message);
        } catch (ProtocolException e) {
            sendError(conn, ctx.roomCode, e.getCode(), e.getMessage());
            return;
        }

        // 4. Verificação de contentVersion (quando informada)
        if (envelope.contentVersion() != null && !envelope.contentVersion().isBlank()
                && !ProtocolConstants.CONTENT_VERSION.equals(envelope.contentVersion())) {
            sendError(conn, ctx.roomCode, ErrorCode.VERSION_MISMATCH,
                    "Versão de conteúdo incompatível: esperada " + ProtocolConstants.CONTENT_VERSION
                            + ", recebida " + envelope.contentVersion() + ".");
            return;
        }

        // 5. Despacho por tipo de mensagem
        try {
            dispatchEnvelope(conn, ctx, envelope, nowNanos);
        } catch (ProtocolException e) {
            sendError(conn, ctx.roomCode, e.getCode(), e.getMessage());
        } catch (Exception e) {
            LOG.error("Erro inesperado processando mensagem na sala {}.", ctx.roomCode, e);
            sendError(conn, ctx.roomCode, ErrorCode.INTERNAL_ERROR, "Erro interno no servidor relay.");
        }
    }

    @Override
    public void onMessage(WebSocket conn, ByteBuffer message) {
        ConnectionContext ctx = conn.getAttachment();
        sendError(conn, ctx == null ? null : ctx.roomCode, ErrorCode.INVALID_PAYLOAD,
                "Apenas mensagens de texto JSON são suportadas.");
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        ConnectionContext ctx = conn.getAttachment();
        if (ctx != null && ctx.roomCode != null && ctx.role != null) {
            RoomSession session = registry.get(ctx.roomCode);
            if (session != null) {
                session.handleDisconnect(conn, ctx.role, reason);
            }
            ctx.unbind();
        }
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        if (conn == null && startedLatch.getCount() > 0) {
            startupFailure = ex;
            startedLatch.countDown();
        }
        String room = null;
        if (conn != null) {
            ConnectionContext ctx = conn.getAttachment();
            if (ctx != null) {
                room = ctx.roomCode;
            }
        }
        LOG.warn("Erro WebSocket (sala={}): {}", room, ex == null ? "desconhecido" : ex.getMessage());
    }

    private void dispatchEnvelope(WebSocket conn, ConnectionContext ctx, NetEnvelope envelope, long nowNanos) {
        NetPayload payload = envelope.payload();
        switch (payload) {
            case NetPayload.Ping ping -> {
                NetEnvelope pong = NetEnvelope.control(ctx.roomCode, 0L, null, new NetPayload.Pong(ping.timestampMs()));
                sendEnvelope(conn, pong);
            }
            case NetPayload.CreateRoom ignored -> handleCreateRoom(conn, ctx, nowNanos);
            case NetPayload.JoinRoom join -> handleJoinRoom(conn, ctx, join);
            case NetPayload.ResumeRoom resume -> handleResumeRoom(conn, ctx, resume);
            default -> {
                if (ctx.roomCode == null || ctx.role == null) {
                    throw new ProtocolException(ErrorCode.INVALID_STATE, "Conexão não está vinculada a nenhuma sala.");
                }
                if (envelope.roomCode() != null && !envelope.roomCode().equals(ctx.roomCode)) {
                    throw new ProtocolException(ErrorCode.INVALID_PAYLOAD, "roomCode diverge da sala vinculada.");
                }
                RoomSession session = registry.get(ctx.roomCode);
                if (session == null || session.getPhase() == RoomSession.Phase.CLOSED) {
                    ctx.unbind();
                    throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala encerrada ou inexistente.");
                }
                session.handleEnvelope(conn, ctx.role, envelope);
                if (session.getPhase() == RoomSession.Phase.CLOSED) {
                    ctx.unbind();
                }
            }
        }
    }

    private void handleCreateRoom(WebSocket conn, ConnectionContext ctx, long nowNanos) {
        ensureUnboundOrClosed(ctx);
        if (!allowRoomCreation(ctx.remoteIp, nowNanos)) {
            throw new ProtocolException(ErrorCode.RATE_LIMITED, "Limite de criação de salas por minuto excedido.");
        }
        RoomSession session = registry.createRoom(conn);
        ctx.bind(session.getRoomCode(), RoomSession.ROLE_HOST);

        int ttlSeconds = Math.max(1, (int) config.waitingTtl().toSeconds());
        NetPayload.RoomCreated created = new NetPayload.RoomCreated(
                session.getRoomCode(),
                session.getHostResumeToken(),
                ProtocolConstants.CONTENT_VERSION,
                ttlSeconds
        );
        sendEnvelope(conn, NetEnvelope.control(session.getRoomCode(), 0L, null, created));
    }

    private void handleJoinRoom(WebSocket conn, ConnectionContext ctx, NetPayload.JoinRoom join) {
        ensureUnboundOrClosed(ctx);
        String code = join.roomCode().trim().toUpperCase(Locale.ROOT);
        if (!RoomCodeGenerator.isValidRoomCode(code)) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Código de sala inválido.");
        }
        RoomSession session = registry.get(code);
        if (session == null) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala não encontrada.");
        }
        // Vincula antes de enviar PeerJoined/RoomReady, desfazendo em caso de erro
        ctx.bind(code, RoomSession.ROLE_GUEST);
        try {
            session.joinGuest(conn);
        } catch (RuntimeException e) {
            ctx.unbind();
            throw e;
        }
    }

    private void handleResumeRoom(WebSocket conn, ConnectionContext ctx, NetPayload.ResumeRoom resume) {
        String code = resume.roomCode().trim().toUpperCase(Locale.ROOT);
        RoomSession session = registry.get(code);
        if (session == null) {
            throw new ProtocolException(ErrorCode.ROOM_NOT_FOUND, "Sala não encontrada ou expirada.");
        }
        String role = session.resume(conn, resume);
        ctx.bind(code, role);
    }

    private void ensureUnboundOrClosed(ConnectionContext ctx) {
        if (ctx.roomCode == null) {
            return;
        }
        RoomSession existing = registry.get(ctx.roomCode);
        if (existing == null || existing.getPhase() == RoomSession.Phase.CLOSED) {
            ctx.unbind();
            return;
        }
        throw new ProtocolException(ErrorCode.INVALID_STATE, "Conexão já está vinculada à sala " + ctx.roomCode + ".");
    }

    private boolean allowRoomCreation(String remoteIp, long nowNanos) {
        if (createLimitersByIp.size() > MAX_IP_LIMITER_ENTRIES) {
            createLimitersByIp.entrySet().removeIf(entry -> entry.getValue().isStale(nowNanos));
        }
        SlidingWindowLimiter limiter = createLimitersByIp.computeIfAbsent(
                remoteIp,
                ignored -> new SlidingWindowLimiter(config.maxCreatesPerMinutePerIp(), ONE_MINUTE_NANOS)
        );
        return limiter.tryAcquire(nowNanos);
    }

    private void sendEnvelope(WebSocket conn, NetEnvelope envelope) {
        if (conn == null || !conn.isOpen()) {
            return;
        }
        try {
            String json = codec.encode(envelope);
            conn.send(json);
        } catch (WebsocketNotConnectedException ignored) {
            // Conexão caiu entre checagem e envio; onClose acionará reconexão
        } catch (ProtocolException e) {
            LOG.warn("Falha ao serializar envelope para envio (code={}, room={}).", e.getCode(), envelope.roomCode());
        }
    }

    private void sendError(WebSocket conn, String roomCode, ErrorCode code, String message) {
        NetEnvelope err = NetEnvelope.control(roomCode, 0L, null, new NetPayload.ErrorPayload(code, message));
        sendEnvelope(conn, err);
    }

    private void initHealthServer(String host, int port) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
            server.createContext("/healthz", this::handleHealthz);
            server.setExecutor(null);
            server.start();
            this.healthServer = server;
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível iniciar endpoint /healthz na porta " + port, e);
        }
    }

    private void handleHealthz(HttpExchange exchange) throws IOException {
        try {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                byte[] body = "{\"error\":\"method_not_allowed\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(405, body.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
                return;
            }
            if (!"/healthz".equals(exchange.getRequestURI().getPath())) {
                byte[] body = "{\"error\":\"not_found\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(404, body.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
                return;
            }
            byte[] body = ("{\"status\":\"ok\",\"rooms\":" + registry.size() + "}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        } finally {
            exchange.close();
        }
    }

    private static String extractPath(String descriptor) {
        if (descriptor == null || descriptor.isBlank()) {
            return "/";
        }
        int queryIdx = descriptor.indexOf('?');
        return queryIdx >= 0 ? descriptor.substring(0, queryIdx) : descriptor;
    }

    private static String extractRemoteIp(WebSocket conn) {
        if (conn == null || conn.getRemoteSocketAddress() == null
                || conn.getRemoteSocketAddress().getAddress() == null) {
            return "unknown";
        }
        return conn.getRemoteSocketAddress().getAddress().getHostAddress();
    }
}
