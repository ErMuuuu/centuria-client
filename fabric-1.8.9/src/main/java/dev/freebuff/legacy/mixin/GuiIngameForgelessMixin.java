package dev.freebuff.legacy.mixin;

import dev.freebuff.legacy.Activator;
import dev.freebuff.legacy.LegacyHooks;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders the Centuria HUD after the vanilla 2D overlay. Legacy yarn maps
 * MCP {@code GuiIngame.renderGameOverlay} to {@link InGameHud#render(float)}.
 */
@Mixin(InGameHud.class)
public abstract class GuiIngameForgelessMixin {

    @Inject(method = "render", at = @At("RETURN"))
    private void freebuff$onOverlay(float partialTicks, CallbackInfo ci) {
        if (Activator.started) {
            LegacyHooks.onRender2D(partialTicks);
        }
    }
}
