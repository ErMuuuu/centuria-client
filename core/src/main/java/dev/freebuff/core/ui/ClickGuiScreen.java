package dev.freebuff.core.ui;

import dev.freebuff.core.module.Category;
import dev.freebuff.core.module.ClickGuiModule;
import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.version.VersionProvider;

/**
 * Centuria ClickGUI — a category sidebar on the left, a grid of draggable
 * module panels, and interactive setting rows (toggle, slider, dropdown).
 *
 * <p>All rendering goes through {@link RootCanvas}; input arrives translated
 * by the adapter's native Screen wrapper in design pixels.</p>
 */
public final class ClickGuiScreen extends AbstractScreen {

    private static final float SIDEBAR_W = 90.0f;

    private final CategoryPanel[] panels;
    private final float scale;
    private final boolean blur;
    private final boolean pause;
    private final Runnable closeHook;

    private CategoryPanel draggingPanel;
    private float dragOffX;
    private float dragOffY;

    public ClickGuiScreen(ClickGuiModule settings, Runnable closeHook) {
        this.closeHook = closeHook;
        Category[] categories = Category.values();
        this.panels = new CategoryPanel[categories.length];
        for (int i = 0; i < categories.length; i++) {
            float col = i % 4;
            float row = i / 4;
            this.panels[i] = new CategoryPanel(categories[i],
                    SIDEBAR_W + 14 + col * (Theme.PANEL_W + Theme.PANEL_GAP),
                    16 + row * 40);
        }
        this.scale = settings == null ? 1.0f : settings.scale.floatValue();
        this.blur = settings == null || settings.blur.isEnabled();
        this.pause = settings != null && settings.pause.isEnabled();
    }

    /** @return requested GUI scale (adapter applies it to the native screen). */
    public float guiScale() {
        return this.scale;
    }

    /** @return true if the wrapper should blur the background. */
    public boolean wantsBlur() {
        return this.blur;
    }

    /** @return true if the wrapper should pause singleplayer. */
    public boolean wantsPause() {
        return this.pause;
    }

    @Override
    public void render(RootCanvas canvas, float frameDelta) {
        float screenH = VersionProvider.get().windowHeight();

        // -- sidebar -------------------------------------------------------
        canvas.rect(0, 0, SIDEBAR_W, screenH, 0xE60D0D11);
        canvas.rect(SIDEBAR_W, 0, 1, screenH, Theme.PANEL_OUTLINE);
        float y = 14;
        for (Category c : Category.values()) {
            boolean hover = this.mouseX < SIDEBAR_W
                    && this.mouseY >= y && this.mouseY < y + Theme.HEADER_H;
            if (hover) {
                canvas.rect(0, y, SIDEBAR_W, Theme.HEADER_H, Theme.ROW_HOVER);
            }
            canvas.rect(0, y, 3, Theme.HEADER_H, 0xFF000000 | c.accentArgb);
            canvas.fonts().drawShadow(c.displayName, 10,
                    y + (Theme.HEADER_H - Theme.FONT_SIZE) / 2f, Theme.FONT_SIZE, Theme.TEXT);
            y += Theme.HEADER_H;
        }
        canvas.fonts().drawShadow("centuria", 10, screenH - 16, Theme.FONT_SMALL, Theme.TEXT_DIM);

        // -- panels --------------------------------------------------------
        for (CategoryPanel panel : this.panels) {
            panel.render(canvas, this.mouseX, this.mouseY);
        }
    }

    @Override
    public boolean mouseClicked(float x, float y, int button) {
        // Panels first — topmost interaction wins.
        for (int i = this.panels.length - 1; i >= 0; i--) {
            CategoryPanel panel = this.panels[i];
            if (panel.mouseClicked(x, y, button)) {
                if (button == 0 && panel.inHeader(x, y)) {
                    this.draggingPanel = panel;
                    this.dragOffX = x - panel.getX();
                    this.dragOffY = y - panel.getY();
                }
                return true;
            }
        }
        // Sidebar click: bring that category's panel to the front.
        if (x < SIDEBAR_W) {
            int index = (int) ((y - 14) / Theme.HEADER_H);
            Category[] values = Category.values();
            if (index >= 0 && index < values.length) {
                this.bringToFront(values[index]);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(float x, float y, int button) {
        this.draggingPanel = null;
        for (CategoryPanel panel : this.panels) {
            panel.mouseReleased();
        }
        return false;
    }



    @Override
    public boolean mouseScrolled(double deltaY) {
        for (CategoryPanel panel : this.panels) {
            if (panel.isMouseOver(this.mouseX, this.mouseY)) {
                panel.scroll((float) (deltaY * 12.0));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) { // GLFW_KEY_ESCAPE
            this.close();
            return true;
        }
        return false;
    }

    @Override
    protected void close() {
        if (this.closeHook != null) {
            this.closeHook.run();
        }
    }

    /** Moves any active panel drag; the adapter wrapper calls this every frame. */
    public void tickDrag() {
        if (this.draggingPanel != null) {
            this.draggingPanel.setPosition(
                    this.mouseX - this.dragOffX, this.mouseY - this.dragOffY);
        }
    }

    private void bringToFront(Category category) {
        for (int i = 0; i < this.panels.length; i++) {
            if (this.panels[i].category() == category && i != 0) {
                CategoryPanel picked = this.panels[i];
                System.arraycopy(this.panels, 0, this.panels, 1, i);
                this.panels[0] = picked;
                return;
            }
        }
    }
}
