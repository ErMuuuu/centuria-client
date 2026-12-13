package dev.freebuff.core.module;

import dev.freebuff.core.event.EventManager;
import dev.freebuff.core.setting.Setting;
import dev.freebuff.core.util.KeyCodes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base class for all client features.
 *
 * <p>Lifecycle contract:</p>
 * <ul>
 *   <li>{@link #onEnable()} / {@link #onDisable()} are invoked on toggle and
 *       must be idempotent.</li>
 *   <li>When {@code autoSubscribe} is true (default), the module's
 *       {@code @Subscribe} methods are registered on the shared event bus when
 *       enabled and removed when disabled — disabled modules cost nothing in
 *       dispatch.</li>
 *   <li>HUD elements extend {@link dev.freebuff.core.hud.HudModule} instead,
 *       which participates in the draggable HUD editor.</li>
 * </ul>
 */
public abstract class Module {

    private final String name;
    private final String description;
    private final Category category;
    private int bind = KeyCodes.NONE;

    private final List<Setting<?>> settings = new ArrayList<>();
    private final List<Setting<?>> settingsView = Collections.unmodifiableList(this.settings);

    private boolean enabled;
    private boolean autoSubscribe;
    private boolean expanded = true; // ClickGUI panel state

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.autoSubscribe = true;
    }

    // ------------------------------------------------------------------
    // Lifecycle hooks (override as needed)
    // ------------------------------------------------------------------

    /** Called after the module is registered at boot (config not loaded yet). */
    protected void onInitialize() {
    }

    /** Called when the module becomes enabled. */
    protected void onEnable() {
    }

    /** Called when the module becomes disabled. */
    protected void onDisable() {
    }

    // ------------------------------------------------------------------
    // Toggle
    // ------------------------------------------------------------------

    public final boolean isEnabled() {
        return this.enabled;
    }

    /** Enables the module (no-op if already enabled). */
    public final void enable() {
        if (this.enabled) {
            return;
        }
        this.enabled = true;
        if (this.autoSubscribe) {
            EventManager.register(this);
        }
        try {
            this.onEnable();
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    /** Disables the module (no-op if already disabled). */
    public final void disable() {
        if (!this.enabled) {
            return;
        }
        this.enabled = false;
        try {
            this.onDisable();
        } catch (Throwable t) {
            t.printStackTrace();
        }
        if (this.autoSubscribe) {
            EventManager.unregister(this);
        }
    }

    /** Flips the enabled state. */
    public final void toggle() {
        if (this.enabled) {
            this.disable();
        } else {
            this.enable();
        }
    }

    /**
     * Sets the enabled state directly. Used by config loading — bypasses
     * user-toggle semantics but still runs the full lifecycle.
     */
    public final void setEnabled(boolean value) {
        if (value) {
            this.enable();
        } else {
            this.disable();
        }
    }

    // ------------------------------------------------------------------
    // Metadata
    // ------------------------------------------------------------------

    public final String getName() {
        return this.name;
    }

    public final String getDescription() {
        return this.description;
    }

    public final Category getCategory() {
        return this.category;
    }

    /** @return GLFW key code bound to this module, or {@link KeyCodes#NONE}. */
    public final int getBind() {
        return this.bind;
    }

    public final void setBind(int code) {
        this.bind = code;
    }

    /** @return true if this module should render in the HUD array list. */
    public boolean isVisibleInArrayList() {
        return true;
    }

    /** @return ClickGUI expanded state. */
    public final boolean isExpanded() {
        return this.expanded;
    }

    public final void setExpanded(boolean expanded) {
        this.expanded = expanded;
    }

    /** @return true if this module auto-subscribes its listeners on enable. */
    public final boolean isAutoSubscribe() {
        return this.autoSubscribe;
    }

    /** Disables auto event registration (for modules managing their own lifecycle). */
    public final void setAutoSubscribe(boolean auto) {
        this.autoSubscribe = auto;
    }

    // ------------------------------------------------------------------
    // Settings
    // ------------------------------------------------------------------

    /** Registers a setting and returns it for inline field assignment. */
    protected final <S extends Setting<?>> S register(S setting) {
        this.settings.add(setting);
        return setting;
    }

    /** @return immutable view of this module's settings, in declaration order. */
    public final List<Setting<?>> getSettings() {
        return this.settingsView;
    }

    /** @return true if the module has settings to render in the GUI. */
    public final boolean hasSettings() {
        return !this.settings.isEmpty();
    }

    // ------------------------------------------------------------------
    // Serialization helpers used by ConfigManager
    // ------------------------------------------------------------------

    /** @return stable JSON key for this module (class simple name by default). */
    public String configKey() {
        return this.getClass().getSimpleName();
    }

    @Override
    public String toString() {
        return this.name + "[" + this.category + ", enabled=" + this.enabled + "]";
    }

}
