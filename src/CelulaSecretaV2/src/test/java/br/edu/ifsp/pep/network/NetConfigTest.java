package br.edu.ifsp.pep.network;

import br.edu.ifsp.pep.protocol.ProtocolConstants;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class NetConfigTest {

    @Test
    void defaultLocalIsLoopbackWsAndUsesProtocolMaxBytes() {
        NetConfig cfg = NetConfig.defaultLocal();
        assertEquals(URI.create("ws://127.0.0.1:8080/ws"), cfg.relayUri());
        assertFalse(cfg.allowInsecureWs());
        assertEquals(ProtocolConstants.MAX_PAYLOAD_BYTES, cfg.maxFrameBytes());
    }

    @Test
    void acceptsWssForPublicHost() {
        NetConfig cfg = NetConfig.from("wss://relay.celulasecreta.ifsp.edu.br/ws", false);
        assertEquals("wss", cfg.relayUri().getScheme());
    }

    @Test
    void acceptsWsForLoopbackHostsIncludingExpandedIpv6() {
        assertDoesNotThrow(() -> NetConfig.from("ws://localhost:8080/ws", false));
        assertDoesNotThrow(() -> NetConfig.from("ws://127.0.0.1:8080/ws", false));
        assertDoesNotThrow(() -> NetConfig.from("ws://127.10.20.30:8080/ws", false));
        assertDoesNotThrow(() -> NetConfig.from("ws://[::1]:8080/ws", false));
        assertDoesNotThrow(() -> NetConfig.from("ws://[0:0:0:0:0:0:0:1]:8080/ws", false));
        assertTrue(NetConfig.isLoopbackHost("[0:0:0:0:0:0:0:1]"));
        assertTrue(NetConfig.isLoopbackHost("0:0:0:0:0:0:0:1"));
    }

    @Test
    void rejectsInsecureWsForNonLoopbackWithoutOptIn() {
        assertThrows(IllegalArgumentException.class,
                () -> NetConfig.from("ws://192.168.1.50:8080/ws", false));
        assertThrows(IllegalArgumentException.class,
                () -> NetConfig.from("ws://relay.exemplo.org/ws", false));
    }

    @Test
    void allowsInsecureWsForLanWhenExplicitlyEnabled() {
        NetConfig cfg = NetConfig.from("ws://192.168.1.50:8080/ws", true);
        assertTrue(cfg.allowInsecureWs());
        assertEquals("192.168.1.50", cfg.relayUri().getHost());
    }

    @Test
    void rejectsInvalidSchemeAndDurations() {
        assertThrows(IllegalArgumentException.class, () -> NetConfig.from("http://127.0.0.1:8080/ws", true));
        assertThrows(IllegalArgumentException.class, () -> NetConfig.from("wss:///ws", false));
        assertThrows(IllegalArgumentException.class, () -> new NetConfig(
                URI.create("wss://relay.exemplo.org/ws"),
                false,
                Duration.ofSeconds(8),
                Duration.ofSeconds(15),
                Duration.ofSeconds(15),
                Duration.ofSeconds(45),
                ProtocolConstants.MAX_PAYLOAD_BYTES,
                Duration.ofSeconds(5)
        ));
        assertThrows(IllegalArgumentException.class, () -> new NetConfig(
                URI.create("wss://relay.exemplo.org/ws"),
                false,
                Duration.ofSeconds(8),
                Duration.ofSeconds(15),
                Duration.ofSeconds(40),
                Duration.ofSeconds(45),
                0,
                Duration.ofSeconds(5)
        ));
    }

    @Test
    void systemPropertyOverridesEnvironmentVariable() {
        NetConfig propWins = NetConfig.fromSources(
                "wss://prop.exemplo.org/ws",
                "wss://env.exemplo.org/ws",
                "false",
                "true"
        );
        assertEquals(URI.create("wss://prop.exemplo.org/ws"), propWins.relayUri());
        assertFalse(propWins.allowInsecureWs());

        NetConfig envFallback = NetConfig.fromSources(
                null,
                "ws://192.168.0.10:8080/ws",
                null,
                "true"
        );
        assertEquals(URI.create("ws://192.168.0.10:8080/ws"), envFallback.relayUri());
        assertTrue(envFallback.allowInsecureWs());

        NetConfig defaultFallback = NetConfig.fromSources("  ", "", null, null);
        assertEquals(URI.create(NetConfig.DEFAULT_LOCAL_RELAY_URL), defaultFallback.relayUri());
        assertFalse(defaultFallback.allowInsecureWs());
    }

    @Test
    void fromEnvironmentReadsSystemProperty() {
        String prevUrl = System.getProperty(NetConfig.PROP_RELAY_URL);
        String prevAllow = System.getProperty(NetConfig.PROP_ALLOW_INSECURE_WS);
        try {
            System.setProperty(NetConfig.PROP_RELAY_URL, "wss://teste.local/ws");
            System.setProperty(NetConfig.PROP_ALLOW_INSECURE_WS, "false");
            NetConfig cfg = NetConfig.fromEnvironment();
            assertEquals(URI.create("wss://teste.local/ws"), cfg.relayUri());
        } finally {
            restoreProp(NetConfig.PROP_RELAY_URL, prevUrl);
            restoreProp(NetConfig.PROP_ALLOW_INSECURE_WS, prevAllow);
        }
    }

    private static void restoreProp(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }
}
