package dev.freebuff.modern.mixin;

import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes SimpleOption internals for the Fullbright module: the vanilla
 * codec clamps writes to 0..1; this accessor lets the adapter set the raw
 * value so gamma can exceed the clamp (handled in ModernAdapter).
 */
@Mixin(SimpleOption.class)
public interface SimpleOptionAccessor<T> {

    /** @return the raw, unclamped value. */
    @Accessor("value")
    T getValueRaw();

    /** Writes the raw, unclamped value. */
    @Accessor("value")
    void setValueRaw(T value);
}
