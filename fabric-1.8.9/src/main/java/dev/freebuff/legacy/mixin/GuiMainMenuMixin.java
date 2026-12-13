package dev.freebuff.legacy.mixin;

import dev.freebuff.legacy.Activator;
import dev.freebuff.legacy.ui.FreebuffGuiMainMenu;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla main menu with the Freebuff one. Injection at the
 * no-arg {@code init} RETURN means the vanilla screen initialized first; if
 * the currently displayed screen is still the vanilla menu we swap to ours.
 */
@Mixin(TitleScreen.class)
public abstract class GuiMainMenuMixin {

    @Inject(method = "init", at = @At("RETURN"))
    private void freebuff$replaceMainMenu(CallbackInfo ci) {
        if (!Activator.started) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen instanceof TitleScreen
                && !(client.currentScreen instanceof FreebuffGuiMainMenu)) {
            client.setScreen(new FreebuffGuiMainMenu());
        }
    }
}
