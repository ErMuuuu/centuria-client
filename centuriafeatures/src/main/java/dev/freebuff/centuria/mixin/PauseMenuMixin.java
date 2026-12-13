package dev.freebuff.centuria.mixin;

import dev.freebuff.centuria.FeaturesScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Injects a vanilla-styled "Features" button into the ESC pause menu,
 * sitting below the standard two-column grid in the spare row (same slot
 * pattern vanilla uses for "Player Reporting" — a full-width 204px button).
 */
@Mixin(GameMenuScreen.class)
public abstract class PauseMenuMixin extends Screen {

    protected PauseMenuMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void centuria$addFeaturesButton(CallbackInfo ci) {
        ButtonWidget features = ButtonWidget.builder(
                        Text.translatable("centuria.features.menu"), b ->
                                this.client.setScreen(new FeaturesScreen(this)))
                .dimensions(this.width / 2 - 102, this.height / 2 + 78, 204, 20)
                .build();
        addDrawableChild(features);
    }
}
