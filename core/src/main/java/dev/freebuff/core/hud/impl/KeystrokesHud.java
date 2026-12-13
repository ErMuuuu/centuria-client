package dev.freebuff.core.hud.impl;

import dev.freebuff.core.event.EventRender2D;
import dev.freebuff.core.hud.HudModule;
import dev.freebuff.core.render.FontEngine;
import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

/**
 * Keystrokes HUD element — WASD, jump, and mouse buttons with pressed-state
 * highlighting, in the classic PvP layout.
 */
public final class KeystrokesHud extends HudModule {

    private static final float KEY = 18.0f;
    private static final float GAP = 2.0f;
    private static final float PAD = 2.0f;

    public KeystrokesHud() {
        super("Keystrokes", "Shows pressed keys");
    }

    @Override
    protected void draw(EventRender2D event, float x, float y) {
        MinecraftAdapter mc = VersionProvider.get();
        RootCanvas canvas = mc.canvas();
        FontEngine font = canvas.fonts();

        float size = 0.9f;
        float w = KEY * 3 + GAP * 2 + PAD * 2;
        float h = KEY * 4 + GAP * 3 + PAD * 2;
        this.width = w;
        this.height = h;

        // Row 1: W
        drawKey(canvas, font, x + PAD + KEY + GAP, y + PAD, KEY, KEY, "W",
                mc.inputForward() > 0.0f, size);
        // Row 2: A S D
        drawKey(canvas, font, x + PAD, y + PAD + KEY + GAP, KEY, KEY, "A",
                mc.inputStrafe() < 0.0f, size);
        drawKey(canvas, font, x + PAD + KEY + GAP, y + PAD + KEY + GAP, KEY, KEY, "S",
                mc.inputForward() < 0.0f, size);
        drawKey(canvas, font, x + PAD + (KEY + GAP) * 2, y + PAD + KEY + GAP, KEY, KEY, "D",
                mc.inputStrafe() > 0.0f, size);
        // Row 3: jump bar
        canvas.rect(x + PAD, y + PAD + (KEY + GAP) * 2, w - PAD * 2, KEY,
                mc.isJumping() ? Theme.ROW_HOVER : Theme.HUD_BG);
        canvas.rectOutline(x + PAD, y + PAD + (KEY + GAP) * 2, w - PAD * 2, KEY, Theme.PANEL_OUTLINE);
        // Row 4: LMB / RMB
        drawKey(canvas, font, x + PAD, y + PAD + (KEY + GAP) * 3, KEY, KEY, "LMB",
                mc.cpsLeft() > 0, size);
        drawKey(canvas, font, x + PAD + KEY + GAP, y + PAD + (KEY + GAP) * 3, KEY, KEY, "RMB",
                mc.cpsRight() > 0, size);
    }

    private static void drawKey(RootCanvas canvas, FontEngine font,
                                float x, float y, float w, float h, String label,
                                boolean pressed, float size) {
        canvas.rect(x, y, w, h, pressed ? Theme.ROW_HOVER : Theme.HUD_BG);
        canvas.rectOutline(x, y, w, h, Theme.PANEL_OUTLINE);
        font.drawCentered(label, x + w / 2, y + (h - size) / 2, Theme.FONT_SMALL, Theme.TEXT);
    }
}
