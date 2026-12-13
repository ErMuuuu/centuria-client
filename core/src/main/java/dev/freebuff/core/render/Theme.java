package dev.freebuff.core.render;

/**
 * Central design tokens for the Centuria UI. Change values here to reskin
 * the entire client.
 */
public final class Theme {

    /** Panel background base color. */
    public static final int PANEL_BG = 0xF0101014;

    /** Panel background top color for gradient panels. */
    public static final int PANEL_BG_TOP = 0xF0141419;

    /** Panel outline. */
    public static final int PANEL_OUTLINE = 0x28FFFFFF;

    /** Module row background on hover. */
    public static final int ROW_HOVER = 0x18FFFFFF;

    /** Module row enabled accent (left bar). */
    public static final int ENABLED_BAR = 0xFF7C6CFF;

    /** Text primary. */
    public static final int TEXT = 0xFFF2F3F7;

    /** Text secondary/dimmed. */
    public static final int TEXT_DIM = 0xFF9AA0AC;

    /** Slider track background. */
    public static final int SLIDER_TRACK = 0x22FFFFFF;

    /** Slider fill. */
    public static final int SLIDER_FILL = 0xFF7C6CFF;

    /** Slider thumb. */
    public static final int SLIDER_THUMB = 0xFFFFFFFF;

    /** Toggle switch on-color. */
    public static final int SWITCH_ON = 0xFF7C6CFF;

    /** Toggle switch off-color. */
    public static final int SWITCH_OFF = 0x33FFFFFF;

    /** HUD element background. */
    public static final int HUD_BG = 0x90000000;

    /** HUD element accent. */
    public static final int HUD_ACCENT = 0xFF7C6CFF;

    /** Default UI font size in design pixels. */
    public static final float FONT_SIZE = 10.0f;

    /** Small UI font size. */
    public static final float FONT_SMALL = 8.5f;

    /** Standard row height inside panels. */
    public static final float ROW = 16.0f;

    /** Panel corner radius. */
    public static final float RADIUS = 4.0f;

    /** Panel width. */
    public static final float PANEL_W = 130.0f;

    /** Gap between panels. */
    public static final float PANEL_GAP = 8.0f;

    /** Space above panel header. */
    public static final float HEADER_H = 20.0f;

    private Theme() {
    }
}
