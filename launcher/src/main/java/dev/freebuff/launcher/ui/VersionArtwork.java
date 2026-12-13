package dev.freebuff.launcher.ui;

import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.game.VersionManifest;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Json;
import dev.freebuff.launcher.util.Sha1;
import javafx.scene.image.Image;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;

/** Loads the selected version's own title panorama on an image worker. */
public final class VersionArtwork {
    private static final String PANORAMA = "minecraft/textures/gui/title/background/panorama_0.png";
    private VersionArtwork() { }

    public static Image load(LauncherPaths paths, String version) {
        try {
            // Read installed metadata first, so installed versions also work offline.
            JsonObject metadata = Files.isRegularFile(paths.versionJson(version))
                    ? Json.parseFile(paths.versionJson(version)).getAsJsonObject()
                    : new VersionManifest(paths).versionJson(version);
            JsonObject indexMeta = metadata.getAsJsonObject("assetIndex");
            if (indexMeta != null) {
                Path indexFile = paths.assetIndexesDir().resolve(indexMeta.get("id").getAsString() + ".json");
                if (!Files.isRegularFile(indexFile)) {
                    Http.downloadToFile(indexMeta.get("url").getAsString(), indexFile, null);
                }
                JsonObject objects = Json.parseFile(indexFile).getAsJsonObject().getAsJsonObject("objects");
                if (objects.has(PANORAMA)) {
                    String hash = objects.getAsJsonObject(PANORAMA).get("hash").getAsString();
                    Path file = paths.assetObjectsDir().resolve(hash.substring(0, 2)).resolve(hash);
                    boolean verified=Files.isRegularFile(file)&&hash.equalsIgnoreCase(Sha1.of(file));
                    if (!verified) {
                        Http.downloadToFile("https://resources.download.minecraft.net/"
                                + hash.substring(0, 2) + "/" + hash, file, null);
                        verified=hash.equalsIgnoreCase(Sha1.of(file));
                    }
                    if (verified) {
                        Image image = new Image(file.toUri().toString(), false);
                        if (!image.isError() && image.getWidth() > 1) { return image; }
                    }
                }
            }
            // Older releases store the panorama directly in the client jar.
            if (Files.isRegularFile(paths.versionJar(version))) {
                try (ZipFile jar = new ZipFile(paths.versionJar(version).toFile())) {
                    var entry = jar.getEntry("assets/" + PANORAMA);
                    if (entry != null) {
                        try (var stream = jar.getInputStream(entry)) {
                            Image image = new Image(stream);
                            if (!image.isError() && image.getWidth() > 1) { return image; }
                        }
                    }
                }
            }
        } catch (Exception unavailable) {
            if (unavailable instanceof InterruptedException) { Thread.currentThread().interrupt(); }
            org.slf4j.LoggerFactory.getLogger(VersionArtwork.class)
                    .debug("Panorama unavailable for {}: {}", version, unavailable.toString());
        }
        return null;
    }
}
