package dev.freebuff.core.setting;

/**
 * ARGB color setting. The value is immutable; mutation happens through
 * {@link #set(Integer)} with a packed 0xAARRGGBB int.
 *
 * <p>Rainbow mode derives the actual rendered color from wall-clock time so
 * the UI can animate without owning animation state.</p>
 */
public final class ColorSetting extends Setting<Integer> {

    private int argb;

    /** When true, {@link #argbValue()} returns a hue-cycling color. */
    public boolean rainbow;

    /** Rainbow cycle speed, seconds per full hue rotation. */
    public float rainbowSpeed = 6.0f;

    public ColorSetting(String name, int argb) {
        this(name, "", argb, false);
    }

    public ColorSetting(String name, String description, int argb, boolean rainbow) {
        super(name, description);
        this.argb = argb;
        this.rainbow = rainbow;
    }

    /** @return current static ARGB (ignores rainbow). */
    public int getStaticArgb() {
        return this.argb;
    }

    /**
     * @return the color to draw with right now — applies rainbow hue cycling
     * when enabled. Safe to call every frame.
     */
    public int argbValue() {
        if (!this.rainbow) {
            return this.argb;
        }
        long ms = System.currentTimeMillis();
        float hue = (ms % (long) (this.rainbowSpeed * 1000f)) / (this.rainbowSpeed * 1000f);
        return hsbToArgb(hue, 0.75f, 1.0f, (this.argb >>> 24) | 0xFF000000);
    }

    /** Sets the static color and disables rainbow. */
    @Override
    public void set(Integer argb) {
        int v = argb == null ? 0xFFFFFFFF : argb;
        if (v != this.argb) {
            this.argb = v;
            this.fireChanged();
        }
    }

    @Override
    public Integer get() {
        return this.argb;
    }

    /** @return packed HSV(=HSB) to ARGB. */
    public static int hsbToArgb(float hue, float saturation, float brightness, int alphaBits) {
        int rgb = java.awt.Color.HSBtoRGB(hue, saturation, brightness) & 0x00FFFFFF;
        return (alphaBits & 0xFF000000) | rgb;
    }

    @Override
    public void fromJson(Object raw) {
        if (raw instanceof Number) {
            this.set(((Number) raw).intValue());
        } else if (raw instanceof String) {
            String s = ((String) raw).trim();
            try {
                this.set((int) Long.parseLong(s.replace("#", ""), 16));
            } catch (NumberFormatException ignored) {
                // keep current value
            }
        }
    }

    @Override
    public Object toJson() {
        return this.argb;
    }
}
