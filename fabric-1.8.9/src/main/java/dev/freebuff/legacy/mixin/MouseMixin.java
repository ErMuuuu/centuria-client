package dev.freebuff.legacy.mixin;

import dev.freebuff.legacy.Activator;
import dev.freebuff.legacy.LegacyHooks;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * CPS click tracking. 1.8.9 polls raw LWJGL mouse state inside the client
 * tick (MCP {@code runTick} → legacy-yarn {@link MinecraftClient#tick}), so
 * edge-detecting the buttons at tick start gives a clean 1-second CPS window
 * without redirecting vanilla attack/use logic.
 */
@Mixin(MinecraftClient.class)
public abstract class MouseMixin {

    /** Previous-tick button states for edge detection. */
    private static boolean freebuff$leftWasDown;
    private static boolean freebuff$rightWasDown;

    @Inject(method = "tick", at = @At("HEAD"))
    private void freebuff$onTickMouse(CallbackInfo ci) {
        if (!Activator.started) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen != null || !Mouse.isCreated()) {
            // GUI clicks are not combat clicks; also skip when ungrabbed.
            freebuff$leftWasDown = false;
            freebuff$rightWasDown = false;
            return;
        }
        boolean left = Mouse.isButtonDown(0);
        boolean right = Mouse.isButtonDown(1);
        // Record transitions into the 1s CPS window.
        if (left && !freebuff$leftWasDown) {
            LegacyHooks.onMouseClick(0);
        }
        if (right && !freebuff$rightWasDown) {
            LegacyHooks.onMouseClick(1);
        }
        freebuff$leftWasDown = left;
        freebuff$rightWasDown = right;
    }
}
