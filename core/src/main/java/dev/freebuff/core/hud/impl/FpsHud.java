package dev.freebuff.core.hud.impl;

import dev.freebuff.core.event.EventRender2D;
import dev.freebuff.core.hud.HudModule;
import dev.freebuff.core.render.FontEngine;
import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

/**
 * FPS counter HUD element — background slab, accent bar, live value.
 */
public final class FpsHud extends HudModule {

    private static final float PAD = 3.0f;

    public FpsHud() {
        super("FPS", "Frames per second");
    }

    @Override
    protected void draw(EventRender2D event, float x, float y) {
        MinecraftAdapter mc = VersionProvider.get();
        RootCanvas canvas = mc.canvas();
        FontEngine font = canvas.fonts();

        String text = mc.fps() + " FPS";
        this.width = font.width(text, Theme.FONT_SIZE) + PAD * 2 + 3;
        this.height = Theme.FONT_SIZE + PAD * 2;

        canvas.rect(x, y, this.width, this.height, Theme.HUD_BG);
        canvas.rect(x, y, 2, this.height, Theme.HUD_ACCENT);
        font.drawShadow(text, x + PAD + 3, y + PAD, Theme.FONT_SIZE, Theme.TEXT);
    }
}
