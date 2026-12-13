package dev.freebuff.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Resolves the Fabric loader "installer profile" for a Minecraft version —
 * the same JSON the Fabric installer writes into the vanilla launcher's
 * directory layout. We never shell out to the installer; we merge its
 * metadata ourselves:
 *
 * <pre>
 * GET https://meta.fabricmc.net/v2/versions/loader/&lt;mc&gt;/&lt;loader&gt;/profile/json
 * </pre>
 *
 * <p>The response is a launcher-profile JSON with {@code libraries},
 * {@code mainClass} and {@code inheritsFrom} — merging it over the vanilla
 * version JSON yields a complete Fabric launch descriptor.</p>
 */
public final class FabricResolver {

    /** Result of a resolution: libraries + main class + merged json. */
    public record FabricProfile(List<Path> libraries, String mainClass, JsonObject mergedJson) {
    }

    private final LauncherPaths paths;

    public FabricResolver(LauncherPaths paths) {
        this.paths = paths;
    }

    /**
     * Resolves (and caches) the Fabric profile for a version pair, merging
     * its libraries with the vanilla set.
     */
    public FabricProfile resolve(String mcVersion, String loaderVersion, JsonObject vanillaJson)
            throws IOException, InterruptedException {
        boolean legacy = "1.8.9".equals(mcVersion);
        Path cache = this.paths.versionsDir()
                .resolve(mcVersion + (legacy ? "-legacy-fabric-" : "-fabric-") + loaderVersion + ".json");
        JsonObject fabricJson;
        if (Files.exists(cache)) {
            fabricJson = Json.parseFile(cache).getAsJsonObject();
        } else {
            String url = (legacy ? "https://meta.legacyfabric.net" : "https://meta.fabricmc.net")
                    + "/v2/versions/loader/"
                    + mcVersion + "/" + loaderVersion + "/profile/json";
            fabricJson = Json.parse(Http.getString(url)).getAsJsonObject();
            Json.writeFile(cache, fabricJson);
        }

        // Fabric's profile declares inheritsFrom=vanilla; its libraries are
        // ADDITIONAL to the vanilla set (Knot prepends them to the classpath).
        List<Path> extraLibraries = new ArrayList<>();
        JsonArray libraryArray = fabricJson.getAsJsonArray("libraries");
        for (JsonElement element : libraryArray) {
            JsonObject library = element.getAsJsonObject();
            if (library.has("url") && library.has("name")) {
                if (library.has("natives")) {
                    String os = dev.freebuff.launcher.util.Os.current().mojangName();
                    JsonObject natives = library.getAsJsonObject("natives");
                    if (natives.has(os)) {
                        JsonObject nativeLibrary = library.deepCopy();
                        String classifier = natives.get(os).getAsString()
                                .replace("${arch}", dev.freebuff.launcher.util.Os.current().bits());
                        nativeLibrary.addProperty("name", library.get("name").getAsString() + ":" + classifier);
                        Files.createDirectories(this.paths.nativesDir(mcVersion));
                        LibraryResolver.extract(downloadFabricLibrary(nativeLibrary), this.paths.nativesDir(mcVersion));
                    }
                } else {
                    extraLibraries.add(downloadFabricLibrary(library));
                }
            }
        }
        // Vanilla libs are resolved separately by the caller; mergedJson is
        // kept for argument templating (--username etc. use vanilla args).
        String mainClass = fabricJson.has("mainClass")
                ? fabricJson.get("mainClass").getAsString() : null;

        return new FabricProfile(extraLibraries, mainClass, fabricJson);
    }

    /** Fabric replacements must replace vanilla artifacts, including their inner classes. */
    public static List<Path> mergeLibraries(Path libraryRoot, List<Path> vanilla, List<Path> fabric) {
        java.util.Map<String,Path> merged = new java.util.LinkedHashMap<>();
        for (List<Path> source : List.of(fabric, vanilla)) for (Path file : source) {
            Path absolute = file.toAbsolutePath().normalize();
            Path relative = libraryRoot.toAbsolutePath().normalize().relativize(absolute);
            int count = relative.getNameCount(); String key = absolute.toString();
            if (count >= 4 && !relative.startsWith("..")) {
                String artifact = relative.getName(count-3).toString(), version = relative.getName(count-2).toString();
                String filename = relative.getFileName().toString(), prefix = artifact + "-" + version;
                if (filename.startsWith(prefix)) key = relative.subpath(0,count-2) + ":" + filename.substring(prefix.length());
            }
            merged.putIfAbsent(key, file);
        }
        return new ArrayList<>(merged.values());
    }

    /**
     * Downloads a Fabric-profile library entry ({@code name} in
     * {@code group:artifact:version} form, {@code url} base repository).
     */
    private Path downloadFabricLibrary(JsonObject library) throws IOException, InterruptedException {
        String mavenName = library.get("name").getAsString();
        String baseUrl = library.has("url") ? library.get("url").getAsString()
                : "https://repo1.maven.org/maven2/";
        if (!baseUrl.endsWith("/")) {
            baseUrl = baseUrl + "/";
        }
        String[] parts = mavenName.split(":");
        if (parts.length < 3) {
            throw new IOException("Malformed Fabric library name: " + mavenName);
        }
        String group = parts[0].replace('.', '/');
        String artifact = parts[1];
        String version = parts[2];
        String classifier = parts.length > 3 ? "-" + parts[3] : "";

        String relative = group + "/" + artifact + "/" + version + "/"
                + artifact + "-" + version + classifier + ".jar";
        Path target = this.paths.librariesDir().resolve(relative);

        if (Files.exists(target) && Files.size(target) > 0) {
            return target;
        }
        Http.downloadToFile(baseUrl + relative, target, null);
        return target;
    }
}
