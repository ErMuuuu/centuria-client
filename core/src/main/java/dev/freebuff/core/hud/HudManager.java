package dev.freebuff.core.hud;

import dev.freebuff.core.event.EventManager;
import dev.freebuff.core.event.EventTick;
import dev.freebuff.core.event.Subscribe;
import dev.freebuff.core.module.Module;
import dev.freebuff.core.module.ModuleManager;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

/**
 * Coordinates all HUD elements.
 *
 * <p>Rendering itself is decentralized: every {@link HudModule} subscribes to
 * {@code EventRender2D} while enabled (via the Module auto-subscribe
 * lifecycle), so there is exactly one bus dispatch per element per frame and
 * no central fan-out allocation. This manager owns the master visibility
 * toggle, hit-testing and drag coordination for the HUD editor.</p>
 */
public final class HudManager {

    private static HudManager instance;

    /** @return the singleton. */
    public static HudManager get() {
        if (instance == null) {
            instance = new HudManager();
        }
        return instance;
    }

    private boolean hudEnabled = true;
    private HudModule dragTarget;

    private HudManager() {
    }

    /** Called by ClientBootstrap after modules are registered. */
    public void initialize() {
        EventManager.register(this);
    }

    /** @return master visibility toggle (HUD editor modules flip this). */
    public boolean isEnabled() {
        return this.hudEnabled;
    }

    public void setEnabled(boolean value) {
        this.hudEnabled = value;
    }

    @Subscribe
    public void onTick(EventTick event) {
        // Per-tick HUD housekeeping hook (CPS sampling lives in the input hook;
        // elements reset session stats on EventWorldLoad themselves).
    }

    /** Begins dragging the element under the cursor, if any. */
    public boolean beginDrag(float px, float py, MinecraftAdapter mc) {
        HudModule hit = this.elementAt(px, py, mc);
        if (hit != null) {
            hit.startDrag(px, py, mc);
            this.dragTarget = hit;
        }
        return hit != null;
    }

    /** Updates the active drag; call every frame while dragging. */
    public void updateDrag(float px, float py, MinecraftAdapter mc) {
        if (this.dragTarget != null) {
            this.dragTarget.updateDrag(px, py, mc);
        }
    }

    /** Ends the active drag. */
    public void endDrag() {
        if (this.dragTarget != null) {
            this.dragTarget.stopDrag();
            this.dragTarget = null;
        }
    }

    /** @return true while an element is being dragged. */
    public boolean isDragging() {
        return this.dragTarget != null;
    }

    /** @return the HUD element under the given point, if any (first match). */
    public HudModule elementAt(float px, float py, MinecraftAdapter mc) {
        for (Module m : ModuleManager.get().all()) {
            if (m instanceof HudModule && m.isEnabled()) {
                HudModule hud = (HudModule) m;
                if (hud.hitTest(px, py, mc)) {
                    return hud;
                }
            }
        }
        return null;
    }

    /** @return the active drag target, or null. */
    public HudModule dragTarget() {
        return this.dragTarget;
    }

    /** Utility guard used by screens before touching the adapter. */
    public static MinecraftAdapter adapterOrNull() {
        return VersionProvider.isReady() ? VersionProvider.get() : null;
    }
}
