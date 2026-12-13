package dev.freebuff.legacy.mixin;

import dev.freebuff.legacy.Activator;
import dev.freebuff.legacy.LegacyHooks;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client lifecycle hooks on 1.8.9 (legacy yarn): per-tick events, world load
 * detection and the shutdown auto-save. Legacy yarn maps the MCP
 * {@code runTick} to {@link MinecraftClient#tick} and
 * {@code shutdownMinecraftApplet} to {@link MinecraftClient#stop}.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void freebuff$onTick(CallbackInfo ci) {
        if (Activator.started) {
            LegacyHooks.onTick(MinecraftClient.getInstance());
        }
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void freebuff$onShutdown(CallbackInfo ci) {
        if (Activator.started) {
            dev.freebuff.core.ClientBootstrap.get().shutdown();
        }
    }
}
