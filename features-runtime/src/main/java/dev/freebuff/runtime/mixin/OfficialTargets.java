package dev.freebuff.runtime.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo
@Mixin(targets={"net.minecraft.client.multiplayer.ServerStatusPinger","net.minecraft.network.Connection","net.minecraft.client.Minecraft","net.minecraft.client.MouseHandler","net.minecraft.client.gui.Hud","net.minecraft.client.renderer.GameRenderer","net.minecraft.client.Camera","net.minecraft.world.entity.Entity","net.minecraft.client.OptionInstance","net.minecraft.client.gui.screens.PauseScreen","net.minecraft.client.gui.screens.Screen","net.minecraft.client.gui.components.AbstractButton","net.minecraft.client.gui.components.LockIconButton","net.minecraft.client.gui.components.AbstractSliderButton","net.minecraft.client.gui.components.AbstractSelectionList","net.minecraft.client.gui.components.EditBox","net.minecraft.client.gui.screens.advancements.AdvancementsScreen"},remap=false)
public abstract class OfficialTargets { }
