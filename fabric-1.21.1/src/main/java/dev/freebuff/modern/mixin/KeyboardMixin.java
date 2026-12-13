package dev.freebuff.modern.mixin;

import dev.freebuff.modern.ModernHooks;
import dev.freebuff.modern.ModernState;
import net.minecraft.client.Keyboard;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts key events at the GLFW boundary so the core can consume them
 * (ClickGUI open/close, module binds, swallow-while-GUI-open).
 */
@Mixin(Keyboard.class)
public abstract class KeyboardMixin {

    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void freebuff$onKey(long window, int key, int scancode, int action, int modifiers,
                                CallbackInfo ci) {
        if (!ModernState.started) {
            return;
        }
        if (!ModernHooks.onKey(window, key, scancode, action, modifiers)) {
            ci.cancel();
        }
    }
}
