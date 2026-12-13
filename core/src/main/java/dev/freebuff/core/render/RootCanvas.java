package dev.freebuff.core.render;

/**
 * Version-agnostic 2D drawing surface for the HUD and GUI. One implementation
 * per Minecraft target; UI code only sees this interface.
 *
 * <p>Coordinates are in design pixels. The adapter normalizes scaling: on
 * 1.8.9 one unit equals one physical pixel at GUI scale; on 1.21.x the
 * adapter applies an inverse scale matrix so layout is identical across
 * targets.</p>
 *
 * <p>Stack discipline mirrors GL: clip/scissor and matrix operations must be
 * balanced within a frame.</p>
 */
public interface RootCanvas {

    /** @return font engine bound to this canvas. */
    FontEngine fonts();

    // -- rectangles -----------------------------------------------------

    /** Filled rectangle covering {@code (x,y,w,h)}. */
    void rect(float x, float y, float w, float h, int argb);

    /** Vertical gradient rectangle (argbTop -> argbBottom). */
    void rectGradientV(float x, float y, float w, float h, int argbTop, int argbBottom);

    /** Horizontal gradient rectangle (argbLeft -> argbRight). */
    void rectGradientH(float x, float y, float w, float h, int argbLeft, int argbRight);

    /** 1px outline of a rectangle. */
    void rectOutline(float x, float y, float w, float h, int argb);

    /**
     * Rounded rectangle filled with a vertical gradient.
     * Radius is in design pixels; adapters approximate with as many segments
     * as they can afford (modern) or pre-baked display lists (legacy).
     */
    void rectRounded(float x, float y, float w, float h, float radius, int argb);

    /** Rounded rectangle outline. */
    void rectRoundedOutline(float x, float y, float w, float h, float radius, int argb);

    // -- state ----------------------------------------------------------

    /** Restricts drawing to the given rectangle until {@link #popClip()}. */
    void pushClip(float x, float y, float w, float h);

    /** Restores the previous clip region. */
    void popClip();

    /** @return true if the rectangle is at least partially inside the current clip. */
    boolean intersectsClip(float x, float y, float w, float h);

    // -- misc -----------------------------------------------------------

    /** @return current frame delta in seconds (mirrors EventRender2D). */
    float frameDelta();

    /** Pushes a translation onto the matrix stack. */
    void pushTranslate(float x, float y);

    /** Pops the last translation. */
    void popTransform();
}
