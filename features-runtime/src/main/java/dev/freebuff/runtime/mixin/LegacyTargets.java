package dev.freebuff.runtime.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo
@Mixin(targets={"net.minecraft.class_1848","net.minecraft.class_1957","net.minecraft.class_1600","net.minecraft.class_524","net.minecraft.class_864","net.minecraft.class_385"},remap=false)
public abstract class LegacyTargets { }
