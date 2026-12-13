package dev.freebuff.centuria.mixin;

import dev.freebuff.centuria.FeatureState;
import dev.freebuff.centuria.CenturiaInput;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Freelook: while the freelook key (right Alt) is held, the camera's
 * rotation decouples from the player — the mouse offsets the camera by the
 * accumulated {@link CenturiaInput} angles instead of turning the character.
 * The player's real rotations are never touched, so no rotation packets
 * are affected.
 *
 * <p>Rotation is written through the shadowed fields (the vanilla setter
 * is protected and the setter also does extra bookkeeping we must skip
 * while freelooking).</p>
 */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected float yaw;

    @Shadow
    protected float pitch;

    @Unique
    private static boolean centuria$engaged;

    @Inject(method = "setRotation", at = @At("HEAD"), cancellable = true)
    private void centuria$freelook(float yaw, float pitch, CallbackInfo ci) {
        if (FeatureState.freelook() && CenturiaInput.isFreelookHeld()) {
            if (!centuria$engaged) {
                centuria$engaged = true;
                CenturiaInput.yawOffset = 0;
                CenturiaInput.pitchOffset = 0;
            }
            this.yaw = yaw + CenturiaInput.yawOffset;
            this.pitch = Math.max(-90.0F, Math.min(90.0F, pitch + CenturiaInput.pitchOffset));
            ci.cancel();
        } else {
            centuria$engaged = false;
        }
    }
}
