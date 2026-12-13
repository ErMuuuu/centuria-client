package dev.freebuff.legacy;

import dev.freebuff.core.ui.ClickGuiScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/**
 * Hosts the core {@link ClickGuiScreen} inside the 1.8.9 legacy-yarn
 * {@link Screen} — which mixes yarn names with classic GuiScreen signatures
 * ({@code void render(int,int,float)}, {@code keyPressed(char,int)},
 * {@code shouldPauseGame()}). Mouse coordinates arrive already in GUI pixels
 * on this target.
 */
public final class LegacyGuiWrapper extends Screen {

    private final ClickGuiScreen core;

    public LegacyGuiWrapper(ClickGuiScreen core) {
        this.core = core;
    }

    @Override
    public void init() {
        this.core.init();
    }

    @Override
    public void resize(MinecraftClient client, int width, int height) {
        super.resize(client, width, height);
        this.core.init();
    }

    @Override
    public void render(int mouseX, int mouseY, float partialTicks) {
        this.core.updateMouse(mouseX, mouseY);
        this.core.tickDrag();
        this.core.render(
                dev.freebuff.core.version.VersionProvider.get().canvas(), partialTicks / 20f);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        this.core.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        this.core.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouse() {
        super.handleMouse();
        // super's loop consumed the latest event; its wheel delta drives
        // panel scrolling. One notch per event, sign-compensated (LWJGL2
        // wheel is positive away from the user).
        int wheel = org.lwjgl.input.Mouse.getEventDWheel();
        if (wheel != 0) {
            this.core.mouseScrolled(wheel > 0 ? 1 : -1);
        }
    }

    @Override
    protected void keyPressed(char typedChar, int keyCode) {
        // Translate LWJGL2 ESC (1) to GLFW ESC (256) for the core screen.
        int glfwKey = keyCode == 1 ? 256 : KeyTranslator.toGlfw(keyCode);
        this.core.keyPressed(glfwKey, 0, 0);
        // The core screen closes itself via its native closer on ESC.
    }

    @Override
    public void removed() {
        this.core.removed();
    }

    @Override
    public boolean shouldPauseGame() {
        return this.core.wantsPause();
    }
}
