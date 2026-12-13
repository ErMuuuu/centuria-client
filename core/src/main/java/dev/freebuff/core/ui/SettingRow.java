package dev.freebuff.core.ui;

import dev.freebuff.core.render.Animation;
import dev.freebuff.core.render.FontEngine;
import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.setting.BooleanSetting;
import dev.freebuff.core.setting.ColorSetting;
import dev.freebuff.core.setting.ModeSetting;
import dev.freebuff.core.setting.NumberSetting;
import dev.freebuff.core.setting.Setting;

/**
 * Interactive rows for {@link Setting}s inside the ClickGUI.
 *
 * <p>Each row owns its interaction state (dragging, dropdown-open) and draws
 * itself through {@link RootCanvas}. Instantiate via {@link #of(Setting)}.</p>
 */
public abstract class SettingRow {

    /** @return the intrinsic row height for this setting type. */
    public abstract float height();

    /** Draws the row at (x,y) with the given width. */
    public abstract void render(RootCanvas canvas, Setting<?> setting,
                                float x, float y, float w,
                                float mouseX, float mouseY);

    /**
     * Handles a click. Return true to consume.
     */
    public abstract boolean mouseClicked(Setting<?> setting, float x, float y, float w,
                                         float mouseX, float mouseY, int button);

    /** Called on global mouse release (ends slider drags). */
    public void mouseReleased() {
    }

    /** Creates the right row widget for the setting's runtime type. */
    public static SettingRow of(Setting<?> setting) {
        if (setting instanceof BooleanSetting) {
            return new Toggle();
        }
        if (setting instanceof NumberSetting) {
            return new Slider();
        }
        if (setting instanceof ModeSetting) {
            return new Dropdown();
        }
        if (setting instanceof ColorSetting) {
            return new Color();
        }
        return new Label();
    }

    // ------------------------------------------------------------------
    // Shared drawing helpers
    // ------------------------------------------------------------------

    private static FontEngine fonts(RootCanvas canvas) {
        return canvas.fonts();
    }

    /** Plain read-only label (fallback for unknown setting types). */
    public static final class Label extends SettingRow {

        @Override
        public float height() {
            return Theme.ROW;
        }

        @Override
        public void render(RootCanvas canvas, Setting<?> setting,
                           float x, float y, float w, float mouseX, float mouseY) {
            fonts(canvas).drawShadow(setting.getName(), x + 4, y + 3, Theme.FONT_SMALL, Theme.TEXT_DIM);
        }

        @Override
        public boolean mouseClicked(Setting<?> setting, float x, float y, float w,
                                    float mouseX, float mouseY, int button) {
            return false;
        }
    }

    /** Boolean toggle with an animated switch. */
    public static final class Toggle extends SettingRow {

        private float anim;

        @Override
        public float height() {
            return Theme.ROW;
        }

        @Override
        public void render(RootCanvas canvas, Setting<?> setting,
                           float x, float y, float w, float mouseX, float mouseY) {
            BooleanSetting bool = (BooleanSetting) setting;
            FontEngine font = fonts(canvas);
            font.drawShadow(setting.getName(), x + 4, y + 3, Theme.FONT_SMALL,
                    bool.isEnabled() ? Theme.TEXT : Theme.TEXT_DIM);

            this.anim = Animation.approach(this.anim, bool.isEnabled() ? 1f : 0f, 18f, canvas.frameDelta());

            float switchW = 14f, switchH = 8f;
            float sx = x + w - switchW - 5f;
            float sy = y + (Theme.ROW - switchH) / 2f;
            canvas.rectRounded(sx, sy, switchW, switchH, switchH / 2f,
                    bool.isEnabled() ? Theme.SWITCH_ON : Theme.SWITCH_OFF);
            float knobX = sx + 2f + (switchW - switchH) * this.anim;
            canvas.rectRounded(knobX, sy + 1f, switchH - 2f, switchH - 2f, (switchH - 2f) / 2f,
                    Theme.SLIDER_THUMB);
        }

        @Override
        public boolean mouseClicked(Setting<?> setting, float x, float y, float w,
                                    float mouseX, float mouseY, int button) {
            ((BooleanSetting) setting).toggle();
            return true;
        }
    }

    /** Number slider with fill bar and step snapping. */
    public static final class Slider extends SettingRow {

        private boolean dragging;

        @Override
        public float height() {
            return Theme.ROW + 8f;
        }

        @Override
        public void render(RootCanvas canvas, Setting<?> setting,
                           float x, float y, float w, float mouseX, float mouseY) {
            NumberSetting num = (NumberSetting) setting;
            FontEngine font = fonts(canvas);
            font.drawShadow(setting.getName() + ": " + num.displayString(),
                    x + 4, y + 3, Theme.FONT_SMALL, Theme.TEXT);

            float trackY = y + Theme.ROW;
            float trackH = 3f;
            float trackW = w - 8f;
            canvas.rect(x + 4, trackY, trackW, trackH, Theme.SLIDER_TRACK);
            float frac = num.toSliderFraction();
            canvas.rect(x + 4, trackY, trackW * frac, trackH, Theme.SLIDER_FILL);
            canvas.rect(x + 4 + trackW * frac - 1f, trackY - 1f, 2f, trackH + 2f, Theme.SLIDER_THUMB);

            if (this.dragging) {
                num.fromSliderFraction((mouseX - x - 4f) / trackW);
            }
        }

        @Override
        public boolean mouseClicked(Setting<?> setting, float x, float y, float w,
                                    float mouseX, float mouseY, int button) {
            this.dragging = true;
            ((NumberSetting) setting).fromSliderFraction((mouseX - x - 4f) / (w - 8f));
            return true;
        }

        @Override
        public void mouseReleased() {
            this.dragging = false;
        }
    }

    /** String-mode dropdown with an expanding option list. */
    public static final class Dropdown extends SettingRow {

        private boolean open;

        @Override
        public float height() {
            return Theme.ROW;
        }

        /** Total height including the expanded list. */
        public float totalHeight(ModeSetting mode) {
            return this.open ? Theme.ROW + mode.getModes().size() * Theme.ROW : Theme.ROW;
        }

        @Override
        public void render(RootCanvas canvas, Setting<?> setting,
                           float x, float y, float w, float mouseX, float mouseY) {
            ModeSetting mode = (ModeSetting) setting;
            FontEngine font = fonts(canvas);
            font.drawShadow(setting.getName() + ": " + mode.get(),
                    x + 4, y + 3, Theme.FONT_SMALL, Theme.TEXT);

            // Arrow indicator
            String arrow = this.open ? "-" : "+";
            font.draw(arrow, x + w - 9, y + 3, Theme.FONT_SMALL, Theme.TEXT_DIM);

            if (this.open) {
                float ly = y + Theme.ROW;
                canvas.rect(x + 2, ly, w - 4, mode.getModes().size() * Theme.ROW, 0xE0101014);
                for (String option : mode.getModes()) {
                    boolean active = mode.is(option);
                    int color = active ? Theme.SLIDER_FILL : Theme.TEXT_DIM;
                    font.draw(option, x + 8, ly + 3, Theme.FONT_SMALL, color);
                    ly += Theme.ROW;
                }
            }
        }

        @Override
        public boolean mouseClicked(Setting<?> setting, float x, float y, float w,
                                    float mouseX, float mouseY, int button) {
            ModeSetting mode = (ModeSetting) setting;
            if (!this.open) {
                this.open = true;
                return true;
            }
            float ly = y + Theme.ROW;
            for (String option : mode.getModes()) {
                if (mouseY >= ly && mouseY < ly + Theme.ROW) {
                    mode.set(option);
                    this.open = false;
                    return true;
                }
                ly += Theme.ROW;
            }
            this.open = false;
            return false;
        }

        /** @return true while the dropdown list is expanded. */
        public boolean isOpen() {
            return this.open;
        }
    }

    /** Color setting: swatch showing the live (rainbow-aware) color. */
    public static final class Color extends SettingRow {

        @Override
        public float height() {
            return Theme.ROW;
        }

        @Override
        public void render(RootCanvas canvas, Setting<?> setting,
                           float x, float y, float w, float mouseX, float mouseY) {
            ColorSetting color = (ColorSetting) setting;
            FontEngine font = fonts(canvas);
            font.drawShadow(setting.getName(), x + 4, y + 3, Theme.FONT_SMALL, Theme.TEXT);
            float swatch = 10f;
            canvas.rectRounded(x + w - swatch - 5f, y + (Theme.ROW - swatch) / 2f,
                    swatch, swatch, 2f, color.argbValue());
        }

        @Override
        public boolean mouseClicked(Setting<?> setting, float x, float y, float w,
                                    float mouseX, float mouseY, int button) {
            // Full color-picker UI is a roadmap item; cycle rainbow for now.
            ColorSetting color = (ColorSetting) setting;
            color.rainbow = !color.rainbow;
            return true;
        }
    }
}
