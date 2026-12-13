package dev.freebuff.core.render;

/**
 * Allocation-free easing helpers for HUD and GUI animations.
 *
 * <p>All functions are pure — safe to call every frame with no GC pressure.</p>
 */
public final class Animation {

    private Animation() {
    }

    /** Standard ease-out curve (fast start, smooth landing). */
    public static float easeOutCubic(float t) {
        t = clamp01(t);
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    /** Smoothstep — symmetric ease in/out. */
    public static float smoothstep(float t) {
        t = clamp01(t);
        return t * t * (3.0f - 2.0f * t);
    }

    /**
     * Frame-rate independent exponential approach.
     *
     * @param current current value
     * @param target  value to approach
     * @param speed   responsiveness; 20 = very snappy, 8 = lazy
     * @param dt      frame delta in seconds
     * @return new current value
     */
    public static float approach(float current, float target, float speed, float dt) {
        if (current == target) {
            return target;
        }
        float factor = 1.0f - (float) Math.exp(-speed * dt);
        return current + (target - current) * factor;
    }

    /** Linear interpolation. */
    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** Clamps to [0,1]. */
    public static float clamp01(float v) {
        return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
    }

    /** Clamps to [min,max]. */
    public static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }
}
