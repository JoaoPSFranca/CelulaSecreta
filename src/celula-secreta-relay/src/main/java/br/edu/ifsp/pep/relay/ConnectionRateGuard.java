package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ErrorCode;
import br.edu.ifsp.pep.protocol.ProtocolConstants;
import org.java_websocket.WebSocket;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Contexto por conexão WebSocket, validação de tamanho de payload e rate limiting
 * por conexão (mensagens/s) e por IP (criação de salas/min).
 */
final class ConnectionRateGuard {

    private static final long ONE_SECOND_NANOS = 1_000_000_000L;
    private static final long ONE_MINUTE_NANOS = 60_000_000_000L;

    static final class ConnectionContext {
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
    private final ConcurrentHashMap<String, SlidingWindowLimiter> createLimitersByIp = new ConcurrentHashMap<>();

    ConnectionRateGuard(RelayConfig config) {
        this.config = config;
    }

    ConnectionContext createContext(WebSocket conn) {
        return new ConnectionContext(extractRemoteIp(conn), config.maxMessagesPerSecond());
    }

    /**
     * Valida limite de payload e taxa de mensagens por conexão.
     * A checagem UTF-8 exata ocorre aqui apenas quando o limite configurado é menor que
     * {@link ProtocolConstants#MAX_PAYLOAD_BYTES}; caso contrário fica a cargo único do {@code MessageCodec}.
     *
     * @return {@link ErrorCode} em caso de rejeição ou {@code null} quando permitido.
     */
    ErrorCode checkInboundMessage(ConnectionContext ctx, String message, long nowNanos) {
        if (message.length() > config.maxPayloadBytes()) {
            return ErrorCode.PAYLOAD_TOO_LARGE;
        }
        if (!ctx.messageLimiter.tryAcquire(nowNanos)) {
            return ErrorCode.RATE_LIMITED;
        }
        if (config.maxPayloadBytes() < ProtocolConstants.MAX_PAYLOAD_BYTES
                && message.getBytes(StandardCharsets.UTF_8).length > config.maxPayloadBytes()) {
            return ErrorCode.PAYLOAD_TOO_LARGE;
        }
        return null;
    }

    boolean allowRoomCreation(String remoteIp, long nowNanos) {
        SlidingWindowLimiter limiter = createLimitersByIp.computeIfAbsent(
                remoteIp,
                ignored -> new SlidingWindowLimiter(config.maxCreatesPerMinutePerIp(), ONE_MINUTE_NANOS)
        );
        return limiter.tryAcquire(nowNanos);
    }

    void pruneStale() {
        SlidingWindowLimiter.pruneStale(createLimitersByIp, System.nanoTime());
    }

    private static String extractRemoteIp(WebSocket conn) {
        if (conn == null || conn.getRemoteSocketAddress() == null
                || conn.getRemoteSocketAddress().getAddress() == null) {
            return "unknown";
        }
        return conn.getRemoteSocketAddress().getAddress().getHostAddress();
    }
}
