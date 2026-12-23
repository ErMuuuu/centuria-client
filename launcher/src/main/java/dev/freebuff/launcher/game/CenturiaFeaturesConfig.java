package dev.freebuff.launcher.game;

import com.google.gson.JsonObject;
import dev.freebuff.launcher.util.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads/writes {@code <modpack>/config/centuriafeatures.json} — the exact file
 * Centuria's in-game mod ({@code centuriafeatures.jar}) uses for its toggle state.
 * The launcher Features tab and the in-game ESC menu therefore share one
 * source of truth: a toggle from either side is visible to the other on
 * the next launch (or next open of the in-game screen).
 */
public final class CenturiaFeaturesConfig {

    /** Ids mirror {@code FeatureState.Toggles} in the mod. */
    public static final java.util.Set<String> TOGGLE_IDS =
            java.util.Set.of("freelook", "zoom", "togglesprint", "togglesneak",
                    "fullbright", "nightvision", "nohurtcam");

    private CenturiaFeaturesConfig() {
    }

    /** @return the current value of {@code id} in {@code packDir}/config. */
    public static boolean read(Path packDir, String id) {
        Path file = file(packDir);
        if (!Files.exists(file)) {
            return false;
        }
        try {
            JsonObject json = Json.parse(Files.readString(file)).getAsJsonObject();
            return json.has(id) && json.get(id).getAsBoolean();
        } catch (Exception e) {
            return false; // missing/corrupt = off
        }
    }

    /** One read for a complete UI snapshot; never called on the FX thread by FeaturesView. */
    public static java.util.Map<String,Boolean> readAll(Path packDir){
        java.util.Map<String,Boolean> values=new java.util.HashMap<>();
        try{
            Path file=file(packDir);if(!Files.isRegularFile(file))return java.util.Map.of();
            JsonObject json=Json.parse(Files.readString(file)).getAsJsonObject();
            for(var entry:json.entrySet())try{values.put(entry.getKey(),entry.getValue().getAsBoolean());}catch(RuntimeException malformed){values.put(entry.getKey(),false);}
        }catch(Exception unavailable){}
        return java.util.Map.copyOf(values);
    }

    /** Writes {@code value} for {@code id}, creating the file when needed. */
    public static synchronized void write(Path packDir, String id, boolean value) throws IOException {
        if (!TOGGLE_IDS.contains(id)) throw new IOException("Unknown built-in feature");
        Path file = file(packDir);
        dev.freebuff.centuria.config.SettingsBackups.snapshot(file);
        JsonObject json = new JsonObject();
        if (Files.exists(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            try { json = Json.parse(Files.readString(file)).getAsJsonObject(); }
            catch (RuntimeException invalid) { throw new IOException("Invalid feature settings", invalid); }
        }
        json.addProperty(id, value);
        // Runtime and launcher accept both aliases; update them together.
        if (id.equals("togglesprint")) json.addProperty("toggleSprint", value);
        if (id.equals("togglesneak")) json.addProperty("toggleSneak", value);
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "centuria-flags-", ".tmp");
        try {
            Files.writeString(temp, Json.gson().toJson(json));
            try { Files.move(temp, file, java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
            catch (java.nio.file.AtomicMoveNotSupportedException unsupported) { Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }

    private static Path file(Path packDir) {
        return dev.freebuff.centuria.config.FeatureFiles.resolve(packDir.resolve("config"));
    }
}
