package dev.freebuff.runtime.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo
@Mixin(targets={"net.minecraft.class_7172"},remap=false)
public abstract class OptionTarget { }
