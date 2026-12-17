package dev.freebuff.modern.mixin;

import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;

/** Historical mixin marker. Minecraft owns the title screen; no replacement is installed. */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin { }
