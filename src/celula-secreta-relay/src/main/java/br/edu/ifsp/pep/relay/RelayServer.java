package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.MessageCodec;
import br.edu.ifsp.pep.protocol.NetEnvelope;
import br.edu.ifsp.pep.protocol.NetPayload;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import br.edu.ifsp.pep.protocol.ProtocolException;
import br.edu.ifsp.pep.relay.ConnectionRateGuard.ConnectionContext;
import org.java_websocket.WebSocket;
import org.java_websocket.exceptions.WebsocketNotConnectedException;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Servidor relay WebSocket em Java 21 (sem TLS interno — TLS é terminado pelo proxy reverso em produção).
 * Aceita conexões apenas no path configurado ({@code /ws}), delega rate limiting/payload a {@link ConnectionRateGuard},
 * valida versão de conteúdo e expõe healthcheck HTTP opcional em {@code /healthz}.
 */
public final class RelayServer extends WebSocketServer {

    private static final Logger LOG = LoggerFactory.getLogger(RelayServer.class);

    private final RelayConfig config;
    private final MessageCodec codec = new MessageCodec();
    private final ConnectionRateGuard rateGuard;
    private final RoomRegistry registry;
    private final CountDownLatch startedLatch = new CountDownLatch(1);
    private final RoomSession.EnvelopeSender envelopeSender = new RoomSession.EnvelopeSender() {
        @Override public void send(WebSocket socket, NetEnvelope envelope) { sendEnvelope(socket, envelope); }
        @Override public void sendRaw(WebSocket socket, String encodedJson) { sendRawJson(socket, encodedJson); }
    };
    private volatile Exception startupFailure;
    private HealthHttpServer healthServer;

    public RelayServer(RelayConfig config) {
        this(config, false);
    }

    public RelayServer(RelayConfig config, boolean enableEphemeralHealthServer) {
        super(new InetSocketAddress(config.host(), config.port()));
        this.config = config;
        this.rateGuard = new ConnectionRateGuard(config);
        this.registry = new RoomRegistry(config, codec, envelopeSender);
        this.registry.setHousekeepHook(rateGuard::pruneStale);
        setReuseAddr(true);
        setTcpNoDelay(true);
        if (config.healthPort() > 0 || enableEphemeralHealthServer) {
            this.healthServer = new HealthHttpServer(config.host(), config.healthPort(), registry::size);
            this.healthServer.start();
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

    public int getActualPort() { return getPort(); }
    public int getActualHealthPort() { return healthServer == null ? -1 : healthServer.getActualPort(); }
    public RoomRegistry getRegistry() { return registry; }

    public void stopRelay(int timeoutMs) {
        if (healthServer != null) {
            healthServer.stop();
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
        String path = extractPath(handshake.getResourceDescriptor());
        if (!config.wsPath().equals(path)) {
            LOG.warn("Conexão rejeitada em path inválido: {}", path);
            conn.close(1008, "Invalid WebSocket path");
            return;
        }
        conn.setAttachment(rateGuard.createContext(conn));
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        ConnectionContext ctx = conn.getAttachment();
        if (ctx == null) {
            conn.close(1008, "Connection context missing");
            return;
        }
        if (message == null) {
            sendError(conn, null, ErrorCode.INVALID_PAYLOAD, "Mensagem vazia.");
            return;
        }

        long nowNanos = System.nanoTime();
        ErrorCode rejection = rateGuard.checkInboundMessage(ctx, message, nowNanos);
        if (rejection != null) {
            String reason = rejection == ErrorCode.RATE_LIMITED
                    ? "Limite de mensagens por segundo excedido."
                    : "Mensagem excede o limite de " + config.maxPayloadBytes() + " bytes.";
            sendError(conn, ctx.roomCode, rejection, reason);
            return;
        }

        final NetEnvelope envelope;
        try {
            envelope = codec.decode(message);
        } catch (ProtocolException e) {
            sendError(conn, ctx.roomCode, e.getCode(), e.getMessage());
            return;
        }

        if (envelope.contentVersion() != null && !envelope.contentVersion().isBlank()
                && !ProtocolConstants.CONTENT_VERSION.equals(envelope.contentVersion())) {
            sendError(conn, ctx.roomCode, ErrorCode.VERSION_MISMATCH,
                    "Versão de conteúdo incompatível: esperada " + ProtocolConstants.CONTENT_VERSION
                            + ", recebida " + envelope.contentVersion() + ".");
            return;
        }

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
        ConnectionContext ctx = conn == null ? null : conn.getAttachment();
        LOG.warn("Erro WebSocket (sala={}): {}", ctx == null ? null : ctx.roomCode, ex == null ? "desconhecido" : ex.getMessage());
    }

    private void dispatchEnvelope(WebSocket conn, ConnectionContext ctx, NetEnvelope envelope, long nowNanos) {
        switch (envelope.payload()) {
            case NetPayload.Ping ping -> sendEnvelope(conn,
                    NetEnvelope.control(ctx.roomCode, 0L, null, new NetPayload.Pong(ping.timestampMs())));
            case NetPayload.CreateRoom ignored -> handleCreateRoom(conn, ctx, nowNanos);
            case NetPayload.JoinRoom join -> handleJoinRoom(conn, ctx, join);
            case NetPayload.ResumeRoom resume -> handleResumeRoom(conn, ctx, resume);
            default -> forwardToRoom(conn, ctx, envelope);
        }
    }

    private void forwardToRoom(WebSocket conn, ConnectionContext ctx, NetEnvelope envelope) {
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

    private void handleCreateRoom(WebSocket conn, ConnectionContext ctx, long nowNanos) {
        ensureUnboundOrClosed(ctx);
        if (!rateGuard.allowRoomCreation(ctx.remoteIp, nowNanos)) {
            throw new ProtocolException(ErrorCode.RATE_LIMITED, "Limite de criação de salas por minuto excedido.");
        }
        RoomSession session = registry.createRoom(conn);
        ctx.bind(session.getRoomCode(), RoomSession.ROLE_HOST);
        int ttlSeconds = Math.max(1, (int) config.waitingTtl().toSeconds());
        NetPayload.RoomCreated created = new NetPayload.RoomCreated(
                session.getRoomCode(), session.getHostResumeToken(), ProtocolConstants.CONTENT_VERSION, ttlSeconds);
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
        ctx.bind(code, session.resume(conn, resume));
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

    private void sendEnvelope(WebSocket conn, NetEnvelope envelope) {
        if (conn == null || !conn.isOpen()) {
            return;
        }
        try {
            sendRawJson(conn, codec.encode(envelope));
        } catch (ProtocolException e) {
            LOG.warn("Falha ao serializar envelope para envio (code={}, room={}).", e.getCode(), envelope.roomCode());
        }
    }

    private void sendRawJson(WebSocket conn, String encodedJson) {
        if (conn == null || !conn.isOpen()) {
            return;
        }
        try {
            conn.send(encodedJson);
        } catch (WebsocketNotConnectedException ignored) {
            // Conexão caiu entre checagem e envio; onClose acionará reconexão
        }
    }

    private void sendError(WebSocket conn, String roomCode, ErrorCode code, String message) {
        sendEnvelope(conn, NetEnvelope.control(roomCode, 0L, null, new NetPayload.ErrorPayload(code, message)));
    }

    private static String extractPath(String descriptor) {
        if (descriptor == null || descriptor.isBlank()) {
            return "/";
        }
        int queryIdx = descriptor.indexOf('?');
        return queryIdx >= 0 ? descriptor.substring(0, queryIdx) : descriptor;
    }
}
