package dev.freebuff.core.setting;

import java.util.Locale;

/**
 * A bounded numeric setting with optional stepping, used for sliders.
 *
 * <p>Stored as a {@code double} internally; expose typed views through
 * {@link #intValue()} / {@link #floatValue()}.</p>
 */
public final class NumberSetting extends Setting<Double> {

    private final double minimum;
    private final double maximum;
    private final double step;
    private final int decimals;

    private double value;

    public NumberSetting(String name, double min, double max, double step, double defaultValue) {
        this(name, "", min, max, step, defaultValue);
    }

    public NumberSetting(String name, String description,
                         double min, double max, double step, double defaultValue) {
        super(name, description);
        if (max <= min) {
            throw new IllegalArgumentException("max must be > min");
        }
        this.minimum = min;
        this.maximum = max;
        this.step = step <= 0 ? 0.01 : step;
        this.decimals = computeDecimals(this.step);
        this.value = clamp(defaultValue);
    }

    private static int computeDecimals(double step) {
        String s = new java.math.BigDecimal(Double.toString(step)).stripTrailingZeros().toPlainString();
        int dot = s.indexOf('.');
        return dot < 0 ? 0 : s.length() - dot - 1;
    }

    @Override
    public Double get() {
        return this.value;
    }

    @Override
    public void set(Double newValue) {
        double d = clamp(newValue == null ? this.value : newValue);
        if (d != this.value) {
            this.value = d;
            this.fireChanged();
        }
    }

    public double getDoubleValue() {
        return this.value;
    }

    public int intValue() {
        return (int) Math.round(this.value);
    }

    public float floatValue() {
        return (float) this.value;
    }

    /** @return allowed minimum. */
    public double getMinimum() {
        return this.minimum;
    }

    /** @return allowed maximum. */
    public double getMaximum() {
        return this.maximum;
    }

    /** @return slider step increment. */
    public double getStep() {
        return this.step;
    }

    /** @return number of decimals implied by the step (for display). */
    public int getDecimals() {
        return this.decimals;
    }

    /** @return the value formatted for UI display (never allocates on render thread). */
    public String displayString() {
        return String.format(Locale.ROOT, "%." + this.decimals + "f", this.value);
    }

    /** @return normalized position in [0,1] for slider drawing. */
    public float toSliderFraction() {
        return (float) ((this.value - this.minimum) / (this.maximum - this.minimum));
    }

    /** Sets the value from a normalized slider position in [0,1]. */
    public void fromSliderFraction(float fraction) {
        double raw = this.minimum + (this.maximum - this.minimum) * Math.max(0.0, Math.min(1.0, fraction));
        if (this.step > 0) {
            raw = Math.round(raw / this.step) * this.step;
        }
        this.set(raw);
    }

    private double clamp(double v) {
        return Math.max(this.minimum, Math.min(this.maximum, v));
    }

    @Override
    public void fromJson(Object raw) {
        if (raw instanceof Number) {
            this.set(((Number) raw).doubleValue());
        } else if (raw instanceof String) {
            try {
                this.set(Double.parseDouble((String) raw));
            } catch (NumberFormatException ignored) {
                // keep current value
            }
        }
    }

    @Override
    public Object toJson() {
        return this.value;
    }
}
