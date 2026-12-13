package dev.freebuff.centuria.mixin;

import dev.freebuff.centuria.FeatureState;
import dev.freebuff.centuria.CenturiaInput;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures raw cursor deltas while the freelook key is held so the free
 * camera can accumulate offsets. Injecting into {@code onCursorPos} (the
 * GLFW callback entry) sees the delta BEFORE vanilla decides what to do
 * with it; the player's own rotation handling stays untouched.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {

    @Unique
    private double centuria$lastX = Double.MIN_VALUE;

    @Unique
    private double centuria$lastY = Double.MIN_VALUE;

    @Inject(method = "onCursorPos", at = @At("HEAD"))
    private void centuria$captureFreelookDeltas(long window, double x, double y, CallbackInfo ci) {
        if (!FeatureState.freelook() || !CenturiaInput.isFreelookHeld()) {
            centuria$lastX = Double.MIN_VALUE;
            centuria$lastY = Double.MIN_VALUE;
            return;
        }
        if (centuria$lastX != Double.MIN_VALUE) {
            CenturiaInput.freelookDelta(x - centuria$lastX, y - centuria$lastY);
        }
        centuria$lastX = x;
        centuria$lastY = y;
    }
}
