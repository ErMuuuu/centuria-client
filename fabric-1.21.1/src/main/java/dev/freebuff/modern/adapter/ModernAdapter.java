package dev.freebuff.modern.adapter;

import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.item.ItemOps;
import dev.freebuff.core.version.FreebuffVersion;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.modern.input.InputState;
import dev.freebuff.modern.mixin.SimpleOptionAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.entity.effect.StatusEffects;

import java.nio.file.Path;

/**
 * 1.21.1 implementation of the version bridge.
 */
public final class ModernAdapter implements MinecraftAdapter {

    private final ModernCanvas canvas = new ModernCanvas();
    private final ModernItems items = new ModernItems();
    private final InputState input = new InputState();

    @Override
    public FreebuffVersion version() {
        return FreebuffVersion.MODERN_1_21_1;
    }

    @Override
    public String gameVersion() {
        return MinecraftClient.getInstance().getGameVersion();
    }

    @Override
    public int fps() {
        return MinecraftClient.getInstance().getCurrentFps();
    }

    @Override
    public int cpsLeft() {
        return this.input.cpsLeft();
    }

    @Override
    public int cpsRight() {
        return this.input.cpsRight();
    }

    @Override
    public String serverAddress() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getCurrentServerEntry() != null) {
            return client.getCurrentServerEntry().address;
        }
        if (client.isIntegratedServerRunning()) {
            return "Singleplayer";
        }
        return "—";
    }

    @Override
    public void sendChat(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.networkHandler.sendChatMessage(message);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void setGamma(float gamma) {
        SimpleOption<Double> option = MinecraftClient.getInstance().options.getGamma();
        // The vanilla codec clamps 0..1 on setValue; force raw for >1 support.
        ((SimpleOptionAccessor<Double>) (Object) option).setValueRaw((double) gamma);
    }

    @Override
    public float gamma() {
        SimpleOption<Double> option = MinecraftClient.getInstance().options.getGamma();
        return option.getValue().floatValue();
    }

    @Override
    public void setSprinting(boolean sprinting) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.player.isSprinting() != sprinting) {
            client.player.setSprinting(sprinting);
        }
    }

    @Override
    public boolean isScreenOpen() {
        return MinecraftClient.getInstance().currentScreen != null;
    }

    @Override
    public float inputForward() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player == null || client.player.input == null
                ? 0.0f
                : client.player.input.movementForward;
    }

    @Override
    public float inputStrafe() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player == null || client.player.input == null
                ? 0.0f
                : client.player.input.movementSideways;
    }

    @Override
    public boolean isSneaking() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.player.isSneaking();
    }

    @Override
    public boolean isJumping() {
        return this.input.jumpHeld();
    }

    @Override
    public boolean isCollidedHorizontally() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.player.horizontalCollision;
    }

    @Override
    public boolean isBlind() {
        // StatusEffects fields are RegistryEntry<StatusEffect> on 1.21,
        // matching hasStatusEffect's parameter directly.
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.player.hasStatusEffect(StatusEffects.BLINDNESS);
    }

    @Override
    public int food() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player == null ? 20 : client.player.getHungerManager().getFoodLevel();
    }

    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir().resolve("freebuff");
    }

    @Override
    public int windowWidth() {
        return MinecraftClient.getInstance().getWindow().getScaledWidth();
    }

    @Override
    public int windowHeight() {
        return MinecraftClient.getInstance().getWindow().getScaledHeight();
    }

    @Override
    public int guiScale() {
        return (int) MinecraftClient.getInstance().getWindow().getScaleFactor();
    }

    @Override
    public ItemOps items() {
        return this.items;
    }

    @Override
    public RootCanvas canvas() {
        return this.canvas;
    }

    /** @return the input state tracker (jump key, CPS). */
    public InputState input() {
        return this.input;
    }
}
