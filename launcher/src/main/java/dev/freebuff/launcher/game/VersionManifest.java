package dev.freebuff.launcher.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Json;
import dev.freebuff.launcher.util.Sha1;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Resolves vanilla Minecraft version metadata from Mojang's
 * {@code version_manifest_v2.json}: the official version JSON (main class,
 * libraries, assets, downloads) for any release or snapshot.
 */
public final class VersionManifest {

    private static final String MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    /** One entry of the manifest. */
    public record VersionEntry(String id, String type, String url, String releaseTime) {
    }

    private final LauncherPaths paths;
    private JsonObject cachedManifest;
    private final FileVerificationCache verification = new FileVerificationCache();

    public VersionManifest(LauncherPaths paths) {
        this.paths = paths;
    }

    /** Downloads the manifest once, then serves it from memory. */
    private void ensureManifest() throws IOException, InterruptedException {
        if (this.cachedManifest != null) {
            return;
        }
        this.cachedManifest = Json.parse(Http.getString(MANIFEST_URL)).getAsJsonObject();
    }

    /** @return all known versions (fetched once, then cached in memory). */
    public synchronized List<VersionEntry> versions() throws IOException, InterruptedException {
        ensureManifest();
        List<VersionEntry> versions = new ArrayList<>();
        for (JsonElement element : this.cachedManifest.getAsJsonArray("versions")) {
            JsonObject entry = element.getAsJsonObject();
            versions.add(new VersionEntry(
                    entry.get("id").getAsString(),
                    entry.get("type").getAsString(),
                    entry.get("url").getAsString(),
                    entry.has("releaseTime") ? entry.get("releaseTime").getAsString() : ""));
        }
        return versions;
    }

    /** @return the id of the latest release (e.g. "1.21.1"). */
    public synchronized String latestRelease() throws IOException, InterruptedException {
        ensureManifest();
        return this.cachedManifest.getAsJsonObject("latest").get("release").getAsString();
    }

    /**
     * Ensures the official version JSON for {@code mcVersion} exists locally
     * (downloaded from the manifest URL) and returns it parsed.
     */
    public synchronized JsonObject versionJson(String mcVersion)
            throws IOException, InterruptedException {
        java.nio.file.Path local = this.paths.versionJson(mcVersion); // validates the path before network work
        ensureManifest();
        JsonObject descriptor = null;
        for (JsonElement element : this.cachedManifest.getAsJsonArray("versions")) {
            JsonObject candidate = element.getAsJsonObject();
            if (candidate.get("id").getAsString().equals(mcVersion)) { descriptor = candidate; break; }
        }
        if (descriptor == null) throw new IOException("Unknown Minecraft version: " + mcVersion);
        if (descriptor.has("sha1")) {
            String expected = descriptor.get("sha1").getAsString();
            if (!expected.matches("(?i)[a-f0-9]{40}")) throw new IOException("Invalid version metadata hash");
            if (!verification.matches(local,"SHA-1",expected,-1))
                verification.downloadSha1(descriptor.get("url").getAsString(),local,expected,-1,null,16L*1024*1024);
        } else if (!java.nio.file.Files.isRegularFile(local,java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            Http.downloadToFile(descriptor.get("url").getAsString(),local,null,16L*1024*1024);
        }
        if (java.nio.file.Files.size(local)>16L*1024*1024) throw new IOException("Version metadata exceeds byte limit");
        try { return Json.parseFile(local).getAsJsonObject(); }
        catch (RuntimeException malformed) { throw new IOException("Invalid version metadata"); }
    }

    /** @return the client jar path, downloading it if missing (SHA-1 verified). */
    public synchronized java.nio.file.Path ensureClientJar(String mcVersion)
            throws IOException, InterruptedException {
        return ensureClientJar(mcVersion,null);
    }
    public synchronized java.nio.file.Path ensureClientJar(String mcVersion,java.util.function.LongConsumer progress)
            throws IOException, InterruptedException {
        JsonObject json = versionJson(mcVersion);
        java.nio.file.Path jar = this.paths.versionJar(mcVersion);
        JsonObject client = json.getAsJsonObject("downloads").getAsJsonObject("client");
        String expected = client.has("sha1") ? client.get("sha1").getAsString() : "";
        long size = client.has("size") ? client.get("size").getAsLong() : -1;
        if (!expected.matches("(?i)[a-f0-9]{40}") || size < -1) throw new IOException("Invalid client integrity metadata");
        if (!verification.matches(jar,"SHA-1",expected,size))
            verification.downloadSha1(client.get("url").getAsString(),jar,expected,size,progress,4L*1024*1024*1024);
        return jar;
    }
}
