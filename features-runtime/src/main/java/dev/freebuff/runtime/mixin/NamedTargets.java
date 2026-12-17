package dev.freebuff.runtime.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo
@Mixin(targets={"net.minecraft.client.network.MultiplayerServerListPinger","net.minecraft.network.ClientConnection","net.minecraft.client.MinecraftClient","net.minecraft.client.Mouse","net.minecraft.client.gui.hud.InGameHud","net.minecraft.client.render.GameRenderer","net.minecraft.client.render.Camera","net.minecraft.entity.Entity","net.minecraft.client.option.SimpleOption","net.minecraft.client.gui.screen.GameMenuScreen","net.minecraft.client.gui.screen.Screen","net.minecraft.client.gui.widget.PressableWidget","net.minecraft.client.gui.widget.LockButtonWidget","net.minecraft.client.gui.widget.SliderWidget","net.minecraft.client.gui.widget.EntryListWidget","net.minecraft.client.gui.widget.TextFieldWidget"},remap=false)
public abstract class NamedTargets { }
