package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ProtocolConstants;

import java.time.Duration;
import java.util.Map;

/**
 * Configuração imutável do micro-servidor relay WebSocket.
 */
public record RelayConfig(
        String host,
        int port,
        int healthPort,
        String wsPath,
        int maxRooms,
        Duration waitingTtl,
        Duration idleTtl,
        Duration graceWindow,
        int maxPayloadBytes,
        int maxMessagesPerSecond,
        int maxCreatesPerMinutePerIp,
        int ringBufferSize
) {
    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 8080;
    public static final int DEFAULT_HEALTH_PORT = 0;
    public static final String DEFAULT_WS_PATH = "/ws";
    public static final int DEFAULT_MAX_ROOMS = 500;
    public static final Duration DEFAULT_WAITING_TTL = Duration.ofMinutes(10);
    public static final Duration DEFAULT_IDLE_TTL = Duration.ofMinutes(30);
    public static final Duration DEFAULT_GRACE_WINDOW = Duration.ofSeconds(45);
    public static final int DEFAULT_MAX_MESSAGES_PER_SECOND = 20;
    public static final int DEFAULT_MAX_CREATES_PER_MINUTE_PER_IP = 10;
    public static final int DEFAULT_RING_BUFFER_SIZE = ProtocolConstants.DEFAULT_RING_BUFFER_SIZE;

    public RelayConfig {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host não pode ser nulo ou vazio.");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("port deve estar entre 0 e 65535.");
        }
        if (healthPort < 0 || healthPort > 65535) {
            throw new IllegalArgumentException("healthPort deve estar entre 0 e 65535.");
        }
        if (wsPath == null || !wsPath.startsWith("/")) {
            throw new IllegalArgumentException("wsPath deve começar com '/'.");
        }
        if (maxRooms <= 0) {
            throw new IllegalArgumentException("maxRooms deve ser > 0.");
        }
        if (waitingTtl == null || waitingTtl.isZero() || waitingTtl.isNegative()) {
            throw new IllegalArgumentException("waitingTtl deve ser > 0.");
        }
        if (idleTtl == null || idleTtl.isZero() || idleTtl.isNegative()) {
            throw new IllegalArgumentException("idleTtl deve ser > 0.");
        }
        if (graceWindow == null || graceWindow.isZero() || graceWindow.isNegative()) {
            throw new IllegalArgumentException("graceWindow deve ser > 0.");
        }
        if (maxPayloadBytes <= 0 || maxPayloadBytes > ProtocolConstants.MAX_PAYLOAD_BYTES) {
            throw new IllegalArgumentException("maxPayloadBytes deve estar entre 1 e " + ProtocolConstants.MAX_PAYLOAD_BYTES + ".");
        }
        if (maxMessagesPerSecond <= 0) {
            throw new IllegalArgumentException("maxMessagesPerSecond deve ser > 0.");
        }
        if (maxCreatesPerMinutePerIp <= 0) {
            throw new IllegalArgumentException("maxCreatesPerMinutePerIp deve ser > 0.");
        }
        if (ringBufferSize <= 0) {
            throw new IllegalArgumentException("ringBufferSize deve ser > 0.");
        }
    }

    public static RelayConfig defaults() {
        return new RelayConfig(
                DEFAULT_HOST,
                DEFAULT_PORT,
                DEFAULT_HEALTH_PORT,
                DEFAULT_WS_PATH,
                DEFAULT_MAX_ROOMS,
                DEFAULT_WAITING_TTL,
                DEFAULT_IDLE_TTL,
                DEFAULT_GRACE_WINDOW,
                ProtocolConstants.MAX_PAYLOAD_BYTES,
                DEFAULT_MAX_MESSAGES_PER_SECOND,
                DEFAULT_MAX_CREATES_PER_MINUTE_PER_IP,
                DEFAULT_RING_BUFFER_SIZE
        );
    }

    public static RelayConfig fromEnvironment() {
        return fromEnvironment(System.getenv());
    }

    public static RelayConfig fromEnvironment(Map<String, String> env) {
        String host = readString(env, "RELAY_HOST", DEFAULT_HOST);
        int port = readPort(env);
        int healthPort = readInt(env, "RELAY_HEALTH_PORT", DEFAULT_HEALTH_PORT, 0, 65535);
        String wsPath = readString(env, "RELAY_WS_PATH", DEFAULT_WS_PATH);
        int maxRooms = readInt(env, "RELAY_MAX_ROOMS", DEFAULT_MAX_ROOMS, 1, 100_000);
        Duration waitingTtl = Duration.ofSeconds(readInt(env, "RELAY_WAITING_TTL_SECONDS", (int) DEFAULT_WAITING_TTL.toSeconds(), 1, 86_400));
        Duration idleTtl = Duration.ofSeconds(readInt(env, "RELAY_IDLE_TTL_SECONDS", (int) DEFAULT_IDLE_TTL.toSeconds(), 1, 86_400));
        Duration graceWindow = Duration.ofSeconds(readInt(env, "RELAY_GRACE_WINDOW_SECONDS", (int) DEFAULT_GRACE_WINDOW.toSeconds(), 1, 600));
        int maxPayloadBytes = readInt(env, "RELAY_MAX_PAYLOAD_BYTES", ProtocolConstants.MAX_PAYLOAD_BYTES, 1, ProtocolConstants.MAX_PAYLOAD_BYTES);
        int maxMsgs = readInt(env, "RELAY_MAX_MESSAGES_PER_SECOND", DEFAULT_MAX_MESSAGES_PER_SECOND, 1, 10_000);
        int maxCreates = readInt(env, "RELAY_MAX_CREATES_PER_MINUTE_PER_IP", DEFAULT_MAX_CREATES_PER_MINUTE_PER_IP, 1, 10_000);
        int ringSize = readInt(env, "RELAY_RING_BUFFER_SIZE", DEFAULT_RING_BUFFER_SIZE, 1, 4_096);

        return new RelayConfig(host, port, healthPort, wsPath, maxRooms, waitingTtl, idleTtl, graceWindow,
                maxPayloadBytes, maxMsgs, maxCreates, ringSize);
    }

    private static int readPort(Map<String, String> env) {
        String relayPort = env.get("RELAY_PORT");
        if (relayPort != null && !relayPort.isBlank()) {
            return readInt(env, "RELAY_PORT", DEFAULT_PORT, 0, 65535);
        }
        return readInt(env, "PORT", DEFAULT_PORT, 0, 65535);
    }

    private static String readString(Map<String, String> env, String key, String defaultValue) {
        String value = env.get(key);
        return (value == null || value.isBlank()) ? defaultValue : value.trim();
    }

    private static int readInt(Map<String, String> env, String key, int defaultValue, int min, int max) {
        String raw = env.get(key);
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            if (parsed < min || parsed > max) {
                throw new IllegalArgumentException("Variável " + key + " fora da faixa [" + min + ", " + max + "]: " + parsed);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Variável " + key + " deve ser um inteiro válido: " + raw, e);
        }
    }
}
