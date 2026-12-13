package dev.freebuff.modern.adapter;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.freebuff.core.render.FontEngine;
import dev.freebuff.core.render.RootCanvas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * {@link RootCanvas} for the modern (1.21.1) pipeline.
 *
 * <p>Draws colored primitives with a batching Tessellator using
 * {@link VertexFormats#POSITION_COLOR}, and text through the vanilla
 * {@link TextRenderer} accessed via a {@link DrawContext} captured by the
 * HUD mixin. Scissoring maps to {@code GL11.glScissor} in physical pixels
 * (accounting for the framebuffer scale).</p>
 *
 * <p>Matrix emulation: the design space here is "GUI pixels with origin at
 * the top-left of the screen". 1.21.x draws GUIs through a scaled+
 * translated {@link MatrixStack} owned by DrawContext; since Centuria's
 * canvas writes raw vertex coordinates, we reproduce that transform on the
 * shared stack. When you wire this to the live DrawContext, prefer pushing
 * the context's own top matrix instead (one-line change in
 * {@link #currentMatrix()}).</p>
 */
public final class ModernCanvas implements RootCanvas {

    private static final int CIRCLE_SEGMENTS = 24;

    private final FontEngine fonts = new ModernFontEngine();
    private final Deque<int[]> clipStack = new ArrayDeque<>(8);
    private float frameDelta = 0.016f;

    /** Called by the HUD mixin once per frame before core rendering. */
    public void beginFrame(float frameDelta) {
        this.frameDelta = frameDelta;
        this.clipStack.clear();
    }

    @Override
    public FontEngine fonts() {
        return this.fonts;
    }

    @Override
    public void rect(float x, float y, float w, float h, int argb) {
        Matrix4f m = currentMatrix();
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;

        Tessellator tess = Tessellator.getInstance();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        BufferBuilder buf = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        buf.vertex(m, x, y, 0).color(r, g, b, a);
        buf.vertex(m, x, y + h, 0).color(r, g, b, a);
        buf.vertex(m, x + w, y + h, 0).color(r, g, b, a);
        buf.vertex(m, x + w, y, 0).color(r, g, b, a);
        RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();
    }

    @Override
    public void rectGradientV(float x, float y, float w, float h, int argbTop, int argbBottom) {
        Matrix4f m = currentMatrix();
        Tessellator tess = Tessellator.getInstance();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder buf = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        vertex(buf, m, x, y, argbTop);
        vertex(buf, m, x, y + h, argbBottom);
        vertex(buf, m, x + w, y + h, argbBottom);
        vertex(buf, m, x + w, y, argbTop);
        RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(buf.end());
    }

    @Override
    public void rectGradientH(float x, float y, float w, float h, int argbLeft, int argbRight) {
        Matrix4f m = currentMatrix();
        Tessellator tess = Tessellator.getInstance();
        RenderSystem.enableBlend();
        BufferBuilder buf = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        vertex(buf, m, x, y, argbLeft);
        vertex(buf, m, x, y + h, argbLeft);
        vertex(buf, m, x + w, y + h, argbRight);
        vertex(buf, m, x + w, y, argbRight);
        RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(buf.end());
    }

    @Override
    public void rectOutline(float x, float y, float w, float h, int argb) {
        this.rect(x, y, w, 1, argb);
        this.rect(x, y + h - 1, w, 1, argb);
        this.rect(x, y + 1, 1, h - 2, argb);
        this.rect(x + w - 1, y + 1, 1, h - 2, argb);
    }

    @Override
    public void rectRounded(float x, float y, float w, float h, float radius, int argb) {
        if (radius <= 0.5f) {
            this.rect(x, y, w, h, argb);
            return;
        }
        float r = Math.min(radius, Math.min(w, h) / 2f);
        // Center cross.
        this.rect(x + r, y, w - 2 * r, h, argb);
        this.rect(x, y + r, r, h - 2 * r, argb);
        this.rect(x + w - r, y + r, r, h - 2 * r, argb);
        // Four corner fans.
        this.cornerFan(x + r, y + r, r, 180, 270, argb);
        this.cornerFan(x + w - r, y + r, r, 270, 360, argb);
        this.cornerFan(x + w - r, y + h - r, r, 0, 90, argb);
        this.cornerFan(x + r, y + h - r, r, 90, 180, argb);
    }

    @Override
    public void rectRoundedOutline(float x, float y, float w, float h, float radius, int argb) {
        float r = Math.min(Math.max(0.5f, radius), Math.min(w, h) / 2f);
        this.rectRounded(x, y, w, 1, r > 1 ? r : 0, argb);
        this.rectRounded(x, y + h - 1, w, 1, r > 1 ? r : 0, argb);
        this.rectRounded(x, y + 1, 1, h - 2, 0, argb);
        this.rectRounded(x + w - 1, y + 1, 1, h - 2, 0, argb);
    }

    private void cornerFan(float cx, float cy, float r, int fromDeg, int toDeg, int argb) {
        Matrix4f m = currentMatrix();
        Tessellator tess = Tessellator.getInstance();
        RenderSystem.enableBlend();
        BufferBuilder buf = tess.begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        buf.vertex(m, cx, cy, 0).color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF);
        int steps = 6;
        for (int i = 0; i <= steps; i++) {
            double ang = Math.toRadians(fromDeg + (toDeg - fromDeg) * i / (double) steps);
            buf.vertex(m, (float) (cx + r * Math.cos(ang)), (float) (cy + r * Math.sin(ang)), 0)
                    .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF);
        }
        RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(buf.end());
    }

    private static void vertex(BufferBuilder buf, Matrix4f m, float x, float y, int argb) {
        buf.vertex(m, x, y, 0)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF);
    }

    @Override
    public void pushClip(float x, float y, float w, float h) {
        MinecraftClient client = MinecraftClient.getInstance();
        double scale = client.getWindow().getScaleFactor();
        int physYFlip = (int) (client.getWindow().getFramebufferHeight() - (y + h) * scale);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor((int) (x * scale), physYFlip, (int) (w * scale), (int) (h * scale));
        this.clipStack.push(new int[]{(int) x, (int) y, (int) w, (int) h});
    }

    @Override
    public void popClip() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        if (!this.clipStack.isEmpty()) {
            this.clipStack.pop();
        }
    }

    @Override
    public boolean intersectsClip(float x, float y, float w, float h) {
        if (this.clipStack.isEmpty()) {
            return true;
        }
        int[] c = this.clipStack.peek();
        return x + w > c[0] && x < c[0] + c[2] && y + h > c[1] && y < c[1] + c[3];
    }

    @Override
    public float frameDelta() {
        return this.frameDelta;
    }

    @Override
    public void pushTranslate(float x, float y) {
        matrixStack().push();
        matrixStack().translate(x, y, 0);
    }

    @Override
    public void popTransform() {
        matrixStack().pop();
    }

    private static Matrix4f currentMatrix() {
        return new Matrix4f(matrixStack().peek().getPositionMatrix());
    }

    private static MatrixStack matrixStack() {
        DrawContext context = ModernDraw.Holder.context;
        return context != null ? context.getMatrices() : ModernFontEngine.SHARED_STACK;
    }
}