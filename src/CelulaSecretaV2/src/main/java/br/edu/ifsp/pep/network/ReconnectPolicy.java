package br.edu.ifsp.pep.network;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Política pura de backoff exponencial com jitter para reconexão WebSocket.
 */
public final class ReconnectPolicy {

    public static final Duration DEFAULT_BASE_DELAY = Duration.ofSeconds(1);
    public static final Duration DEFAULT_MAX_DELAY = Duration.ofSeconds(16);
    public static final Duration DEFAULT_MAX_WINDOW = Duration.ofSeconds(45);
    public static final double DEFAULT_JITTER_FACTOR = 0.2;

    private final Duration baseDelay;
    private final Duration maxDelay;
    private final Duration maxWindow;
    private final double jitterFactor;
    private final DoubleSupplier randomUnit;

    public ReconnectPolicy() {
        this(DEFAULT_BASE_DELAY, DEFAULT_MAX_DELAY, DEFAULT_MAX_WINDOW, DEFAULT_JITTER_FACTOR);
    }

    public ReconnectPolicy(Duration baseDelay, Duration maxDelay, Duration maxWindow, double jitterFactor) {
        this(baseDelay, maxDelay, maxWindow, jitterFactor, () -> ThreadLocalRandom.current().nextDouble());
    }

    public ReconnectPolicy(Duration baseDelay,
                           Duration maxDelay,
                           Duration maxWindow,
                           double jitterFactor,
                           DoubleSupplier randomUnit) {
        if (baseDelay == null || baseDelay.isZero() || baseDelay.isNegative()) {
            throw new IllegalArgumentException("baseDelay deve ser positivo.");
        }
        if (maxDelay == null || maxDelay.compareTo(baseDelay) < 0) {
            throw new IllegalArgumentException("maxDelay deve ser maior ou igual a baseDelay.");
        }
        if (maxWindow == null || maxWindow.isZero() || maxWindow.isNegative()) {
            throw new IllegalArgumentException("maxWindow deve ser positivo.");
        }
        if (Double.isNaN(jitterFactor) || jitterFactor < 0.0 || jitterFactor > 1.0) {
            throw new IllegalArgumentException("jitterFactor deve estar entre 0.0 e 1.0.");
        }
        this.baseDelay = baseDelay;
        this.maxDelay = maxDelay;
        this.maxWindow = maxWindow;
        this.jitterFactor = jitterFactor;
        this.randomUnit = Objects.requireNonNull(randomUnit, "randomUnit não pode ser nulo.");
    }

    /**
     * Calcula o atraso até a próxima tentativa (attempt >= 0) com teto em maxDelay e jitter simétrico.
     */
    public Duration nextDelay(int attempt) {
        if (attempt < 0) {
            throw new IllegalArgumentException("attempt deve ser >= 0.");
        }
        long baseMs = baseDelay.toMillis();
        long maxMs = maxDelay.toMillis();

        double rawExp = attempt >= 30 ? maxMs : (double) baseMs * (1L << attempt);
        double cappedMs = Math.min(rawExp, maxMs);

        double unit = randomUnit.getAsDouble();
        double boundedUnit = Math.max(0.0, Math.min(1.0, unit));
        double multiplier = 1.0 + (boundedUnit * 2.0 - 1.0) * jitterFactor;

        long delayMs = Math.round(cappedMs * multiplier);
        long clampedMs = Math.max(0L, Math.min(maxMs, delayMs));
        return Duration.ofMillis(clampedMs);
    }

    /**
     * Indica se ainda está dentro da janela máxima de reconexão.
     */
    public boolean shouldRetry(Duration elapsed) {
        return elapsed != null && !elapsed.isNegative() && elapsed.compareTo(maxWindow) < 0;
    }

    public Duration getBaseDelay() {
        return baseDelay;
    }

    public Duration getMaxDelay() {
        return maxDelay;
    }

    public Duration getMaxWindow() {
        return maxWindow;
    }

    public double getJitterFactor() {
        return jitterFactor;
    }
}
