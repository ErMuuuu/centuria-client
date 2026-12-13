package dev.freebuff.legacy.adapter;

import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.item.ItemOps;
import dev.freebuff.core.version.FreebuffVersion;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.legacy.input.InputState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;
import net.minecraft.entity.effect.StatusEffect;

import java.nio.file.Path;

/**
 * 1.8.9 implementation of the version bridge, written against
 * <b>legacy yarn</b> (the Legacy-Fabric mapping set backports modern yarn
 * names onto 1.8.9 — {@code MinecraftClient}, {@code GameOptions.gamma},
 * {@code StatusEffect.BLINDNESS}, …).
 */
public final class LegacyAdapter implements MinecraftAdapter {

    private final LegacyCanvas canvas = new LegacyCanvas();
    private final LegacyItems items = new LegacyItems();
    private final InputState input = new InputState();

    @Override
    public FreebuffVersion version() {
        return FreebuffVersion.LEGACY_1_8_9;
    }

    @Override
    public String gameVersion() {
        return "1.8.9";
    }

    @Override
    public int fps() {
        return MinecraftClient.getCurrentFps();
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
        if (client.isInSingleplayer()) {
            return "Singleplayer";
        }
        return "—";
    }

    @Override
    public void sendChat(String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.sendChatMessage(message);
        }
    }

    @Override
    public void setGamma(float gamma) {
        // Legacy yarn keeps gamma as a plain unclamped float.
        MinecraftClient.getInstance().options.gamma = gamma;
    }

    @Override
    public float gamma() {
        return MinecraftClient.getInstance().options.gamma;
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
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.player.input.jumping;
    }

    @Override
    public boolean isCollidedHorizontally() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.player.horizontalCollision;
    }

    @Override
    public boolean isBlind() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.player.hasStatusEffect(StatusEffect.BLINDNESS);
    }

    @Override
    public int food() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player == null ? 20 : client.player.getHungerManager().getFoodLevel();
    }

    @Override
    public Path configDirectory() {
        // Spec-mandated location: .minecraft/customclient/freebuff/
        return MinecraftClient.getInstance().runDirectory.toPath()
                .resolve("customclient").resolve("freebuff");
    }

    @Override
    public int windowWidth() {
        return (int) window().getScaledWidth();
    }

    @Override
    public int windowHeight() {
        return (int) window().getScaledHeight();
    }

    @Override
    public int guiScale() {
        return window().getScaleFactor();
    }

    /** Fresh scale snapshot (the yarn Window is the 1.8.9 ScaledResolution). */
    private static Window window() {
        return new Window(MinecraftClient.getInstance());
    }

    @Override
    public ItemOps items() {
        return this.items;
    }

    @Override
    public RootCanvas canvas() {
        return this.canvas;
    }

    /** @return the input tracker (CPS ring buffers). */
    public InputState input() {
        return this.input;
    }
}
