package dev.freebuff.modern.mixin;

import dev.freebuff.core.ClientBootstrap;
import dev.freebuff.modern.ModernHooks;
import dev.freebuff.modern.ModernState;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client tick + shutdown lifecycle hooks.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void freebuff$onTick(CallbackInfo ci) {
        if (ModernState.started) {
            ModernHooks.onTick((MinecraftClient) (Object) this);
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void freebuff$onRenderHead(CallbackInfo ci) {
        // Frame-start hook reserved for global frame bookkeeping.
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void freebuff$onStop(CallbackInfo ci) {
        if (ModernState.started) {
            ClientBootstrap.get().shutdown();
        }
    }
}
