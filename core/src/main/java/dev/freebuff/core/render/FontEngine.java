package dev.freebuff.core.render;

/**
 * Version-agnostic text rendering. Adapters bind this to their best
 * renderer: the vanilla FontRenderer bitmap atlas (1.8.9) or TrueType via
 * the modern stack, depending on what the target offers.
 */
public interface FontEngine {

    /**
     * Draws a string at design-pixel {@code (x, y)} (top-left of the glyph
     * box) and returns the advance width actually used.
     */
    float draw(String text, float x, float y, float size, int argb);

    /** Draws with a dark drop shadow; returns advance width. */
    float drawShadow(String text, float x, float y, float size, int argb);

    /** @return rendered width of {@code text} at the given size. */
    float width(String text, float size);

    /** Draws horizontally centered on {@code cx}; returns advance width. */
    float drawCentered(String text, float cx, float y, float size, int argb);
}
