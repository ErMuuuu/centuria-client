package dev.freebuff.core.hud.impl;

import dev.freebuff.core.event.EventRender2D;
import dev.freebuff.core.hud.HudModule;
import dev.freebuff.core.module.Module;
import dev.freebuff.core.module.ModuleManager;
import dev.freebuff.core.render.FontEngine;
import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

import java.util.List;

/**
 * HUD array list — enabled modules sorted by rendered width (longest at the
 * top). Anchored to the right screen edge by default; text right-aligns when
 * the element sits on the right side.
 */
public final class ArrayListHud extends HudModule {

    private static final float PAD = 3.0f;
    private static final float LINE = 11.0f;

    public ArrayListHud() {
        super("ArrayList", "Enabled modules list");
        this.setAnchor(Anchor.TOP_RIGHT);
        this.setOffsetY(2.0f);
    }

    @Override
    protected void draw(EventRender2D event, float x, float y) {
        MinecraftAdapter mc = VersionProvider.get();
        RootCanvas canvas = mc.canvas();
        FontEngine font = canvas.fonts();
        boolean rightSide = this.getAnchor() == Anchor.TOP_RIGHT
                || this.getAnchor() == Anchor.BOTTOM_RIGHT;

        List<Module> modules = ModuleManager.get().enabledModulesForArrayList();
        if (modules.isEmpty()) {
            this.width = 1.0f; // keep hit-test alive for dragging
            this.height = 1.0f;
            return;
        }

        float maxW = 0;
        for (Module m : modules) {
            maxW = Math.max(maxW, font.width(m.getName(), Theme.FONT_SIZE));
        }
        this.width = maxW + PAD * 2 + 2;
        this.height = modules.size() * LINE;

        for (int i = 0; i < modules.size(); i++) {
            Module m = modules.get(i);
            float lineY = y + i * LINE;
            canvas.rect(x, lineY, this.width, LINE, Theme.HUD_BG);
            canvas.rect(x, lineY, 2, LINE, 0xFF000000 | m.getCategory().accentArgb);

            String name = m.getName();
            float textY = lineY + (LINE - Theme.FONT_SIZE) / 2f;
            if (rightSide) {
                float tx = x + this.width - PAD - font.width(name, Theme.FONT_SIZE);
                font.drawShadow(name, tx, textY, Theme.FONT_SIZE, Theme.TEXT);
            } else {
                font.drawShadow(name, x + PAD + 2, textY, Theme.FONT_SIZE, Theme.TEXT);
            }
        }
    }
}
