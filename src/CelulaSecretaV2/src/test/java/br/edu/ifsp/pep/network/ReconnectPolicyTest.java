package br.edu.ifsp.pep.network;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class ReconnectPolicyTest {

    @Test
    void exponentialBackoffWithoutJitterAndCap() {
        ReconnectPolicy policy = new ReconnectPolicy(
                Duration.ofSeconds(1),
                Duration.ofSeconds(16),
                Duration.ofSeconds(45),
                0.0,
                () -> 0.5
        );
        assertEquals(Duration.ofSeconds(1), policy.nextDelay(0));
        assertEquals(Duration.ofSeconds(2), policy.nextDelay(1));
        assertEquals(Duration.ofSeconds(4), policy.nextDelay(2));
        assertEquals(Duration.ofSeconds(8), policy.nextDelay(3));
        assertEquals(Duration.ofSeconds(16), policy.nextDelay(4));
        assertEquals(Duration.ofSeconds(16), policy.nextDelay(100));
    }

    @Test
    void jitterBoundsClampedToMaxDelay() {
        ReconnectPolicy low = new ReconnectPolicy(
                Duration.ofSeconds(1), Duration.ofSeconds(16), Duration.ofSeconds(45), 0.2, () -> 0.0);
        ReconnectPolicy high = new ReconnectPolicy(
                Duration.ofSeconds(1), Duration.ofSeconds(16), Duration.ofSeconds(45), 0.2, () -> 1.0);

        assertEquals(Duration.ofMillis(800), low.nextDelay(0));
        assertEquals(Duration.ofMillis(1200), high.nextDelay(0));
        assertEquals(Duration.ofSeconds(16), high.nextDelay(5));
    }

    @Test
    void shouldRetryRespectsWindow() {
        ReconnectPolicy policy = new ReconnectPolicy();
        assertTrue(policy.shouldRetry(Duration.ZERO));
        assertTrue(policy.shouldRetry(Duration.ofSeconds(44)));
        assertFalse(policy.shouldRetry(Duration.ofSeconds(45)));
        assertFalse(policy.shouldRetry(Duration.ofSeconds(60)));
        assertFalse(policy.shouldRetry(Duration.ofSeconds(-1)));
        assertFalse(policy.shouldRetry(null));
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new ReconnectPolicy(
                Duration.ZERO, Duration.ofSeconds(10), Duration.ofSeconds(30), 0.2));
        assertThrows(IllegalArgumentException.class, () -> new ReconnectPolicy(
                Duration.ofSeconds(5), Duration.ofSeconds(2), Duration.ofSeconds(30), 0.2));
        assertThrows(IllegalArgumentException.class, () -> new ReconnectPolicy(
                Duration.ofSeconds(1), Duration.ofSeconds(10), Duration.ofSeconds(30), 1.5));
        ReconnectPolicy policy = new ReconnectPolicy();
        assertThrows(IllegalArgumentException.class, () -> policy.nextDelay(-1));
    }
}
