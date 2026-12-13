package dev.freebuff.modern.mixin;

import dev.freebuff.modern.ModernHooks;
import dev.freebuff.modern.ModernState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Publishes {@code EventRender3D} after the world has rendered, with camera
 * transform state applied — the point where overlay geometry (tracers, ESPs)
 * can be drawn in world space.
 *
 * <p>Signature note: 1.21's {@code WorldRenderer.render} takes a
 * {@code RenderTickCounter}; older versions take {@code float tickDelta}.</p>
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {

    @Inject(method = "render", at = @At("RETURN"))
    private void freebuff$onWorldRender(RenderTickCounter tickCounter, boolean renderBlockOutline,
                                        Camera camera, net.minecraft.client.render.GameRenderer gameRenderer,
                                        net.minecraft.client.render.LightmapTextureManager lightmap,
                                        Matrix4f positionMatrix, Matrix4f projectionMatrix, CallbackInfo ci) {
        if (!ModernState.started) {
            return;
        }
        ModernHooks.onRender3D(camera.getPos().x, camera.getPos().y, camera.getPos().z,
                tickCounter.getTickDelta(false));
    }
}
