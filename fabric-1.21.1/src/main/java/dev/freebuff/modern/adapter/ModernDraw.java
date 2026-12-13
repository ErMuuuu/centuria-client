package dev.freebuff.modern.adapter;

import net.minecraft.client.gui.DrawContext;

/**
 * Frame-scoped publication of the active {@link DrawContext} so the canvas
 * and font engine can draw during HUD/screen phases without threading the
 * context through every core call.
 */
public final class ModernDraw {

    private ModernDraw() {
    }

    /** Holder class referenced by both the canvas and the mixins. */
    public static final class Holder {
        /** Current frame's DrawContext (set/cleared by the HUD mixin). */
        public static volatile DrawContext context;
    }

    /** Sets the context at frame start (called from mixins). */
    public static void begin(DrawContext context) {
        Holder.context = context;
    }

    /** Clears the context at frame end (called from mixins). */
    public static void end() {
        Holder.context = null;
    }
}
