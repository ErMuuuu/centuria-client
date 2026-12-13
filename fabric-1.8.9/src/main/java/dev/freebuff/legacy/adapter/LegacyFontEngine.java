package dev.freebuff.legacy.adapter;

import dev.freebuff.core.render.FontEngine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import org.lwjgl.opengl.GL11;

/**
 * {@link FontEngine} backed by the vanilla 1.8.9 {@link TextRenderer}
 * (legacy-yarn name for the 1.8.9 font renderer).
 *
 * <p>Sizes other than 9 are handled by scaling the GL matrix around the draw
 * origin — the bitmap atlas stays crisp for integer scales and acceptable for
 * fractional ones.</p>
 */
public final class LegacyFontEngine implements FontEngine {

    /** Scale normalization: the vanilla renderer draws at 9px design size. */
    static final float BASE = 9.0f;

    @Override
    public float draw(String text, float x, float y, float size, int argb) {
        TextRenderer fr = textRenderer();
        if (fr == null) {
            return 0;
        }
        if (Math.abs(size - BASE) < 0.01f) {
            fr.draw(text, x, y, argb, false);
            return this.width(text, size);
        }
        float scale = size / BASE;
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
        GL11.glScalef(scale, scale, 1);
        fr.draw(text, 0, 0, argb, false);
        GL11.glPopMatrix();
        return this.width(text, size);
    }

    @Override
    public float drawShadow(String text, float x, float y, float size, int argb) {
        TextRenderer fr = textRenderer();
        if (fr == null) {
            return 0;
        }
        if (Math.abs(size - BASE) > 0.01f) {
            float scale = size / BASE;
            GL11.glPushMatrix();
            GL11.glTranslatef(x, y, 0);
            GL11.glScalef(scale, scale, 1);
            fr.drawWithShadow(text, 0, 0, argb);
            GL11.glPopMatrix();
        } else {
            fr.drawWithShadow(text, x, y, argb);
        }
        return this.width(text, size);
    }

    @Override
    public float width(String text, float size) {
        TextRenderer fr = textRenderer();
        if (fr == null) {
            return text.length() * 5f;
        }
        return fr.getStringWidth(text) * (size / BASE);
    }

    @Override
    public float drawCentered(String text, float cx, float y, float size, int argb) {
        float w = this.width(text, size);
        return this.drawShadow(text, cx - w / 2f, y, size, argb);
    }

    private static TextRenderer textRenderer() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client == null ? null : client.textRenderer;
    }
}
