package dev.freebuff.core.setting;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Base class for every module setting.
 *
 * <p>Settings are generic, know how to serialize their value, and expose a
 * visibility predicate so the UI can hide irrelevant controls (e.g. a
 * {@code ColorSetting} behind a "custom color" toggle).</p>
 *
 * @param <T> stored value type
 */
public abstract class Setting<T> {

    private final String name;
    private final String description;

    /** Lazily-evaluated visibility check evaluated by the UI. */
    private Supplier<Boolean> visibility;

    /** Invoked (on the calling thread) whenever the value changes. */
    private Runnable onChanged;

    protected Setting(String name, String description) {
        this.name = Objects.requireNonNull(name, "name");
        this.description = description == null ? "" : description;
    }

    /** @return display name. */
    public String getName() {
        return this.name;
    }

    /** @return tooltip/description shown in the UI. */
    public String getDescription() {
        return this.description;
    }

    /** @return current value. */
    public abstract T get();

    /** Sets the value, clamping/normalizing where appropriate. */
    public abstract void set(T value);

    /**
     * Assigns a raw (already JSON-decoded) value from the config layer.
     * Implementations coerce or ignore mismatched types instead of throwing —
     * a malformed config file must never crash the client.
     */
    public abstract void fromJson(Object raw);

    /** @return the value in a JSON-friendly shape (string, number, boolean, list, map). */
    public abstract Object toJson();

    /** @return true if this setting should currently be shown in the UI. */
    public boolean isVisible() {
        return this.visibility == null || Boolean.TRUE.equals(this.visibility.get());
    }

    /** Makes this setting visible only while {@code condition} holds. */
    public Setting<T> visibility(Supplier<Boolean> condition) {
        this.visibility = condition;
        return this;
    }

    /** Registers a change callback (UI + config reload paths both trigger it). */
    public Setting<T> onChanged(Runnable callback) {
        this.onChanged = callback;
        return this;
    }

    /** Fires the change callback if one is registered. */
    protected void fireChanged() {
        Runnable r = this.onChanged;
        if (r != null) {
            r.run();
        }
    }
}
