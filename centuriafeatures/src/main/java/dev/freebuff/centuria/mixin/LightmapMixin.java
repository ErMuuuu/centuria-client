package dev.freebuff.centuria.mixin;

import dev.freebuff.centuria.FeatureState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fullbright: the gamma value read inside
 * {@link LightmapTextureManager#update} becomes effectively maximum while
 * the toggle is on, so dark areas render fully lit — no night vision
 * effect needed. The redirect swaps the <i>value</i> of the user's gamma
 * option (never the option itself), so vanilla option widgets stay intact.
 */
@Mixin(LightmapTextureManager.class)
public abstract class LightmapMixin {

    @Redirect(
            method = "update",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;"),
            expect = 0)
    private Object centuria$fullbrightGamma(SimpleOption<Double> gammaOption) {
        if (FeatureState.fullbright() && isTheGammaOption(gammaOption)) {
            return Double.valueOf(16.0D);
        }
        return gammaOption.getValue();
    }

    private static boolean isTheGammaOption(SimpleOption<Double> candidate) {
        GameOptions options = MinecraftClient.getInstance().options;
        return options != null && options.getGamma() == candidate;
    }

    /**
     * Night vision: update() calls {@code player.hasStatusEffect(...)} twice
     * (verified against yarn 1.21.1+build.3 bytecode — ordinal 0 is the
     * NIGHT_VISION check, ordinal 1 is CONDUIT_POWER). Redirecting ordinal 0 to
     * report "always present" gives the vanilla night-vision lighting curve
     * (softer than fullbright's gamma 16) without touching the player's real
     * effects or sending anything to the server.
     */
    @Redirect(
            method = "update",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/network/ClientPlayerEntity;hasStatusEffect(Lnet/minecraft/registry/entry/RegistryEntry;)Z",
                    ordinal = 0))
    private boolean centuria$nightVision(ClientPlayerEntity player,
                                     RegistryEntry<StatusEffect> effect) {
        if (FeatureState.nightvision() && effect == StatusEffects.NIGHT_VISION) {
            return true;
        }
        return player.hasStatusEffect(effect);
    }
}
