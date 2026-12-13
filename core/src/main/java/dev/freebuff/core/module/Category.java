package dev.freebuff.core.module;

/**
 * Top-level module categories. The ClickGUI renders one panel per category in
 * {@link #sortOrder} sequence and tints headers with {@link #accentArgb}.
 */
public enum Category {

    COMBAT("Combat", 0, 0xE0554B),
    MOVEMENT("Movement", 1, 0x4BC1E0),
    RENDER("Render", 2, 0xB04BE0),
    PLAYER("Player", 3, 0x4BE08A),
    WORLD("World", 4, 0xE0B04B),
    MISC("Misc", 5, 0x8A8F98),
    HUD("HUD", 6, 0x4B6FE0);

    /** Display name shown in the GUI. */
    public final String displayName;

    /** Panel ordering in the ClickGUI. */
    public final int sortOrder;

    /** Accent color (0xRRGGBB) used for category headers. */
    public final int accentArgb;

    Category(String displayName, int sortOrder, int accentArgb) {
        this.displayName = displayName;
        this.sortOrder = sortOrder;
        this.accentArgb = accentArgb;
    }
}
