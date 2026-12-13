package dev.freebuff.modern.mixin;

import dev.freebuff.modern.ui.FreebuffTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla main menu with the Freebuff one. The vanilla screen
 * is still constructed first so its init logic (splash texts, demo checks)
 * runs, then we swap in ours.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {

    @Inject(method = "init", at = @At("RETURN"))
    private void freebuff$replaceTitleScreen(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen instanceof TitleScreen
                && !(client.currentScreen instanceof FreebuffTitleScreen)) {
            client.setScreen(new FreebuffTitleScreen());
        }
    }
}
