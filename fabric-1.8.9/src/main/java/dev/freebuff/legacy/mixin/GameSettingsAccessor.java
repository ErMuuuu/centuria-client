package dev.freebuff.legacy.mixin;

import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Legacy yarn stores gamma as a plain public float ({@code GameOptions.gamma})
 * so writes above 1.0 already work without an accessor — this interface
 * documents intent and provides a stable seam if Mojang-style clamping is
 * ever introduced. The legacy adapter writes the field directly today.
 */
@Mixin(GameOptions.class)
public interface GameSettingsAccessor {

    /** @return the raw gamma value (unclamped on this version). */
    @Accessor("gamma")
    float getGammaRaw();

    /** Writes the raw gamma value. */
    @Accessor("gamma")
    void setGammaRaw(float value);
}
