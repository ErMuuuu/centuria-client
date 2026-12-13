package dev.freebuff.centuria;

import org.lwjgl.glfw.GLFW;

/**
 * Raw GLFW input polling for the hold keys: zoom (C) and freelook
 * (right Alt). Polling instead of registered keybinds keeps the behaviour
 * Lunar-style — hold to activate, works everywhere, zero conflicts with
 * vanilla binds.
 *
 * <p>Freelook accumulates mouse-delta angles in {@link #yawOffset} /
 * {@link #pitchOffset} while held; the camera mixin reads them instead of
 * the player's rotations. The player's real rotations are never touched.</p>
 */
public final class CenturiaInput {

    private static boolean zoomHeld;
    private static boolean freelookHeld;
    private static boolean freelookWasHeld;

    /** Toggle-sneak latch state (flip on each fresh press of the sneak key). */
    private static boolean sneakLatched;
    private static boolean sneakWasPressed;

    /** Freelook camera offsets (degrees), reset on each engage. */
    public static float yawOffset;
    public static float pitchOffset;

    private CenturiaInput() {
    }

    /** Called once per client tick from the MinecraftClient mixin. */
    public static void updateHolds() {
        try {
            long window = GLFW.glfwGetCurrentContext();
            if (window == 0) {
                zoomHeld = false;
                freelookHeld = false;
                return;
            }
            zoomHeld = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_C) == GLFW.GLFW_PRESS;
            freelookHeld = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS;
            if (!freelookHeld && freelookWasHeld) {
                yawOffset = 0;
                pitchOffset = 0;
            }
            freelookWasHeld = freelookHeld;
        } catch (Throwable ignored) {
            zoomHeld = false;
            freelookHeld = false;
        }
    }

    /** Adds one mouse-move delta to the freelook offsets (clamped pitch). */
    public static void freelookDelta(double dx, double dy) {
        yawOffset = (float) ((yawOffset + dx * 0.15D) % 360.0D);
        pitchOffset = Math.max(-90.0F, Math.min(90.0F, pitchOffset + (float) (dy * 0.15D)));
    }

    /**
     * Feeds one sample of the sneak key's pressed state (polled with the
     * vanilla {@code sneakKey} binding, so custom rebinds are honoured).
     * A fresh press flips the toggle-sneak latch; releasing does nothing.
     */
    public static void resetSneak() {
        sneakLatched = false;
        sneakWasPressed = false;
    }

    public static void sneakKeyEdge(boolean pressed) {
        if (pressed && !sneakWasPressed) {
            sneakLatched = !sneakLatched;
        }
        sneakWasPressed = pressed;
    }

    /** @return true while toggle-sneak is latched ON. */
    public static boolean isSneakLatched() {
        return sneakLatched;
    }

    public static boolean isZoomHeld() {
        return zoomHeld;
    }

    public static boolean isFreelookHeld() {
        return freelookHeld;
    }
}
