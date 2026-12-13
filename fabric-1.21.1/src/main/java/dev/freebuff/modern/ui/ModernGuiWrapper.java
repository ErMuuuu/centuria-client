package dev.freebuff.modern.ui;

import dev.freebuff.core.ui.ClickGuiScreen;
import dev.freebuff.modern.adapter.ModernCanvas;
import dev.freebuff.modern.adapter.ModernDraw;
import dev.freebuff.modern.adapter.ModernFontEngine;
import dev.freebuff.core.version.VersionProvider;
import net.minecraft.client.gui.DrawContext;
// DrawContext import retained intentionally: used in render(...) signature.
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * Hosts the core {@link ClickGuiScreen} inside a native 1.21.1 Screen,
 * translating input coordinates into design pixels and routing render calls
 * through the shared canvas.
 */
public final class ModernGuiWrapper extends Screen {

    private final ClickGuiScreen core;

    public ModernGuiWrapper(ClickGuiScreen core) {
        super(Text.literal("Centuria ClickGUI"));
        this.core = core;
    }

    @Override
    protected void init() {
        this.core.init();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        ModernDraw.begin(context);
        ModernFontEngine.Holder.context = context;
        ((ModernCanvas) VersionProvider.get().canvas()).beginFrame(delta / 20f);
        this.core.updateMouse(mouseX, mouseY);
        this.core.tickDrag();
        this.core.render(VersionProvider.get().canvas(), delta / 20f);

        ModernDraw.end();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return this.core.mouseClicked((float) mouseX, (float) mouseY, button)
                || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return this.core.mouseReleased((float) mouseX, (float) mouseY, button)
                || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount,
                                 double verticalAmount) {
        return this.core.mouseScrolled(verticalAmount)
                || super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return this.core.keyPressed(keyCode, scanCode, modifiers)
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        this.core.removed();
    }

    @Override
    public boolean shouldPause() {
        return this.core.wantsPause();
    }
}
