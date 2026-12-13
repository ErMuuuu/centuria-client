package dev.freebuff.modern.ui;

import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.version.VersionProvider;
import dev.freebuff.modern.adapter.ModernDraw;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.text.Text;

/**
 * Centuria main menu for 1.21.1. Drawn through the shared RootCanvas for a
 * modern, flat look: dark gradient backdrop, big brand mark, and a clean
 * vertical button column.
 */
public final class FreebuffTitleScreen extends Screen {

    private static final float BTN_W = 200.0f;
    private static final float BTN_H = 22.0f;
    private static final float BTN_GAP = 6.0f;

    /** Simple rectangle button record used by this screen. */
    private record Button(String label, float x, float y, float w, float h, Runnable action) {
        boolean hit(float px, float py) {
            return px >= this.x && px <= this.x + this.w && py >= this.y && py <= this.y + this.h;
        }
    }

    private Button[] buttons;

    public FreebuffTitleScreen() {
        super(Text.literal("Centuria Client"));
    }

    @Override
    protected void init() {
        float cx = (float) this.width / 2f - BTN_W / 2f;
        float y = Math.max(82f, (float) this.height / 2f - 40f);
        this.buttons = new Button[]{
                new Button("Singleplayer", cx, y, BTN_W, BTN_H, () ->
                        this.client.setScreen(new net.minecraft.client.gui.screen.world.SelectWorldScreen(this))),
                new Button("Multiplayer", cx, y + (BTN_H + BTN_GAP), BTN_W, BTN_H, () ->
                        this.client.setScreen(new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(this))),
                new Button("Options", cx, y + (BTN_H + BTN_GAP) * 2, BTN_W, BTN_H, () ->
                        this.client.setScreen(new OptionsScreen(this, this.client.options))),
                new Button("Quit Game", cx, y + (BTN_H + BTN_GAP) * 3, BTN_W, BTN_H, () ->
                        this.client.scheduleStop())
        };
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        ModernDraw.begin(context);
        RootCanvas canvas = VersionProvider.get().canvas();

        float w = this.width;
        float h = this.height;
        canvas.rectGradientV(0, 0, w, h, 0xFF0B0B10, 0xFF14141C);

        // Brand mark
        canvas.fonts().drawCentered("CENTURIA", w / 2f, 20f, 18f, 0xFF7C6CFF);
        canvas.fonts().drawCentered("the performance client", w / 2f, 46f,
                9f, 0xFF9AA0AC);
        canvas.rect(w / 2f - 75f, 60f, 150f, 1f, 0xFF7C6CFF);

        // Buttons
        for (Button b : this.buttons) {
            boolean hover = b.hit(mouseX, mouseY);
            canvas.rectRounded(b.x(), b.y(), b.w(), b.h(), 4f,
                    hover ? 0xFF1B1B26 : 0xFF14141C);
            canvas.rectRoundedOutline(b.x(), b.y(), b.w(), b.h(), 4f,
                    hover ? 0xFF7C6CFF : Theme.PANEL_OUTLINE);
            canvas.fonts().drawCentered(b.label(), b.x() + b.w() / 2f,
                    b.y() + (b.h() - 9f) / 2f, 9f, Theme.TEXT);
        }

        canvas.fonts().drawCentered("Centuria Client 1.0.0 — Minecraft " + VersionProvider.get().gameVersion(),
                w / 2f, h - 24f, 8f, Theme.TEXT_DIM);

        ModernDraw.end();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (Button b : this.buttons) {
                if (b.hit((float) mouseX, (float) mouseY)) {
                    b.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
