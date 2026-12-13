package dev.freebuff.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.freebuff.core.event.EventManager;
import dev.freebuff.core.event.EventShutdown;
import dev.freebuff.core.event.Subscribe;
import dev.freebuff.core.module.Module;
import dev.freebuff.core.module.ModuleManager;
import dev.freebuff.core.setting.Setting;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/**
 * JSON configuration engine.
 *
 * <p>File layout (pretty-printed for hand editing):</p>
 * <pre>{@code
 * {
 *   "modules": {
 *     "Sprint": { "enabled": true, "bind": 344, "settings": { "Mode": "Legit" } },
 *     "Fullbright": { "enabled": false, "bind": -1, "settings": {} }
 *   },
 *   "hud": { "enabled": true }
 * }
 * }</pre>
 *
 * <p>Durability: saves go to {@code config.json.tmp} first and are then moved
 * onto the real file, so a crash mid-write can never corrupt the config.</p>
 */
public final class ConfigManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final Path tmpFile;
    private long lastLoadedStamp;

    /** @return the shared config manager rooted at {@code file}. */
    public static ConfigManager at(Path file) {
        return new ConfigManager(file);
    }

    private ConfigManager(Path file) {
        this.file = file;
        this.tmpFile = file.resolveSibling(file.getFileName() + ".tmp");
    }

    /** Registers the shutdown auto-save listener. Called once by the bootstrap. */
    public void attachLifecycle() {
        EventManager.register(this);
    }

    // ------------------------------------------------------------------
    // Save
    // ------------------------------------------------------------------

    /** Serializes module state and writes it atomically. */
    public synchronized void save() {
        JsonObject root = new JsonObject();

        JsonObject modules = new JsonObject();
        for (Module m : ModuleManager.get().all()) {
            modules.add(m.configKey(), serializeModule(m));
        }
        root.add("modules", modules);

        try {
            Path parent = this.file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            // Java 8 compatible I/O (no Files.writeString).
            Files.write(this.tmpFile, GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
            Files.move(this.tmpFile, this.file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("[Centuria] failed to save config: " + e);
        }
    }

    private static JsonObject serializeModule(Module m) {
        JsonObject obj = new JsonObject();
        obj.addProperty("enabled", m.isEnabled());
        obj.addProperty("bind", m.getBind());

        JsonObject settings = new JsonObject();
        for (Setting<?> s : m.getSettings()) {
            Object value = s.toJson();
            if (value instanceof Number) {
                settings.addProperty(s.getName(), (Number) value);
            } else if (value instanceof Boolean) {
                settings.addProperty(s.getName(), (Boolean) value);
            } else if (value instanceof String) {
                settings.addProperty(s.getName(), (String) value);
            }
        }
        obj.add("settings", settings);
        return obj;
    }

    // ------------------------------------------------------------------
    // Load
    // ------------------------------------------------------------------

    /**
     * Reads the config and applies it. Unknown modules/settings are skipped,
     * missing entries keep defaults — forward and backward compatible.
     *
     * @return true if a config file existed and was applied
     */
    public synchronized boolean load() {
        if (!Files.exists(this.file)) {
            return false;
        }
        try {
            this.lastLoadedStamp = Files.getLastModifiedTime(this.file).toMillis();
            String text = new String(Files.readAllBytes(this.file), StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            JsonObject modules = root.getAsJsonObject("modules");
            if (modules != null) {
                for (Map.Entry<String, com.google.gson.JsonElement> e : modules.entrySet()) {
                    Module m = ModuleManager.get().byKey(e.getKey());
                    if (m == null) {
                        continue;
                    }
                    deserializeModule(m, e.getValue().getAsJsonObject());
                }
            }
            return true;
        } catch (Exception e) {
            System.err.println("[Centuria] failed to load config: " + e);
            return false;
        }
    }

    private static void deserializeModule(Module m, JsonObject obj) {
        if (obj.has("bind")) {
            m.setBind(obj.get("bind").getAsInt());
        }
        if (obj.has("enabled") && obj.get("enabled").isJsonPrimitive()
                && obj.get("enabled").getAsBoolean() != m.isEnabled()) {
            m.setEnabled(obj.get("enabled").getAsBoolean());
        }
        if (obj.has("settings") && obj.get("settings").isJsonObject()) {
            JsonObject settings = obj.getAsJsonObject("settings");
            for (Setting<?> s : m.getSettings()) {
                if (!settings.has(s.getName())) {
                    continue;
                }
                com.google.gson.JsonElement el = settings.get(s.getName());
                if (!el.isJsonPrimitive()) {
                    continue;
                }
                com.google.gson.JsonPrimitive prim = el.getAsJsonPrimitive();
                // Convert to the Java type each Setting.fromJson expects.
                Object raw;
                if (prim.isBoolean()) {
                    raw = prim.getAsBoolean();
                } else if (prim.isNumber()) {
                    raw = prim.getAsNumber();
                } else {
                    raw = prim.getAsString();
                }
                s.fromJson(raw);
            }
        }
    }

    // ------------------------------------------------------------------
    // Hot reload
    // ------------------------------------------------------------------

    /**
     * Re-applies the config if the file changed on disk since the last load.
     * Call this from a slow tick or a debug keybind — it is cheap when nothing
     * changed (one stat() call).
     */
    public synchronized void hotReloadIfChanged() {
        try {
            if (!Files.exists(this.file)) {
                return;
            }
            long stamp = Files.getLastModifiedTime(this.file).toMillis();
            if (stamp != this.lastLoadedStamp) {
                this.load();
            }
        } catch (IOException ignored) {
            // transient FS state; try again next call
        }
    }

    /** @return the config file path (for the debug HUD). */
    public Path file() {
        return this.file;
    }

    @Subscribe
    public void onShutdown(EventShutdown event) {
        this.save();
    }
}
