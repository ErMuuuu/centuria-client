package dev.freebuff.core.module;

import dev.freebuff.core.ClientBootstrap;
import dev.freebuff.core.setting.BooleanSetting;
import dev.freebuff.core.setting.NumberSetting;
import dev.freebuff.core.util.KeyCodes;

/**
 * Opens the Centuria ClickGUI. Bound to RIGHT_SHIFT by default.
 *
 * <p>This module never "enables" — the bind press opens the screen directly
 * and the module stays off so it renders in the array list only while the GUI
 * is actually open.</p>
 */
public final class ClickGuiModule extends Module {

    public final NumberSetting scale = register(new NumberSetting(
            "Scale", 0.75, 1.5, 0.05, 1.0));

    public final BooleanSetting blur = register(new BooleanSetting(
            "Blur", "Blur the game behind the GUI", true));

    public final BooleanSetting pause = register(new BooleanSetting(
            "Pause singleplayer", "Open to singleplayer pause menu", false));

    private final int openBind = KeyCodes.RIGHT_SHIFT;

    public ClickGuiModule() {
        super("ClickGUI", "Opens the Centuria menu", Category.RENDER);
        this.setAutoSubscribe(false);
    }

    @Override
    protected void onEnable() {
        // Immediately close the loop: opening the GUI disables the module.
        ClientBootstrap.get().ui().openClickGui();
        this.disable();
    }

    public int openBind() {
        return this.openBind;
    }
}
