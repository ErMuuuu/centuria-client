package dev.freebuff.centuria.mixin;

import dev.freebuff.centuria.FeatureState;
import dev.freebuff.centuria.CenturiaInput;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Toggle Sprint / Toggle Sneak, Lunar-style, applied at the tail of
 * {@code KeyboardInput.tick} — after vanilla has filled the input fields
 * and before {@code ClientPlayerEntity.tickMovement} consumes them.
 *
 * <p><b>Toggle Sneak:</b> while the sneak latch is ON the sneak input is
 * forced every tick, so the vanilla "press once, sneak until pressed
 * again" behaviour works everywhere (including GUIs and flying).</p>
 *
 * <p><b>Toggle Sprint:</b> instead of requiring the double-tap/dedicated
 * key, sprint is re-engaged every tick while moving forward. The guard
 * conditions mirror vanilla's {@code canStartSprinting} (food above 6, no
 * vehicle, not touching water or a ladder, no wall collision) so the flag
 * is only forced when vanilla itself would allow it — that keeps the
 * client↔server sprint packet flow sane instead of flip-flopping every
 * tick.</p>
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {

    @Inject(method = "tick", at = @At("TAIL"))
    private void centuria$applyToggles(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) {
            return;
        }
        if (FeatureState.toggleSneak() && CenturiaInput.isSneakLatched()) {
            this.sneaking = true;
        }
        if (FeatureState.toggleSprint()
                && !player.isSprinting()
                && this.pressingForward
                && !this.sneaking
                && !player.isUsingItem()
                && !player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS)
                && player.getHungerManager().getFoodLevel() > 6
                && !player.hasVehicle()
                && !player.isTouchingWater()
                && !player.isClimbing()
                && !player.isFallFlying()
                && !player.horizontalCollision) {
            player.setSprinting(true);
        }
    }
}
