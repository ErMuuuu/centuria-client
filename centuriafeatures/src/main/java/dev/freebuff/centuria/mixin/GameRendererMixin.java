package dev.freebuff.centuria.mixin;

import dev.freebuff.centuria.FeatureState;
import dev.freebuff.centuria.CenturiaInput;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zoom: scales the computed FOV down while zoom is on and the activation
 * key (left Alt) is held, Lunar-style.
 *
 * <p>Implemented as an explicit {@code Inject ... RETURN} capture instead
 * of {@code ModifyVariable}: {@code getFov} has several double locals and
 * an implicit ModifyVariable there is ambiguous (its APPLY crashed the
 * game at class-load time). The callback form targets the return value
 * directly — unambiguous and safe.</p>
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "getNightVisionStrength", at = @At("HEAD"), cancellable = true)
    private static void centuria$nightVision(net.minecraft.entity.LivingEntity entity,
                                             float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (FeatureState.nightvision()) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "getFov(Lnet/minecraft/client/render/Camera;FZ)D",
            at = @At("RETURN"), cancellable = true)
    private void centuria$zoomFov(Camera camera, float tickDelta, boolean useFovSetting,
                              CallbackInfoReturnable<Double> cir) {
        if (FeatureState.zoom() && CenturiaInput.isZoomHeld()) {
            cir.setReturnValue(cir.getReturnValueD() * 0.35D);
        }
    }

    /**
     * No Hurt Cam: cancels {@code tiltViewWhenHurt} (the damage screen-shake
     * / red tilt roll, yarn name verified against 1.21.1+build.3) at its
     * head. Purely visual — nothing about damage handling changes.
     */
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void centuria$noHurtCam(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (FeatureState.nohurtcam()) {
            ci.cancel();
        }
    }
}
