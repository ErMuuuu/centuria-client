package dev.freebuff.legacy;

import dev.freebuff.core.ClientBootstrap;
import dev.freebuff.core.event.EventKeyInput;
import dev.freebuff.core.event.EventManager;
import dev.freebuff.core.event.EventPacket;
import dev.freebuff.core.event.EventRender2D;
import dev.freebuff.core.event.EventRender3D;
import dev.freebuff.core.event.EventTick;
// Note: EventMotionUpdate is dispatched by ClientPlayerEntityMixin directly.
import dev.freebuff.core.event.EventWorldLoad;
import dev.freebuff.core.ui.ClickGuiScreen;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.legacy.adapter.LegacyAdapter;
import dev.freebuff.legacy.adapter.LegacyCanvas;
import net.minecraft.client.MinecraftClient;

/**
 * Static bridge the 1.8.9 mixins call into. Key translation (LWJGL2 ->
 * GLFW) happens here so binds stay portable with the modern target.
 */
public final class LegacyHooks {

    private static MinecraftAdapter adapter;
    private static boolean wasInWorld;

    private LegacyHooks() {
    }

    /** Wire-up from the entrypoint. */
    public static void init(MinecraftAdapter adapter) {
        LegacyHooks.adapter = adapter;
    }

    /** @return the installed adapter (null-safe for early mixin calls). */
    public static MinecraftAdapter adapter() {
        return LegacyHooks.adapter;
    }

    /** Client tick start hook. */
    public static void onTick(MinecraftClient client) {
        dev.freebuff.core.discord.DiscordRPC.get().setInGame(client.world != null);
        EventManager.post(EventTick.class);
        boolean inWorld = client.world != null && client.player != null;
        if (inWorld != wasInWorld) {
            wasInWorld = inWorld;
            EventWorldLoad e = EventManager.bus().singletonFor(EventWorldLoad.class);
            e.loaded = inWorld;
            EventManager.post(e);
        }
    }

    /** 2D overlay hook (after vanilla HUD). */
    public static void onRender2D(float partialTicks) {
        ((LegacyCanvas) ((LegacyAdapter) adapter()).canvas()).beginFrame(partialTicks / 20f);
        EventRender2D e = EventManager.bus().singletonFor(EventRender2D.class);
        e.width = adapter().windowWidth();
        e.height = adapter().windowHeight();
        e.frameDelta = partialTicks / 20f;
        EventManager.post(e);
    }

    /** World render hook (interpolated camera position for world-space overlays). */
    public static void onRender3D(float partialTicks) {
        EventRender3D e = EventManager.bus().singletonFor(EventRender3D.class);
        e.partialTicks = partialTicks;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            // Player position approximates the camera origin for world-space overlays.
            net.minecraft.util.math.Vec3d pos = client.player.getPos();
            e.cameraX = pos.x;
            e.cameraY = pos.y;
            e.cameraZ = pos.z;
        }
        EventManager.post(e);
    }

    /** Mouse button hook; records CPS clicks outside GUIs. */
    public static void onMouseClick(int button) {
        if (MinecraftClient.getInstance().currentScreen == null && adapter() != null) {
            if (button == 0) {
                ((LegacyAdapter) adapter()).input().recordLeftClick();
            } else if (button == 1) {
                ((LegacyAdapter) adapter()).input().recordRightClick();
            }
        }
    }

    /**
     * Raw LWJGL2 key hook; translates to GLFW and dispatches.
     *
     * @return false to swallow the key from vanilla handling
     */
    public static boolean onRawKey(int lwjgl2Key, int action) {
        return onKey(KeyTranslator.toGlfw(lwjgl2Key), action);
    }

    /** GLFW key hook (already translated); returns false to swallow. */
    public static boolean onKey(int glfwKey, int glfwAction) {
        EventKeyInput e = EventManager.bus().singletonFor(EventKeyInput.class);
        e.key = glfwKey;
        e.scancode = 0;
        e.action = glfwAction;
        e.modifiers = 0;
        EventManager.post(e);
        if (e.isCancelled()) {
            return false;
        }
        if (glfwAction == 1) {
            ClientBootstrap.get().handleKeyPress(glfwKey);
        }
        return true;
    }

    /** Packet hook; returns false to drop the packet. */
    public static boolean onPacket(Object packet, boolean send) {
        EventPacket e = EventManager.bus().singletonFor(EventPacket.class);
        e.direction = send ? EventPacket.Direction.SEND : EventPacket.Direction.RECEIVE;
        e.packet = packet;
        e.packetName = packet.getClass().getSimpleName();
        e.movementRelated = e.packetName.contains("Position")
                || e.packetName.contains("Movement")
                || e.packetName.contains("Player");
        EventManager.post(e);
        return !e.isCancelled();
    }

    /** Opens the ClickGUI in the 1.8.9 display chain. */
    public static void openScreen(ClickGuiScreen coreScreen) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.submit(() -> client.setScreen(new LegacyGuiWrapper(coreScreen)));
        ClientBootstrap.get().setNativeScreenCloser(() -> client.setScreen(null));
    }
}
