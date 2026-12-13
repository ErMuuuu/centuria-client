package dev.freebuff.centuria;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shared feature state. The launcher's Features tab and this mod's in-game
 * screen both read/write the same file — {@code <gamedir>/config/
 * centuriafeatures.json} — so a toggle from either side is visible to the other
 * on the next launch / next open of the screen.
 */
public final class FeatureState {

    /** Toggles persisted to disk (public fields for Gson). */
    public static class Toggles {
        public boolean fullbright;
        public boolean nightvision;
        public boolean nohurtcam;
        public boolean zoom;
        public boolean freelook;
        public boolean toggleSprint;
        public boolean toggleSneak;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Toggles CURRENT = new Toggles();

    private FeatureState() {
    }

    public static Toggles get() {
        return CURRENT;
    }

    public static boolean fullbright() {
        return CURRENT.fullbright;
    }

    public static boolean nightvision() {
        return CURRENT.nightvision;
    }

    public static boolean nohurtcam() {
        return CURRENT.nohurtcam;
    }

    public static boolean zoom() {
        return CURRENT.zoom;
    }

    public static boolean freelook() {
        return CURRENT.freelook;
    }

    public static boolean toggleSprint() {
        return CURRENT.toggleSprint;
    }

    public static boolean toggleSneak() {
        return CURRENT.toggleSneak;
    }

    private static Path file() {
        return dev.freebuff.centuria.config.FeatureFiles.resolve(FabricLoader.getInstance().getConfigDir());
    }

    /** Loads toggles from disk; missing file = all off. */
    public static void load() {
        Path path = file();
        if (Files.exists(path)) {
            try {
                Toggles read = GSON.fromJson(Files.readString(path), Toggles.class);
                if (read != null) {
                    CURRENT.fullbright = read.fullbright;
                    CURRENT.nightvision = read.nightvision;
                    CURRENT.nohurtcam = read.nohurtcam;
                    CURRENT.zoom = read.zoom;
                    CURRENT.freelook = read.freelook;
                    CURRENT.toggleSprint = read.toggleSprint;
                    CURRENT.toggleSneak = read.toggleSneak;
                }
            } catch (Exception ignored) {
                // Corrupt file: defaults (all off) keep the game playable.
            }
        }
    }

    /** Persists the current toggles (best-effort). */
    public static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(CURRENT));
        } catch (IOException ignored) {
            // Read-only game dir: toggles stay session-local.
        }
    }
}
