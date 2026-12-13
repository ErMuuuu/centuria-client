package dev.freebuff.launcher.ui;

import com.google.gson.JsonObject;
import dev.freebuff.launcher.util.Json;
import javafx.beans.value.ObservableValue;
import javafx.scene.image.Image;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads a mod jar's own artwork and display metadata — fully offline.
 *
 * <p>Fabric mods bundle their icon ({@code fabric.mod.json → icon}) plus a
 * human name and version, so the launcher can show real pictures next to
 * installed mods without any network round trip. Metadata and decoded
 * images are cached per jar (path + size + mtime), so scrolling and
 * re-filtering the list never re-opens the archive.</p>
 */
public final class ModIcons {

    /** Display metadata extracted from {@code fabric.mod.json}. */
    public record Info(String id, String name, String version) {
    }

    private static final Map<String, CompletableFuture<Info>> INFO_CACHE = new ConcurrentHashMap<>();

    private ModIcons() {
    }

    /**
     * Reads metadata for every jar that is not cached yet. Blocking, so call
     * it from a worker thread; afterwards {@link #cachedInfo} — and every
     * name/version lookup built on it — is instant on the FX thread.
     */
    public static void prefetch(List<Path> jars) {
        for (Path jar : jars) {
            String key = key(jar);
            if (!INFO_CACHE.containsKey(key)) {
                INFO_CACHE.put(key, CompletableFuture.completedFuture(readInfo(jar)));
            }
        }
    }

    /** @return cached metadata, or null while the prefetch is still running. */
    public static Info cachedInfo(Path jar) {
        CompletableFuture<Info> future = INFO_CACHE.get(key(jar));
        if (future == null || !future.isDone() || future.isCompletedExceptionally()) {
            return null;
        }
        return future.getNow(null);
    }

    /**
     * @return an observable icon for the jar: its bundled artwork when
     *         present, else a letter tile derived from its name.
     */
    public static ObservableValue<Image> icon(Path jar, int size) {
        String title = displayName(jar);
        Image fallback = Skins.letterAvatarImage(title, size);
        return ModImages.cached("jar:"+key(jar) + ":" + size, () -> {
            byte[] bytes = readIcon(jar);
            if (bytes == null) {
                return null;
            }
            return ModImages.decode(bytes,Math.min(128,Math.max(16,size*2)));
        }, fallback);
    }

    /** @return a friendly mod name (metadata name → file name). */
    public static String displayName(Path jar) {
        Info info = cachedInfo(jar);
        if (info != null && info.name() != null && !info.name().isBlank()) {
            return info.name();
        }
        String file = jar.getFileName().toString();
        return file.toLowerCase().endsWith(".jar")
                ? file.substring(0, file.length() - 4) : file;
    }

    /** @return the mod's declared version, or "" when unknown. */
    public static String version(Path jar) {
        Info info = cachedInfo(jar);
        return info == null || info.version() == null ? "" : info.version();
    }

    // ------------------------------------------------------------------
    // Jar reading (background threads)
    // ------------------------------------------------------------------

    private static Info readInfo(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            JsonObject meta = fabricMeta(zip);
            if (meta == null) {
                return new Info("", "", "");
            }
            return new Info(str(meta, "id"), str(meta, "name"), str(meta, "version"));
        } catch (Exception e) {
            return new Info("", "", "");
        }
    }

    private static byte[] readIcon(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            String entryName = iconEntry(zip);
            if (entryName == null) {
                return null;
            }
            ZipEntry entry = zip.getEntry(entryName);
            if (entry == null || entry.getSize() > 2L * 1024 * 1024) {
                return null;
            }
            try (var in = zip.getInputStream(entry)) {
                byte[] bytes=in.readNBytes(3*1024*1024+1);
                return bytes.length>3*1024*1024?null:bytes;
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** Declared icon path, else the conventional {@code assets/<id>/icon.png}. */
    private static String iconEntry(ZipFile zip) {
        JsonObject meta = fabricMeta(zip);
        if (meta != null) {
            String icon = str(meta, "icon").replace("\\", "/");
            if (!icon.isBlank()) {
                String normalized = icon.startsWith("/") ? icon.substring(1) : icon;
                if (zip.getEntry(normalized) != null) {
                    return normalized;
                }
            }
            String id = str(meta, "id");
            if (!id.isBlank()) {
                for (String candidate : new String[]{
                        "assets/" + id + "/icon.png",
                        "assets/" + id + "/logo.png",
                        "assets/" + id + "/icon.jpg"}) {
                    if (zip.getEntry(candidate) != null) {
                        return candidate;
                    }
                }
            }
        }
        for (String candidate : new String[]{"icon.png", "logo.png", "pack.png"}) {
            if (zip.getEntry(candidate) != null) {
                return candidate;
            }
        }
        return null;
    }

    private static JsonObject fabricMeta(ZipFile zip) {
        ZipEntry entry = zip.getEntry("fabric.mod.json");
        if (entry == null) {
            return null;
        }
        try (var in = zip.getInputStream(entry)) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            var parsed = Json.parse(text);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static String key(Path jar) {
        try {
            return jar.toAbsolutePath() + "|" + Files.size(jar) + "|"
                    + Files.getLastModifiedTime(jar).toMillis();
        } catch (IOException e) {
            return jar.toAbsolutePath().toString();
        }
    }

    private static String str(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull()
                && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : "";
    }
}
