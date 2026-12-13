package dev.freebuff.modern.adapter;

import dev.freebuff.core.render.FontEngine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;

/**
 * {@link FontEngine} backed by the vanilla {@link TextRenderer}.
 *
 * <p>Sizes below 9px are approximated by scaling the matrix before drawing;
 * the bitmap atlas is 8px tall so sizes map 1:1 at 9 and 10.</p>
 */
public final class ModernFontEngine implements FontEngine {

    /** Shared matrix stack that canvas + fonts draw through. */
    public static final MatrixStack SHARED_STACK = new MatrixStack();

    @Override
    public float draw(String text, float x, float y, float size, int argb) {
        TextRenderer tr = textRenderer();
        DrawContext context = ModernDraw.Holder.context;
        if (context == null) {
            return 0;
        }
        MatrixStack matrices = context.getMatrices();
        matrices.push();
        if (Math.abs(size - 9.0f) > 0.01f) {
            float scale = size / 9.0f;
            matrices.translate(x, y, 0);
            matrices.scale(scale, scale, 1);
            context.drawText(tr, text, 0, 0, argb, false);
        } else {
            context.drawText(tr, text, (int) x, (int) y, argb, false);
        }
        matrices.pop();
        return this.width(text, size);
    }

    @Override
    public float drawShadow(String text, float x, float y, float size, int argb) {
        TextRenderer tr = textRenderer();
        DrawContext context = ModernDraw.Holder.context;
        if (context == null) {
            return 0;
        }
        MatrixStack matrices = context.getMatrices();
        matrices.push();
        if (Math.abs(size - 9.0f) > 0.01f) {
            float scale = size / 9.0f;
            matrices.translate(x, y, 0);
            matrices.scale(scale, scale, 1);
            context.drawTextWithShadow(tr, text, 0, 0, argb);
        } else {
            context.drawTextWithShadow(tr, text, (int) x, (int) y, argb);
        }
        matrices.pop();
        return this.width(text, size);
    }

    @Override
    public float width(String text, float size) {
        TextRenderer tr = textRenderer();
        return tr.getWidth(text) * (size / 9.0f);
    }

    @Override
    public float drawCentered(String text, float cx, float y, float size, int argb) {
        float w = this.width(text, size);
        return this.drawShadow(text, cx - w / 2f, y, size, argb);
    }

    private static TextRenderer textRenderer() {
        return MinecraftClient.getInstance().textRenderer;
    }

    /** Static holder the HUD/Screen mixins set at frame start. */
    public static final class Holder {
        /** Current frame's DrawContext. */
        public static volatile DrawContext context;
    }
}
