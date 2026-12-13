package dev.freebuff.core.event;

/**
 * Published during world rendering (3D phase) — ESPs, tracers and overlays
 * that live in world space. The adapter publishes it after camera setup with
 * camera transform state applied, so listeners can translate world
 * coordinates into the current model-view space.
 */
public final class EventRender3D extends Event {

    /** Frame delta in seconds. */
    public float partialTicks;

    /** Camera X (interpolated, world space). */
    public double cameraX;

    /** Camera Y (interpolated, world space). */
    public double cameraY;

    /** Camera Z (interpolated, world space). */
    public double cameraZ;
}
