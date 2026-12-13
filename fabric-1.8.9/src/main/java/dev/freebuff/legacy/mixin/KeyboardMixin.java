package dev.freebuff.legacy.mixin;

import dev.freebuff.legacy.Activator;
import dev.freebuff.legacy.LegacyHooks;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Raw keyboard funnel on 1.8.9 (legacy yarn). MCP {@code dispatchKeypresses}
 * maps to {@link MinecraftClient#handleKeyInput} — the per-event special-key
 * handler called from the {@code while (Keyboard.next())} pump, so the event
 * state on {@link Keyboard} is current for every press/release/repeat.
 */
@Mixin(MinecraftClient.class)
public abstract class KeyboardMixin {

    @Inject(method = "handleKeyInput", at = @At("HEAD"), cancellable = true)
    private void freebuff$onRawKey(CallbackInfo ci) {
        if (!Activator.started) {
            return;
        }
        int lwjglKey = Keyboard.getEventKey();
        boolean pressed = Keyboard.getEventKeyState();
        // Action semantics mirror GLFW: 0 = release, 1 = press, 2 = repeat.
        int action = pressed ? 1 : (Keyboard.isRepeatEvent() ? 2 : 0);
        if (!LegacyHooks.onRawKey(lwjglKey, action)) {
            ci.cancel();
        }
    }
}
