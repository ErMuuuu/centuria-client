package dev.freebuff.core.hud;

import dev.freebuff.core.event.EventRender2D;
import dev.freebuff.core.event.Subscribe;
import dev.freebuff.core.module.Category;
import dev.freebuff.core.module.Module;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

/**
 * A draggable, HUD-rendered module (FPS counter, CPS, keystrokes...).
 *
 * <p>Positioning model: each element stores its anchor corner plus offset in
 * design pixels from that corner, so layouts survive resolution and GUI scale
 * changes.</p>
 */
public abstract class HudModule extends Module {

    /** Reference corner the element is pinned to. */
    public enum Anchor {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
    }

    private Anchor anchor = Anchor.TOP_LEFT;
    private float offsetX = 4.0f;
    private float offsetY = 4.0f;

    /** Cached element bounds for hit-testing and alignment; update in draw(). */
    protected float width = 40.0f;
    protected float height = 12.0f;

    private static java.lang.reflect.Method runtimeOwner;
    private static boolean runtimeChecked;
    private boolean runtimeOwnsThisHud() {
        if(!runtimeChecked){runtimeChecked=true;try{runtimeOwner=Class.forName("dev.freebuff.runtime.RuntimeHud").getMethod("ownsLegacyHud",String.class);}catch(ReflectiveOperationException absent){/* The standalone adapters retain their own HUD. */}}
        if(runtimeOwner!=null)try{return Boolean.TRUE.equals(runtimeOwner.invoke(null,getName()));}catch(ReflectiveOperationException unavailable){return false;}
        return false;
    }
    private boolean dragging;
    private float dragOffsetX;
    private float dragOffsetY;

    protected HudModule(String name, String description) {
        super(name, description, Category.HUD);
        this.setAutoSubscribe(true);
    }

    // ------------------------------------------------------------------
    // Subclass contract
    // ------------------------------------------------------------------

    /** Draws the element at its resolved position. Called every HUD frame. */
    protected abstract void draw(EventRender2D event, float x, float y);

    /** @return current element width in design pixels (update in {@link #draw}). */
    public float getWidth() {
        return this.width;
    }

    /** @return current element height in design pixels. */
    public float getHeight() {
        return this.height;
    }

    /** @return true if the element has anything to show right now. */
    protected boolean hasContent() {
        return true;
    }

    // ------------------------------------------------------------------
    // Positioning
    // ------------------------------------------------------------------

    /** Resolves the top-left x for the current window size. */
    public final float x(MinecraftAdapter mc) {
        float w = mc.windowWidth();
        switch (this.anchor) {
            case TOP_RIGHT:
            case BOTTOM_RIGHT:
                return w - this.offsetX - this.width;
            default:
                return this.offsetX;
        }
    }

    /** Resolves the top-left y for the current window size. */
    public final float y(MinecraftAdapter mc) {
        float h = mc.windowHeight();
        switch (this.anchor) {
            case BOTTOM_LEFT:
            case BOTTOM_RIGHT:
                return h - this.offsetY - this.height;
            default:
                return this.offsetY;
        }
    }

    public final Anchor getAnchor() {
        return this.anchor;
    }

    public final void setAnchor(Anchor anchor) {
        this.anchor = anchor;
    }

    public final float getOffsetX() {
        return this.offsetX;
    }

    public final void setOffsetX(float offsetX) {
        this.offsetX = offsetX;
    }

    public final float getOffsetY() {
        return this.offsetY;
    }

    public final void setOffsetY(float offsetY) {
        this.offsetY = offsetY;
    }

    // ------------------------------------------------------------------
    // HUD editor (dragging)
    // ------------------------------------------------------------------

    /** Begins a drag at the given mouse position. */
    public final void startDrag(float mouseX, float mouseY, MinecraftAdapter mc) {
        this.dragging = true;
        this.dragOffsetX = mouseX - this.x(mc);
        this.dragOffsetY = mouseY - this.y(mc);
    }

    /** Ends the active drag. */
    public final void stopDrag() {
        this.dragging = false;
    }

    /** @return true while the element is being dragged. */
    public final boolean isDragging() {
        return this.dragging;
    }

    /** Repositions the element under the cursor, re-anchoring by quadrant. */
    public final void updateDrag(float mouseX, float mouseY, MinecraftAdapter mc) {
        if (!this.dragging) {
            return;
        }
        float nx = mouseX - this.dragOffsetX;
        float ny = mouseY - this.dragOffsetY;
        float w = mc.windowWidth();
        float h = mc.windowHeight();
        boolean right = nx + this.width / 2.0f > w / 2.0f;
        boolean bottom = ny + this.height / 2.0f > h / 2.0f;
        this.anchor = right
                ? (bottom ? Anchor.BOTTOM_RIGHT : Anchor.TOP_RIGHT)
                : (bottom ? Anchor.BOTTOM_LEFT : Anchor.TOP_LEFT);
        this.offsetX = right ? (w - nx - this.width) : nx;
        this.offsetY = bottom ? (h - ny - this.height) : ny;
    }

    /** @return true if the point is inside the element bounds. */
    public final boolean hitTest(float px, float py, MinecraftAdapter mc) {
        float x = this.x(mc);
        float y = this.y(mc);
        return px >= x && px <= x + this.width && py >= y && py <= y + this.height;
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Subscribe
    public void onRender2D(EventRender2D event) {
        if (!this.isEnabled() || !this.hasContent() || runtimeOwnsThisHud()) {
            return;
        }
        MinecraftAdapter mc = VersionProvider.isReady() ? VersionProvider.get() : null;
        if (mc == null) {
            return;
        }
        float x = this.x(mc);
        float y = this.y(mc);
        if (!mc.canvas().intersectsClip(x, y, this.width, this.height)) {
            return;
        }
        this.draw(event, x, y);
        if (this.dragging) {
            mc.canvas().rectOutline(x - 2, y - 2, this.width + 4, this.height + 4,
                    Theme.HUD_ACCENT);
        }
    }
}
