package dev.freebuff.legacy.mixin;

import dev.freebuff.legacy.Activator;
import dev.freebuff.legacy.LegacyHooks;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderWorld(FJ)V", at = @At("RETURN"), require = 1)
    private void centuria$renderWorld(float partialTicks, long finishTimeNano, CallbackInfo ci) {
        if (Activator.started) { LegacyHooks.onRender3D(partialTicks); }
    }
}
