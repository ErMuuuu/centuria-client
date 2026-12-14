package dev.freebuff.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Os;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Resolves the {@code libraries} array of a Mojang version JSON: applies
 * per-library OS/arch {@code rules}, downloads missing artifacts (SHA-1
 * verified when the metadata provides a hash) and extracts {@code natives}
 * classifiers for the current platform.
 */
public final class LibraryResolver {

    private static final Logger LOG = LoggerFactory.getLogger(LibraryResolver.class);

    private final LauncherPaths paths;
    private final Os os = Os.current();
    private final FileVerificationCache verification = new FileVerificationCache();

    public LibraryResolver(LauncherPaths paths) {
        this.paths = paths;
    }

    /**
     * Ensures every applicable library exists locally.
     *
     * @return the classpath entries (absolute paths), in version-json order
     */
    public List<Path> resolve(JsonObject versionJson, String mcVersion)
            throws IOException, InterruptedException {
        JsonArray libraries = versionJson.getAsJsonArray("libraries");
        List<Path> classpath = new ArrayList<>();
        try (var nativeBatch = NativeLibraryCache.begin(this.paths.nativesDir(mcVersion))) {
        for (JsonElement element : libraries) {
            JsonObject library = element.getAsJsonObject();

            if (!rulesAllow(library)) {
                continue;
            }

            // --- main artifact ------------------------------------------
            JsonObject downloads = library.getAsJsonObject("downloads");
            if (downloads != null && downloads.has("artifact")) {
                Path file = ensureArtifact(downloads.getAsJsonObject("artifact"));
                if (file != null) {
                    classpath.add(file);
                    if(library.has("name")&&library.get("name").getAsString().contains("natives-"))extract(file,this.paths.nativesDir(mcVersion));
                }
            }

            // --- natives classifiers (LWJGL 2 era) ----------------------
            extractNativesIfPresent(library, downloads, mcVersion);
        }
        nativeBatch.commit();
        return classpath;
        }
    }

    // ------------------------------------------------------------------
    // Rules engine
    // ------------------------------------------------------------------

    /**
     * @return true when the library's {@code rules} allow it on this OS/arch
     *         (no rules = always allowed). Rules are evaluated in order; the
     *         last matching rule wins, mirroring the official launcher.
     */
    private boolean rulesAllow(JsonObject library) {
        if (!library.has("rules")) {
            return true;
        }
        boolean allowed = false;
        for (JsonElement element : library.getAsJsonArray("rules")) {
            JsonObject rule = element.getAsJsonObject();
            String action = rule.get("action").getAsString();
            if (ruleHasMatchingOs(rule)) {
                allowed = "allow".equals(action);
            }
        }
        return allowed;
    }

    /** @return true when the rule has no os clause or its os clause matches. */
    private boolean ruleHasMatchingOs(JsonObject rule) {
        if (!rule.has("os")) {
            return true;
        }
        JsonObject osRule = rule.getAsJsonObject("os");
        if (osRule.has("name") && !osRule.get("name").getAsString().equals(this.os.mojangName())) {
            return false;
        }
        if (osRule.has("arch") && !osRule.get("arch").getAsString().equals(this.os.bits())) {
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Natives
    // ------------------------------------------------------------------

    private void extractNativesIfPresent(JsonObject library, JsonObject downloads, String mcVersion)
            throws IOException, InterruptedException {
        if (!library.has("natives") || downloads == null || !downloads.has("classifiers")) {
            return;
        }
        JsonObject classifiers = downloads.getAsJsonObject("classifiers");
        if (!library.getAsJsonObject("natives").has(this.os.mojangName())) return;
        String classifierKey = library.getAsJsonObject("natives")
                .get(this.os.mojangName()).getAsString()
                .replace("${arch}", this.os.bits());
        if (!classifiers.has(classifierKey)) {
            return;
        }
        Path nativeJar = ensureArtifact(classifiers.getAsJsonObject(classifierKey));
        if (nativeJar == null) {
            return;
        }
        Path nativesDir = this.paths.nativesDir(mcVersion);
        extract(nativeJar, nativesDir);
    }

    /** Extracts {@code .dll/.so/.dylib} files (skipping META-INF) from a natives jar. */
    static void extract(Path nativeJar, Path targetDir) throws IOException {
        NativeLibraryCache.extract(nativeJar, targetDir);
    }

    // ------------------------------------------------------------------
    // Artifact download
    // ------------------------------------------------------------------

    /**
     * Downloads an artifact descriptor ({url, path, sha1, size}) into the
     * libraries tree when missing or hash-mismatched.
     *
     * @return the resolved file, or null when the descriptor is malformed
     */
    private Path ensureArtifact(JsonObject artifact) throws IOException, InterruptedException {
        if (!artifact.has("url") || !artifact.has("path")) {
            return null;
        }
        String relative = artifact.get("path").getAsString();
        if(relative.contains("\\")||relative.contains(":")||java.util.Arrays.asList(relative.split("/")).contains(".."))
            throw new IOException("Invalid library artifact path");
        Path root = this.paths.librariesDir().toAbsolutePath().normalize();
        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root) || target.equals(root)) throw new IOException("Invalid library artifact path");
        String expectedSha1 = artifact.has("sha1") ? artifact.get("sha1").getAsString() : "";

        long expectedSize = artifact.has("size") ? artifact.get("size").getAsLong() : -1;
        boolean valid = expectedSha1.isBlank()
                ? Files.isRegularFile(target) && Files.size(target) > 0 && (expectedSize < 0 || Files.size(target) == expectedSize)
                : verification.matches(target, "SHA-1", expectedSha1, expectedSize)
                    && (expectedSize > 0 || Files.size(target) > 0);
        if (valid) return target;
        if (!expectedSha1.isBlank()) {
            verification.downloadSha1(artifact.get("url").getAsString(),target,expectedSha1,expectedSize,
                    null,4L*1024*1024*1024);
        } else {
            Files.createDirectories(target.getParent());
            Path temporary=Files.createTempFile(target.getParent(),".centuria-library-",".tmp");
            try {
                Http.downloadToFile(artifact.get("url").getAsString(),temporary,null,
                        expectedSize>0?Math.min(expectedSize,4L*1024*1024*1024):4L*1024*1024*1024);
                if(Files.size(temporary)==0||(expectedSize>=0&&Files.size(temporary)!=expectedSize))
                    throw new IOException("Library size mismatch");
                try { Files.move(temporary,target,java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
                catch(java.nio.file.AtomicMoveNotSupportedException unsupported){Files.move(temporary,target,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            } finally {Files.deleteIfExists(temporary);}
        }
        return target;
    }
}
