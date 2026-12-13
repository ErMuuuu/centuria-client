package dev.freebuff.core.event;

/**
 * Published once per client tick. Cheaper than per-frame events — use for
 * logic that does not need to run every frame (cooldowns, CPS sampling, HUD
 * data refresh).
 */
public final class EventTick extends Event {
}
