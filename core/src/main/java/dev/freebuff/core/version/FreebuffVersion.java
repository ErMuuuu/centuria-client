package dev.freebuff.core.version;

/**
 * Supported Minecraft targets. Exactly one adapter subproject is loaded at
 * runtime; it reports its identity here so the version-agnostic core can make
 * version-dependent decisions without touching version-specific classes.
 */
public enum FreebuffVersion {

    /** Legacy Fabric 1.8.9 — fixed-function GL pipeline, LWJGL 2. */
    LEGACY_1_8_9("1.8.9"),

    /** Modern Fabric 1.21.1 — LWJGL 3, programmatic pipelines. */
    MODERN_1_21_1("1.21.1");

    private final String friendlyName;

    FreebuffVersion(String friendlyName) {
        this.friendlyName = friendlyName;
    }

    public String getFriendlyName() {
        return this.friendlyName;
    }

    /** @return true if the running game uses the modern (1.13+) render pipeline. */
    public boolean isModernPipeline() {
        return this == MODERN_1_21_1;
    }
}
