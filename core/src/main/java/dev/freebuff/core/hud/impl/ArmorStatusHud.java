package dev.freebuff.core.hud.impl;

import dev.freebuff.core.event.EventRender2D;
import dev.freebuff.core.hud.HudModule;
import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

/**
 * Armor status HUD element — the four equipped pieces with durability bars,
 * ordered helmet → boots left-to-right.
 */
public final class ArmorStatusHud extends HudModule {

    private static final float SLOT = 20.0f;
    private static final float PAD = 2.0f;
    private static final float BAR_H = 2.0f;

    public ArmorStatusHud() {
        super("ArmorStatus", "Worn armor and durability");
    }

    @Override
    protected boolean hasContent() {
        // Hide entirely when nothing is equipped.
        MinecraftAdapter mc = VersionProvider.isReady() ? VersionProvider.get() : null;
        if (mc == null) {
            return false;
        }
        for (int slot = 0; slot < 4; slot++) {
            if (mc.items().hasArmorSlot(slot)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void draw(EventRender2D event, float x, float y) {
        MinecraftAdapter mc = VersionProvider.get();
        RootCanvas canvas = mc.canvas();

        int count = 0;
        for (int slot = 0; slot < 4; slot++) {
            if (mc.items().hasArmorSlot(slot)) {
                count++;
            }
        }
        if (count == 0) {
            return;
        }

        float cell = SLOT + BAR_H + PAD;
        this.width = cell * count + PAD;
        this.height = SLOT + BAR_H + PAD * 2;

        canvas.rect(x, y, this.width, this.height, Theme.HUD_BG);

        float cx = x + PAD;
        for (int slot = 0; slot < 4; slot++) {
            if (!mc.items().hasArmorSlot(slot)) {
                continue;
            }
            mc.items().drawArmorSlot(slot, cx, y + PAD, SLOT, true);
            float durability = mc.items().armorSlotDurability(slot);
            if (durability >= 0.0f) {
                float barY = y + PAD + SLOT + 1;
                canvas.rect(cx, barY, SLOT, BAR_H, 0x66000000);
                int color = durability > 0.5f ? 0xFF3FD46A
                        : (durability > 0.2f ? 0xFFE0B04B : 0xFFE0554B);
                canvas.rect(cx, barY, SLOT * durability, BAR_H, color);
            }
            cx += cell;
        }
    }
}
