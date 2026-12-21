package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ProtocolConstants;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;

/**
 * Configuração imutável do cliente WebSocket para conexão ao micro-servidor relay.
 * <p>
 * Nota: {@code healthTimeout} fica reservado para sondas futuras em {@code /healthz} (etapa de deploy).
 */
public record NetConfig(
        URI relayUri,
        boolean allowInsecureWs,
        Duration connectTimeout,
        Duration pingInterval,
        Duration pongTimeout,
        Duration reconnectGraceWindow,
        int maxFrameBytes,
        Duration healthTimeout
) {
    public static final String ENV_RELAY_URL = "CELULASECRETA_RELAY_URL";
    public static final String PROP_RELAY_URL = "celulasecreta.relay.url";
    public static final String ENV_ALLOW_INSECURE_WS = "CELULASECRETA_ALLOW_INSECURE_WS";
    public static final String PROP_ALLOW_INSECURE_WS = "celulasecreta.relay.allowInsecureWs";
    public static final String DEFAULT_LOCAL_RELAY_URL = "ws://127.0.0.1:8080/ws";

    public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(8);
    public static final Duration DEFAULT_PING_INTERVAL = Duration.ofSeconds(15);
    public static final Duration DEFAULT_PONG_TIMEOUT = Duration.ofSeconds(40);
    public static final Duration DEFAULT_RECONNECT_GRACE_WINDOW = Duration.ofSeconds(45);
    public static final int DEFAULT_MAX_FRAME_BYTES = ProtocolConstants.MAX_PAYLOAD_BYTES;
    public static final Duration DEFAULT_HEALTH_TIMEOUT = Duration.ofSeconds(5);

    public NetConfig {
        if (relayUri == null) {
            throw new IllegalArgumentException("relayUri não pode ser nulo.");
        }
        String scheme = relayUri.getScheme() == null ? "" : relayUri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("ws") && !scheme.equals("wss")) {
            throw new IllegalArgumentException("Esquema de relay inválido: '" + scheme + "' (use ws ou wss).");
        }
        String host = relayUri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Host do relay ausente ou inválido em: " + relayUri);
        }
        if (scheme.equals("ws") && !isLoopbackHost(host) && !allowInsecureWs) {
            throw new IllegalArgumentException(
                    "Conexão insegura ws:// recusada para host não-loopback '" + host
                    + "'. Use wss:// ou habilite explicitamente " + PROP_ALLOW_INSECURE_WS + "=true."
            );
        }
        requirePositive(connectTimeout, "connectTimeout");
        requirePositive(pingInterval, "pingInterval");
        requirePositive(pongTimeout, "pongTimeout");
        requirePositive(reconnectGraceWindow, "reconnectGraceWindow");
        requirePositive(healthTimeout, "healthTimeout");
        if (pongTimeout.compareTo(pingInterval) <= 0) {
            throw new IllegalArgumentException("pongTimeout deve ser maior que pingInterval.");
        }
        if (maxFrameBytes <= 0) {
            throw new IllegalArgumentException("maxFrameBytes deve ser positivo.");
        }
    }

    /**
     * Resolve a configuração com precedência: propriedade JVM ({@code -D}) &gt; variável de ambiente &gt; padrão local.
     */
    public static NetConfig fromEnvironment() {
        return fromSources(
                System.getProperty(PROP_RELAY_URL),
                System.getenv(ENV_RELAY_URL),
                System.getProperty(PROP_ALLOW_INSECURE_WS),
                System.getenv(ENV_ALLOW_INSECURE_WS)
        );
    }

    static NetConfig fromSources(String propUrl, String envUrl, String propAllow, String envAllow) {
        String resolvedUrl = firstNonBlank(propUrl, envUrl, DEFAULT_LOCAL_RELAY_URL);
        boolean allowInsecure = (propAllow != null && !propAllow.isBlank())
                ? Boolean.parseBoolean(propAllow.trim())
                : Boolean.parseBoolean(envAllow == null ? "false" : envAllow.trim());
        return from(resolvedUrl, allowInsecure);
    }

    public static NetConfig from(String rawUrl, boolean allowInsecureWs) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("URL do relay não pode ser vazia.");
        }
        URI uri = URI.create(rawUrl.trim());
        return new NetConfig(
                uri,
                allowInsecureWs,
                DEFAULT_CONNECT_TIMEOUT,
                DEFAULT_PING_INTERVAL,
                DEFAULT_PONG_TIMEOUT,
                DEFAULT_RECONNECT_GRACE_WINDOW,
                DEFAULT_MAX_FRAME_BYTES,
                DEFAULT_HEALTH_TIMEOUT
        );
    }

    public static NetConfig defaultLocal() {
        return from(DEFAULT_LOCAL_RELAY_URL, false);
    }

    static boolean isLoopbackHost(String host) {
        String normalized = host.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("localhost")
                || normalized.equals("::1")
                || normalized.equals("[::1]")
                || normalized.equals("0:0:0:0:0:0:0:1")
                || normalized.equals("[0:0:0:0:0:0:0:1]")) {
            return true;
        }
        String[] parts = normalized.split("\\.");
        if (parts.length != 4 || !parts[0].equals("127")) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) {
                return false;
            }
            for (int i = 0; i < part.length(); i++) {
                if (!Character.isDigit(part.charAt(i))) {
                    return false;
                }
            }
            int octet = Integer.parseInt(part);
            if (octet < 0 || octet > 255) {
                return false;
            }
        }
        return true;
    }

    private static void requirePositive(Duration value, String name) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " deve ser uma duração positiva.");
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return DEFAULT_LOCAL_RELAY_URL;
    }
}
