package dev.freebuff.runtime.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.gui.widgets.AbstractWidget",remap=false)
public abstract class SodiumThemeTarget { }
