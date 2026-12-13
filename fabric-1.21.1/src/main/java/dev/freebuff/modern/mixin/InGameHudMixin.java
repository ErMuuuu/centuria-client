package dev.freebuff.modern.mixin;

import dev.freebuff.modern.ModernHooks;
import dev.freebuff.modern.ModernState;
import dev.freebuff.modern.adapter.ModernCanvas;
import dev.freebuff.modern.adapter.ModernDraw;
import dev.freebuff.modern.adapter.ModernFontEngine;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Renders the Centuria HUD after the vanilla HUD layer. The DrawContext is
 * published so canvas/font calls can route through it.
 *
 * <p>Signature notes:</p>
 * <ul>
 *   <li>1.21 renders the HUD in {@code renderOverlay(DrawContext, RenderTickCounter)};
 *       on 1.20.x the same content lives in {@code render(DrawContext, float)} —
 *       rename the target and pass {@code tickDelta / 20f} when retargeting.</li>
 *   <li>{@code defaultRequire = 0} in the mixin config means a mismatch
 *       degrades to "Centuria HUD not drawn" instead of crashing — check
 *       logs if the HUD is missing.</li>
 * </ul>
 */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void freebuff$onHudRender(DrawContext context, RenderTickCounter tickCounter,
                                      CallbackInfo ci) {
        if (!ModernState.started) {
            return;
        }
        float frameDelta = tickCounter.getTickDelta(false) / 20f;
        ModernDraw.begin(context);
        ModernFontEngine.Holder.context = context;
        ((ModernCanvas) ((dev.freebuff.core.version.VersionProvider.get()).canvas()))
                .beginFrame(frameDelta);
        ModernHooks.onHudRender(frameDelta);
        ModernDraw.end();
    }
}
