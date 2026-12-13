package dev.freebuff.runtime.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo
@Mixin(targets="me.flashyreese.mods.reeses_sodium_options.client.gui.widget.BaseWidget",remap=false)
public abstract class ReeseThemeTarget { }
