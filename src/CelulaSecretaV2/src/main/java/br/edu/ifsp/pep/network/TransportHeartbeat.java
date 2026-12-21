package br.edu.ifsp.pep.network;

import java.time.Duration;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/**
 * Gerencia o heartbeat periódico ({@code PING}) e detecção de {@code pongTimeout} para uma época de socket.
 */
final class TransportHeartbeat {

    private final ScheduledExecutorService scheduler;
    private final long pingIntervalMs;
    private final long pongTimeoutNanos;
    private final LongSupplier currentEpochSupplier;

    private volatile long lastInboundActivityNanos;
    private ScheduledFuture<?> pingTask;

    TransportHeartbeat(
            ScheduledExecutorService scheduler,
            Duration pingInterval,
            Duration pongTimeout,
            LongSupplier currentEpochSupplier
    ) {
        this.scheduler = scheduler;
        this.pingIntervalMs = Math.max(50L, pingInterval.toMillis());
        this.pongTimeoutNanos = pongTimeout.toNanos();
        this.currentEpochSupplier = currentEpochSupplier;
        this.lastInboundActivityNanos = System.nanoTime();
    }

    void touch() {
        this.lastInboundActivityNanos = System.nanoTime();
    }

    synchronized void start(long epoch, LongConsumer onSendPing, LongConsumer onPongTimeout) {
        stop();
        this.lastInboundActivityNanos = System.nanoTime();
        this.pingTask = scheduler.scheduleAtFixedRate(() -> {
            if (epoch != currentEpochSupplier.getAsLong()) {
                return;
            }
            if ((System.nanoTime() - lastInboundActivityNanos) >= pongTimeoutNanos) {
                onPongTimeout.accept(epoch);
                return;
            }
            onSendPing.accept(epoch);
        }, pingIntervalMs, pingIntervalMs, TimeUnit.MILLISECONDS);
    }

    synchronized void stop() {
        if (pingTask != null) {
            pingTask.cancel(false);
            pingTask = null;
        }
    }
}
