package dev.freebuff.core.event;

/**
 * Published when a world/server session starts or ends. HUD modules use this
 * to reset session stats; modules that accumulate per-world state must clear
 * it here.
 */
public final class EventWorldLoad extends Event {

    /** true if a world just loaded, false if it was just unloaded. */
    public boolean loaded;
}
