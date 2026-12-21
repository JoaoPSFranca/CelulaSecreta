package br.edu.ifsp.pep.relay;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;

/**
 * Limitador de taxa por janela deslizante baseado em {@code System.nanoTime()}.
 */
public final class SlidingWindowLimiter {

    private final int maxEvents;
    private final long windowNanos;
    private final Deque<Long> timestamps = new ArrayDeque<>();
    private volatile long lastSeenNanos;

    public SlidingWindowLimiter(int maxEvents, long windowNanos) {
        if (maxEvents <= 0 || windowNanos <= 0L) {
            throw new IllegalArgumentException("maxEvents e windowNanos devem ser > 0.");
        }
        this.maxEvents = maxEvents;
        this.windowNanos = windowNanos;
        this.lastSeenNanos = System.nanoTime();
    }

    public synchronized boolean tryAcquire(long nowNanos) {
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

    public boolean isStale(long nowNanos) {
        return (nowNanos - lastSeenNanos) > (windowNanos * 2L);
    }

    public static void pruneStale(Map<String, SlidingWindowLimiter> limiters, long nowNanos) {
        if (limiters != null && !limiters.isEmpty()) {
            limiters.entrySet().removeIf(entry -> entry.getValue().isStale(nowNanos));
        }
    }
}
