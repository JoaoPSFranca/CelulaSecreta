package br.edu.ifsp.pep.relay;

import br.edu.ifsp.pep.protocol.ProtocolConstants;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RelayConfigTest {

    @Test
    void defaultsMatchExpectedValues() {
        RelayConfig cfg = RelayConfig.defaults();
        assertEquals("127.0.0.1", cfg.host());
        assertEquals(8080, cfg.port());
        assertEquals(0, cfg.healthPort());
        assertEquals("/ws", cfg.wsPath());
        assertEquals(500, cfg.maxRooms());
        assertEquals(Duration.ofMinutes(10), cfg.waitingTtl());
        assertEquals(Duration.ofMinutes(30), cfg.idleTtl());
        assertEquals(Duration.ofSeconds(45), cfg.graceWindow());
        assertEquals(ProtocolConstants.MAX_PAYLOAD_BYTES, cfg.maxPayloadBytes());
        assertEquals(20, cfg.maxMessagesPerSecond());
        assertEquals(10, cfg.maxCreatesPerMinutePerIp());
        assertEquals(ProtocolConstants.DEFAULT_RING_BUFFER_SIZE, cfg.ringBufferSize());
    }

    @Test
    void fromEnvironmentParsesOverridesAndFallsBackOnBlank() {
        RelayConfig cfg = RelayConfig.fromEnvironment(Map.ofEntries(
                Map.entry("RELAY_HOST", "0.0.0.0"),
                Map.entry("RELAY_PORT", "9090"),
                Map.entry("RELAY_HEALTH_PORT", "9091"),
                Map.entry("RELAY_WS_PATH", "/game"),
                Map.entry("RELAY_MAX_ROOMS", "100"),
                Map.entry("RELAY_WAITING_TTL_SECONDS", "120"),
                Map.entry("RELAY_IDLE_TTL_SECONDS", "600"),
                Map.entry("RELAY_GRACE_WINDOW_SECONDS", "30"),
                Map.entry("RELAY_MAX_PAYLOAD_BYTES", "32768"),
                Map.entry("RELAY_MAX_MESSAGES_PER_SECOND", "50"),
                Map.entry("RELAY_MAX_CREATES_PER_MINUTE_PER_IP", "5"),
                Map.entry("RELAY_RING_BUFFER_SIZE", "64")
        ));
        assertEquals("0.0.0.0", cfg.host());
        assertEquals(9090, cfg.port());
        assertEquals(9091, cfg.healthPort());
        assertEquals("/game", cfg.wsPath());
        assertEquals(100, cfg.maxRooms());
        assertEquals(Duration.ofSeconds(120), cfg.waitingTtl());
        assertEquals(Duration.ofSeconds(600), cfg.idleTtl());
        assertEquals(Duration.ofSeconds(30), cfg.graceWindow());
        assertEquals(32768, cfg.maxPayloadBytes());
        assertEquals(50, cfg.maxMessagesPerSecond());
        assertEquals(5, cfg.maxCreatesPerMinutePerIp());
        assertEquals(64, cfg.ringBufferSize());

        RelayConfig fallback = RelayConfig.fromEnvironment(Map.of("RELAY_HOST", "   ", "RELAY_PORT", ""));
        assertEquals(RelayConfig.defaults(), fallback);
    }

    @Test
    void rejectsInvalidBoundsAndMalformedEnvValues() {
        assertThrows(IllegalArgumentException.class, () -> RelayConfig.fromEnvironment(Map.of("RELAY_PORT", "abc")));
        assertThrows(IllegalArgumentException.class, () -> RelayConfig.fromEnvironment(Map.of("RELAY_PORT", "70000")));
        assertThrows(IllegalArgumentException.class, () -> RelayConfig.fromEnvironment(Map.of("RELAY_WS_PATH", "ws")));
        assertThrows(IllegalArgumentException.class, () -> RelayConfig.fromEnvironment(Map.of("RELAY_MAX_ROOMS", "0")));
        assertThrows(IllegalArgumentException.class, () -> RelayConfig.fromEnvironment(Map.of("RELAY_MAX_PAYLOAD_BYTES", "999999")));
        assertThrows(IllegalArgumentException.class, () -> new RelayConfig(
                "", 8080, 0, "/ws", 10, Duration.ofSeconds(10), Duration.ofSeconds(10),
                Duration.ofSeconds(5), 1024, 10, 5, 16));
        assertThrows(IllegalArgumentException.class, () -> new RelayConfig(
                "127.0.0.1", 8080, 0, "/ws", 10, Duration.ZERO, Duration.ofSeconds(10),
                Duration.ofSeconds(5), 1024, 10, 5, 16));
        assertThrows(IllegalArgumentException.class, () -> RelayConfig.fromEnvironment(Map.of("PORT", "abc")));
        assertThrows(IllegalArgumentException.class, () -> RelayConfig.fromEnvironment(Map.of("PORT", "70000")));
        assertThrows(IllegalArgumentException.class, () -> new RelayConfig(
                "127.0.0.1", 8080, 0, "/ws", 10, Duration.ofSeconds(10), Duration.ofSeconds(10),
                Duration.ofSeconds(5), 1024, 10, 5, 0));
    }

    @Test
    void supportsPaasPortFallbackAndHealthPortZeroDisablesHealthServer() throws Exception {
        // PORT isolado
        RelayConfig paasOnly = RelayConfig.fromEnvironment(Map.of("PORT", "3000"));
        assertEquals(3000, paasOnly.port());

        // RELAY_PORT prevalece sobre PORT
        RelayConfig relayWins = RelayConfig.fromEnvironment(Map.of("RELAY_PORT", "9090", "PORT", "3000"));
        assertEquals(9090, relayWins.port());

        // RELAY_PORT em branco cai para PORT
        RelayConfig blankFallsBack = RelayConfig.fromEnvironment(Map.of("RELAY_PORT", "  ", "PORT", "4000"));
        assertEquals(4000, blankFallsBack.port());

        // RELAY_HEALTH_PORT=0 desativa HealthHttpServer com segurança
        RelayConfig noHealth = RelayConfig.fromEnvironment(Map.of(
                "RELAY_HOST", "127.0.0.1",
                "RELAY_PORT", "0",
                "RELAY_HEALTH_PORT", "0"
        ));
        assertEquals(0, noHealth.healthPort());
        RelayServer server = new RelayServer(noHealth);
        try {
            server.startAndAwait(Duration.ofSeconds(5));
            assertEquals(-1, server.getActualHealthPort());
            assertTrue(server.getActualPort() > 0);
        } finally {
            server.stopRelay(500);
        }
    }
}
