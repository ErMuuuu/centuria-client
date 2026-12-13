package dev.freebuff.modern;

import dev.freebuff.core.ClientBootstrap;
import dev.freebuff.core.event.EventKeyInput;
import dev.freebuff.core.event.EventManager;
import dev.freebuff.core.event.EventPacket;
import dev.freebuff.core.event.EventRender2D;
import dev.freebuff.core.event.EventRender3D;
import dev.freebuff.core.event.EventTick;
import dev.freebuff.core.event.EventWorldLoad;
import dev.freebuff.core.ui.ClickGuiScreen;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.modern.adapter.ModernAdapter;
import dev.freebuff.modern.ui.ModernGuiWrapper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/**
 * Static bridge the mixins call into. Kept separate from the Activator so
 * mixin classes never depend on the entrypoint instance.
 */
public final class ModernHooks {

    private static MinecraftAdapter adapter;
    private static Screen wrappedScreen;

    private ModernHooks() {
    }

    /** Wire-up called from the entrypoint. */
    public static void init(MinecraftAdapter adapter) {
        ModernHooks.adapter = adapter;
    }

    // -- published by MinecraftClientMixin --------------------------------

    /** First safe point after the client window exists. */
    public static void onStartupComplete() {
        // The core was already started in the entrypoint; this is the point
        // where rendering is guaranteed valid. Reserved for future use.
    }

    /** Client tick start — EventTick + world lifecycle detection. */
    public static void onTick(MinecraftClient client) {
        dev.freebuff.core.discord.DiscordRPC.get().setInGame(client.world != null);
        EventManager.post(EventTick.class);
        boolean inWorld = client.world != null;
        if (inWorld != wasInWorld) {
            wasInWorld = inWorld;
            EventWorldLoad worldEvent = EventManager.bus().singletonFor(EventWorldLoad.class);
            worldEvent.loaded = inWorld;
            EventManager.post(worldEvent);
        }
    }

    private static boolean wasInWorld;

    // -- published by InGameHudMixin ---------------------------------------

    /** HUD render hook (after vanilla HUD). Frame delta set by the HUD mixin. */
    public static void onHudRender(float frameDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        EventRender2D e = EventManager.bus().singletonFor(EventRender2D.class);
        e.width = client.getWindow().getScaledWidth();
        e.height = client.getWindow().getScaledHeight();
        e.frameDelta = frameDelta;
        EventManager.post(e);
    }

    // -- published by WorldRendererMixin ------------------------------------

    /** World render hook with camera transform state. */
    public static void onRender3D(double cameraX, double cameraY, double cameraZ, float tickDelta) {
        EventRender3D e = EventManager.bus().singletonFor(EventRender3D.class);
        e.cameraX = cameraX;
        e.cameraY = cameraY;
        e.cameraZ = cameraZ;
        e.partialTicks = tickDelta;
        EventManager.post(e);
    }

    // -- published by MouseMixin ----------------------------------------------

    /** Records clicks for the CPS HUD. */
    public static void onMouseClick(int button) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen != null) {
            return; // GUI clicks are not combat clicks
        }
        if (button == 0) {
            input().recordLeftClick();
        } else if (button == 1) {
            input().recordRightClick();
        }
    }

    /** @return the CPS/jump input tracker owned by the adapter. */
    private static dev.freebuff.modern.input.InputState input() {
        return ((ModernAdapter) adapter()).input();
    }

    /** @return the installed adapter (null-safe for early mixin calls). */
    public static MinecraftAdapter adapter() {
        return ModernHooks.adapter;
    }

    // -- published by KeyboardMixin -------------------------------------------

    /** GLFW key callback interception. */
    public static boolean onKey(long window, int key, int scancode, int action, int modifiers) {
        EventKeyInput e = EventManager.bus().singletonFor(EventKeyInput.class);
        e.key = key;
        e.scancode = scancode;
        e.action = action;
        e.modifiers = modifiers;
        EventManager.post(e);

        if (e.isCancelled()) {
            return false; // swallow — vanilla never sees it
        }
        if (action == 1) {
            ClientBootstrap.get().handleKeyPress(key);
        }
        return true;
    }

    // -- published by ClientConnectionMixin ------------------------------------

    /** Packet flow interception. @return false to drop the packet. */
    public static boolean onPacket(Object packet, boolean send) {
        EventPacket e = EventManager.bus().singletonFor(EventPacket.class);
        e.direction = send ? EventPacket.Direction.SEND : EventPacket.Direction.RECEIVE;
        e.packet = packet;
        e.packetName = packet.getClass().getSimpleName();
        e.movementRelated = e.packetName.contains("Player")
                || e.packetName.contains("Position")
                || e.packetName.contains("Movement");
        EventManager.post(e);
        return !e.isCancelled();
    }

    /** Observe-only packet notice (no cancellation semantics). */
    public static void observePacket(Object packet, boolean send) {
        // Reserved for analytics; cancellation is only honored on the public
        // send() / channelRead0() paths.
    }

    // -- ClickGUI plumbing ------------------------------------------------------

    /** Opens the Centuria ClickGUI (called from ClientBootstrap's opener hook). */
    public static void openScreen(ClickGuiScreen coreScreen) {
        MinecraftClient client = MinecraftClient.getInstance();
        ModernGuiWrapper wrapper = new ModernGuiWrapper(coreScreen);
        ModernHooks.wrappedScreen = wrapper;
        ClientBootstrap.get().setNativeScreenCloser(() -> client.setScreen(null));
        client.send(() -> client.setScreen(wrapper));
    }

    /** @return the wrapper if the current screen is Centuria's, else null. */
    public static Screen currentWrapper() {
        return ModernHooks.wrappedScreen;
    }

    /** Clears the wrapper reference when the screen closes. */
    public static void clearWrapper(Screen screen) {
        if (ModernHooks.wrappedScreen == screen) {
            ModernHooks.wrappedScreen = null;
        }
    }
}
