package dev.freebuff.legacy.adapter;

import dev.freebuff.core.render.FontEngine;
import dev.freebuff.core.render.RootCanvas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.Window;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * {@link RootCanvas} for the 1.8.9 fixed-function pipeline (legacy yarn).
 *
 * <p>Drawing uses the vanilla {@link Tessellator} with POSITION_COLOR quads
 * and raw GL11 state blocks. Rounded rects are composed from three quads plus
 * four triangle fans. Clipping uses the scissor box in physical pixels so
 * panels can scroll without stencil tricks.</p>
 */
public final class LegacyCanvas implements RootCanvas {

    private static final int GL_QUADS = 7;
    private static final int GL_TRIANGLES = 6;

    private final FontEngine fonts = new LegacyFontEngine();
    private final Deque<int[]> clipStack = new ArrayDeque<>(8);
    private float frameDelta = 0.05f;

    /** Called by the HUD mixin once per 2D frame. */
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
        if (w <= 0 || h <= 0) {
            return;
        }
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        beginSolid();
        buf.begin(GL_QUADS, VertexFormats.POSITION_COLOR);
        buf.vertex(x, y, 0).color(r, g, b, a).next();
        buf.vertex(x, y + h, 0).color(r, g, b, a).next();
        buf.vertex(x + w, y + h, 0).color(r, g, b, a).next();
        buf.vertex(x + w, y, 0).color(r, g, b, a).next();
        tess.draw();
        endSolid();
    }

    @Override
    public void rectGradientV(float x, float y, float w, float h, int argbTop, int argbBottom) {
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        beginSolid();
        buf.begin(GL_QUADS, VertexFormats.POSITION_COLOR);
        putVertex(buf, x, y, argbTop);
        putVertex(buf, x, y + h, argbBottom);
        putVertex(buf, x + w, y + h, argbBottom);
        putVertex(buf, x + w, y, argbTop);
        tess.draw();
        endSolid();
    }

    @Override
    public void rectGradientH(float x, float y, float w, float h, int argbLeft, int argbRight) {
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        beginSolid();
        buf.begin(GL_QUADS, VertexFormats.POSITION_COLOR);
        putVertex(buf, x, y, argbLeft);
        putVertex(buf, x, y + h, argbLeft);
        putVertex(buf, x + w, y + h, argbRight);
        putVertex(buf, x + w, y, argbRight);
        tess.draw();
        endSolid();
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
        beginSolid();
        // Center cross quads, then four corner fans (each its own draw).
        this.rect(x + r, y, w - 2 * r, h, argb);
        this.rect(x, y + r, r, h - 2 * r, argb);
        this.rect(x + w - r, y + r, r, h - 2 * r, argb);
        this.corner(x + r, y + r, r, 180, 270, argb);
        this.corner(x + w - r, y + r, r, 270, 360, argb);
        this.corner(x + w - r, y + h - r, r, 0, 90, argb);
        this.corner(x + r, y + h - r, r, 90, 180, argb);
        endSolid();
    }

    @Override
    public void rectRoundedOutline(float x, float y, float w, float h, float radius, int argb) {
        this.rect(x, y, w, 1, argb);
        this.rect(x, y + h - 1, w, 1, argb);
        this.rect(x, y + 1, 1, h - 2, argb);
        this.rect(x + w - 1, y + 1, 1, h - 2, argb);
    }

    private void corner(float cx, float cy, float r, int fromDeg, int toDeg, int argb) {
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL_TRIANGLES, VertexFormats.POSITION_COLOR);
        int steps = 6;
        for (int i = 0; i < steps; i++) {
            double a0 = Math.toRadians(fromDeg + (toDeg - fromDeg) * i / (double) steps);
            double a1 = Math.toRadians(fromDeg + (toDeg - fromDeg) * (i + 1) / (double) steps);
            buf.vertex(cx, cy, 0).color(argb >>> 16 & 0xFF, argb >>> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF).next();
            buf.vertex(cx + r * Math.cos(a0), cy + r * Math.sin(a0), 0)
                    .color(argb >>> 16 & 0xFF, argb >>> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF).next();
            buf.vertex(cx + r * Math.cos(a1), cy + r * Math.sin(a1), 0)
                    .color(argb >>> 16 & 0xFF, argb >>> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF).next();
        }
        tess.draw();
    }

    private static void putVertex(BufferBuilder buf, float x, float y, int argb) {
        buf.vertex(x, y, 0)
                .color(argb >>> 16 & 0xFF, argb >>> 8 & 0xFF, argb & 0xFF, argb >>> 24 & 0xFF)
                .next();
    }

    /** Alpha-blended, texture-less state block (raw GL11 — fixed pipeline). */
    private static void beginSolid() {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
    }

    private static void endSolid() {
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
    }

    @Override
    public void pushClip(float x, float y, float w, float h) {
        MinecraftClient client = MinecraftClient.getInstance();
        double scale = new Window(client).getScaleFactor();
        int physY = (int) (client.height - (y + h) * scale);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor((int) (x * scale), physY, (int) (w * scale), (int) (h * scale));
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
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
    }

    @Override
    public void popTransform() {
        GL11.glPopMatrix();
    }
}
