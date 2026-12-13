package dev.freebuff.core.setting;

/**
 * A yes/no setting. Serialized as a JSON boolean.
 */
public final class BooleanSetting extends Setting<Boolean> {

    private boolean value;

    public BooleanSetting(String name, boolean defaultValue) {
        this(name, "", defaultValue);
    }

    public BooleanSetting(String name, String description, boolean defaultValue) {
        super(name, description);
        this.value = defaultValue;
    }

    @Override
    public Boolean get() {
        return this.value;
    }

    /** @return primitive fast-path. */
    public boolean isEnabled() {
        return this.value;
    }

    @Override
    public void set(Boolean value) {
        boolean next = Boolean.TRUE.equals(value);
        if (next != this.value) {
            this.value = next;
            this.fireChanged();
        }
    }

    /** Toggle helper used by ClickGUI switches. */
    public void toggle() {
        this.set(!this.value);
    }

    @Override
    public void fromJson(Object raw) {
        if (raw instanceof Boolean) {
            this.set((Boolean) raw);
        } else if (raw instanceof String) {
            this.set(Boolean.parseBoolean((String) raw));
        }
        // Unknown shapes are ignored on purpose.
    }

    @Override
    public Object toJson() {
        return this.value;
    }
}
