package dev.freebuff.core.setting;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A dropdown setting: exactly one of a fixed set of string modes.
 */
public final class ModeSetting extends Setting<String> {

    private final List<String> modes;
    private int index;

    public ModeSetting(String name, String[] modes, String defaultMode) {
        this(name, "", modes, defaultMode);
    }

    public ModeSetting(String name, String description, String[] modes, String defaultMode) {
        super(name, description);
        if (modes == null || modes.length == 0) {
            throw new IllegalArgumentException("ModeSetting needs at least one mode");
        }
        this.modes = Collections.unmodifiableList(Arrays.asList(modes));
        this.index = indexOf(defaultMode);
    }

    private int indexOf(String mode) {
        for (int i = 0; i < this.modes.size(); i++) {
            if (this.modes.get(i).equalsIgnoreCase(mode)) {
                return i;
            }
        }
        return 0;
    }

    @Override
    public String get() {
        return this.modes.get(this.index);
    }

    @Override
    public void set(String mode) {
        int i = indexOf(mode);
        if (i != this.index) {
            this.index = i;
            this.fireChanged();
        }
    }

    /** Cycle to the next mode (used by bind-clicks and config UIs). */
    public void cycle() {
        this.index = (this.index + 1) % this.modes.size();
        this.fireChanged();
    }

    /** @return true if {@code mode} is the currently active mode (case-insensitive). */
    public boolean is(String mode) {
        return this.get().equalsIgnoreCase(mode);
    }

    /** @return the immutable mode list. */
    public List<String> getModes() {
        return this.modes;
    }

    /** @return index of the active mode. */
    public int getIndex() {
        return this.index;
    }

    @Override
    public void fromJson(Object raw) {
        if (raw instanceof String) {
            this.set((String) raw);
        }
    }

    @Override
    public Object toJson() {
        return this.get();
    }
}
