package dev.freebuff.core.version;

import dev.freebuff.core.render.RootCanvas;
import dev.freebuff.core.render.item.ItemOps;

/**
 * The only seam between the version-agnostic core and Minecraft itself.
 *
 * <p>Adapter subprojects ({@code fabric-1.21.1}, {@code fabric-1.8.9}) provide
 * an implementation backed by their own mappings and mixins. Core code never
 * references a Minecraft class directly — it goes through here or through the
 * {@link dev.freebuff.core.event} events published by the adapter.</p>
 */
public interface MinecraftAdapter {

    /** @return which target this adapter is built for. */
    FreebuffVersion version();

    /** @return game version string as reported by the running client. */
    String gameVersion();

    /** @return current client-side FPS (uses vanilla tracker via mixin hook). */
    int fps();

    /** @return current left-clicks-per-second, sampled by the input hook. */
    int cpsLeft();

    /** @return current right-clicks-per-second, sampled by the input hook. */
    int cpsRight();

    /** @return server address of the current connection, or "Singleplayer"/"—". */
    String serverAddress();

    /** Send a chat message or run a command (client-side authority). */
    void sendChat(String message);

    /**
     * Adjust brightness in a safe, restore-able way.
     *
     * @param gamma 0.0..1.0 (mapped by the adapter to game settings or the
     *              lightmap override mixin)
     */
    void setGamma(float gamma);

    /** @return current gamma value in the 0.0..1.0 domain. */
    float gamma();

    /** Forces the local player's sprint state (packets handled by the adapter). */
    void setSprinting(boolean sprinting);

    /** @return true while any GUI screen is open (chat, inventory, ClickGUI...). */
    boolean isScreenOpen();

    /** @return current forward movement input in [-1, 1]. */
    float inputForward();

    /** @return current strafe movement input in [-1, 1]. */
    float inputStrafe();

    /** @return true while the sneak key is held. */
    boolean isSneaking();

    /** @return true while the jump key is held. */
    boolean isJumping();

    /** @return true if the local player collided horizontally this tick. */
    boolean isCollidedHorizontally();

    /** @return true if the local player has the blindness effect. */
    boolean isBlind();

    /** @return current food level (20 = full hunger bar). */
    int food();

    /** @return directory where the Centuria config tree lives (created on demand). */
    java.nio.file.Path configDirectory();

    /** @return scaled window width in GUI pixels. */
    int windowWidth();

    /** @return scaled window height in GUI pixels. */
    int windowHeight();

    /** @return current GUI scale factor chosen by vanilla's scale logic. */
    int guiScale();

    /** @return item/hud rendering helper bound to this version's draw stack. */
    ItemOps items();

    /** @return the canvas factory bound to this version's GL pipeline. */
    RootCanvas canvas();
}
