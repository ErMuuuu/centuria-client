package dev.freebuff.core.ui;

import dev.freebuff.core.render.RootCanvas;

/**
 * Version-agnostic screen behavior: mouse/keyboard routing and lifecycle.
 * Adapters wrap this with their native Screen subclass (GuiScreen on 1.8.9,
 * Screen on 1.21.x) and translate input callbacks into it.
 */
public abstract class AbstractScreen {

    protected float mouseX;
    protected float mouseY;

    /** Called once when the screen opens. */
    public void init() {
    }

    /** Called every frame while open. */
    public void render(RootCanvas canvas, float frameDelta) {
    }

    /** Called when the screen closes. */
    public void removed() {
    }

    // -- mouse -----------------------------------------------------------

    /** @return true to consume the click. */
    public boolean mouseClicked(float x, float y, int button) {
        return false;
    }

    /** @return true to consume the release. */
    public boolean mouseReleased(float x, float y, int button) {
        return false;
    }

    /** @return true to consume the scroll. */
    public boolean mouseScrolled(double deltaY) {
        return false;
    }

    /** @return true to consume the key. */
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return false;
    }

    /** @return true to consume the char. */
    public boolean charTyped(char chr, int modifiers) {
        return false;
    }

    /** Closes the screen (adapter hook). */
    protected abstract void close();

    /** Mouse position in design pixels, updated by the adapter wrapper each frame. */
    public final void updateMouse(float x, float y) {
        this.mouseX = x;
        this.mouseY = y;
    }

    /** @return true if the point is inside the rect. */
    protected static boolean inRect(float px, float py, float x, float y, float w, float h) {
        return px >= x && px <= x + w && py >= y && py <= y + h;
    }
}
