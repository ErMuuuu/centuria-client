package dev.freebuff.core.util;

/**
 * Monotonic millisecond timer. Backed by nanoTime so it is immune to wall
 * clock adjustments.
 */
public final class Timer {

    private long startNanos;

    public Timer() {
        this.reset();
    }

    public static Timer start() {
        return new Timer();
    }

    public void reset() {
        this.startNanos = System.nanoTime();
    }

    /** @return milliseconds elapsed since the last reset. */
    public long elapsedMs() {
        return (System.nanoTime() - this.startNanos) / 1_000_000L;
    }

    /** @return true if {@code ms} have elapsed (and resets when they have). */
    public boolean hasElapsed(long ms) {
        if (this.elapsedMs() >= ms) {
            this.reset();
            return true;
        }
        return false;
    }
}
