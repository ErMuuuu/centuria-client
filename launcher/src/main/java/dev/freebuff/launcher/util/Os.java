package dev.freebuff.launcher.util;

/** Operating-system detection shared by natives resolution and paths. */
public enum Os {
    WINDOWS,
    MACOS,
    LINUX,
    UNKNOWN;

    public static Os current() {
        String name = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (name.startsWith("windows")) {
            return WINDOWS;
        }
        if (name.contains("mac") || name.contains("darwin")) {
            return MACOS;
        }
        if (name.contains("linux") || name.contains("nix") || name.contains("nux")) {
            return LINUX;
        }
        return UNKNOWN;
    }

    /** @return the Mojang "natives" classifier for the current OS (null = unsupported). */
    public String nativesClassifier() {
        return switch (this) {
            case WINDOWS -> "natives-windows";
            case MACOS -> "natives-macos";
            case LINUX -> "natives-linux";
            default -> null;
        };
    }

    /** @return the Mojang library "rules" os name for the current OS. */
    public String mojangName() {
        return switch (this) {
            case WINDOWS -> "windows";
            case MACOS -> "osx";
            case LINUX -> "linux";
            default -> "unknown";
        };
    }

    /** @return the arch qualifier used in some modern Mojang classifiers (64/32). */
    public String bits() {
        return System.getProperty("os.arch", "").contains("64") ? "64" : "32";
    }
}
