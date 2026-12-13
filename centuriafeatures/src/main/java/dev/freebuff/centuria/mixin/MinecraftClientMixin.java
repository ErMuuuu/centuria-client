package dev.freebuff.centuria.mixin;

import dev.freebuff.centuria.CenturiaInput;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures per-tick input state: the raw GLFW hold keys (zoom / freelook)
 * plus the sneak key's pressed state (via the vanilla {@code sneakKey}
 * binding, so rebinds are honoured) for the toggle-sneak latch.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    @Shadow
    public GameOptions options;

    @Inject(method = "tick", at = @At("HEAD"))
    private void centuria$captureHeldKeys(CallbackInfo ci) {
        CenturiaInput.updateHolds();
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (client.world == null || !dev.freebuff.centuria.FeatureState.toggleSneak()) {
            CenturiaInput.resetSneak();
            return;
        }
        if (this.options != null && client.currentScreen == null) {
            CenturiaInput.sneakKeyEdge(this.options.sneakKey.isPressed());
        }
    }
}
