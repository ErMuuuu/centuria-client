package dev.freebuff.core.event;

/**
 * Dispatch order control for subscribers. Higher priority runs first.
 * Listeners on the same priority keep registration order (stable).
 */
public enum Priority {
    LOWEST(0), LOW(1), NORMAL(2), HIGH(3), HIGHEST(4);

    private final int weight;

    Priority(int weight) {
        this.weight = weight;
    }

    public int getWeight() {
        return this.weight;
    }
}
