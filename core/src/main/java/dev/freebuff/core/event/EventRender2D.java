package dev.freebuff.core.event;

/**
 * Published every 2D HUD/GUI frame (overlay phase).
 *
 * <p>Coordinates are GUI-space pixels. The adapter normalizes both targets so
 * one unit == one design pixel; layout code stays identical on 1.8.9 and 1.21.1.</p>
 *
 * <p>The singleton instance is reused every frame — read fields, never cache
 * the event object.</p>
 */
public final class EventRender2D extends Event {

    /** GUI-space width of the viewport. */
    public float width;

    /** GUI-space height of the viewport. */
    public float height;

    /** Time since the previous frame in seconds (for animations). */
    public float frameDelta;
}
