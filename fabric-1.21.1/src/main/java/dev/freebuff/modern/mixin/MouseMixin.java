package dev.freebuff.modern.mixin;

import dev.freebuff.modern.ModernHooks;
import dev.freebuff.modern.ModernState;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records mouse clicks for the CPS HUD element.
 *
 * <p>Target is {@link Mouse#onMouseButton}: in 1.21.1 raw GLFW button events
 * funnel through Mouse (MinecraftClient has no per-frame mouse-poll method),
 * so this sees every click exactly once, in any screen.</p>
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void freebuff$onMouseButton(long window, int button, int action, int mods,
                                        CallbackInfo ci) {
        if (ModernState.started && action == 1) {
            ModernHooks.onMouseClick(button);
        }
    }
}
