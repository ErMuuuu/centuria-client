package dev.freebuff.legacy.ui;

import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.Theme;
import dev.freebuff.core.version.VersionProvider;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/**
 * Centuria main menu for 1.8.9 (legacy yarn) — dark gradient, brand mark,
 * and a vertical button column drawn entirely through the shared canvas, so
 * the styling is identical to the modern target and independent of the
 * version's widget framework.
 */
public final class FreebuffGuiMainMenu extends Screen {

    private static final int BTN_W = 200;
    private static final int BTN_H = 22;
    private static final int BTN_COUNT = 4;
    private static final String[] LABELS = {"Singleplayer", "Multiplayer", "Options", "Quit Game"};

    private int mouseX;
    private int mouseY;

    @Override
    public void init() {
        this.mouseX = -1;
        this.mouseY = -1;
    }

    private int buttonX() {
        return this.width / 2 - BTN_W / 2;
    }

    private int buttonY(int index) {
        return this.height / 2 - (BTN_H + 6) * 2 + index * (BTN_H + 6);
    }

    private boolean hovered(int index) {
        int x = buttonX();
        int y = buttonY(index);
        return this.mouseX >= x && this.mouseX < x + BTN_W
                && this.mouseY >= y && this.mouseY < y + BTN_H;
    }

    private void activate(int index) {
        MinecraftClient client = MinecraftClient.getInstance();
        Screen current = this;
        switch (index) {
            case 0:
                client.setScreen(new net.minecraft.client.gui.screen.world.SelectWorldScreen(current));
                break;
            case 1:
                client.setScreen(new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(current));
                break;
            case 2:
                client.setScreen(new net.minecraft.client.gui.screen.SettingsScreen(current, client.options));
                break;
            case 3:
                client.stop();
                break;
            default:
                break;
        }
    }

    @Override
    public void render(int mouseX, int mouseY, float partialTicks) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        RootCanvas canvas = VersionProvider.get().canvas();
        float w = this.width;
        float h = this.height;

        canvas.rectGradientV(0, 0, w, h, 0xFF0B0B10, 0xFF14141C);

        canvas.fonts().drawCentered("CENTURIA", w / 2f, h * 0.20f, 22f, 0xFF7C6CFF);
        canvas.fonts().drawCentered("the performance client", w / 2f, h * 0.20f + 26f, 9f, 0xFF9AA0AC);
        canvas.rect(w / 2f - 75f, h * 0.20f + 40f, 150f, 1f, 0xFF7C6CFF);

        for (int i = 0; i < BTN_COUNT; i++) {
            float x = buttonX();
            float y = buttonY(i);
            boolean hot = hovered(i);
            canvas.rectRounded(x, y, BTN_W, BTN_H, 5f, hot ? 0xFF2A2A38 : 0xFF1C1C26);
            canvas.rectRoundedOutline(x, y, BTN_W, BTN_H, 5f, hot ? 0xFF7C6CFF : 0xFF2E2E3C);
            canvas.fonts().drawCentered(LABELS[i], x + BTN_W / 2f, y + BTN_H / 2f - 4f, 9f,
                    hot ? 0xFFF2F2F6 : Theme.TEXT_DIM);
        }

        canvas.fonts().drawCentered("Centuria Client 1.0.0 — Minecraft " + VersionProvider.get().gameVersion(),
                w / 2f, h - 24f, 8f, Theme.TEXT_DIM);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0) {
            for (int i = 0; i < BTN_COUNT; i++) {
                if (hovered(i)) {
                    activate(i);
                    return;
                }
            }
        }
    }

    @Override
    public boolean shouldPauseGame() {
        return false;
    }
}
