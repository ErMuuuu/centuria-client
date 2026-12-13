package dev.freebuff.launcher.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Dynamic version matrix for the whole launcher: every Minecraft version
 * Mojang publishes (legacy 1.8.9 → the latest release/snapshot) plus the
 * live list of Fabric Loader versions. Data is fetched once and cached in
 * memory with a short TTL; on network failure the last good list (or a
 * built-in fallback) is served so modpack creation never hard-fails.
 *
 * <p>All methods block — call from a worker thread.</p>
 */
public final class VersionCatalog {

    private static final Logger LOG = LoggerFactory.getLogger(VersionCatalog.class);

    private static final String MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String FABRIC_LOADERS_URL =
            "https://meta.fabricmc.net/v2/versions/loader";
    private static final long TTL_MS = 10 * 60 * 1000L;

    /** One selectable Minecraft version. */
    public record McVersion(String id, String type, String releaseTime) {

        /** @return true for official releases (not snapshots/old_beta/...). */
        public boolean isRelease() {
            return "release".equals(this.type);
        }
    }

    /** Fabric Loader version (newest first, as the meta API returns them). */
    public record FabricLoader(String version, boolean stable) {
    }

    private static final Object LOCK = new Object();
    private static volatile List<McVersion> cachedVersions;
    private static volatile long versionsFetchedAt;
    private static volatile List<FabricLoader> cachedLoaders;
    private static volatile long loadersFetchedAt;

    private VersionCatalog() {
    }

    /**
     * @return every Minecraft version in Mojang's manifest, newest release
     *         first, snapshots afterwards, then legacy/beta by date.
     */
    public static List<McVersion> minecraftVersions() {
        List<McVersion> cached = cachedVersions;
        if (cached != null && System.currentTimeMillis() - versionsFetchedAt < TTL_MS) {
            return cached;
        }
        synchronized (LOCK) {
            if (cachedVersions != null && System.currentTimeMillis() - versionsFetchedAt < TTL_MS) {
                return cachedVersions;
            }
            try {
                JsonObject manifest = Json.parse(Http.getString(MANIFEST_URL)).getAsJsonObject();
                List<McVersion> versions = new ArrayList<>();
                for (JsonElement element : manifest.getAsJsonArray("versions")) {
                    JsonObject entry = element.getAsJsonObject();
                    versions.add(new McVersion(
                            entry.get("id").getAsString(),
                            entry.get("type").getAsString(),
                            entry.has("releaseTime")
                                    ? entry.get("releaseTime").getAsString() : ""));
                }
                versions.sort(Comparator
                        .comparing((McVersion v) -> v.isRelease() ? 0 : 1)
                        .thenComparing(v -> v.releaseTime(), Comparator.reverseOrder()));
                cachedVersions = List.copyOf(versions);
                versionsFetchedAt = System.currentTimeMillis();
                return cachedVersions;
            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                LOG.warn("Version manifest unavailable, using fallback list: {}", e.toString());
                List<McVersion> fallback = cachedVersions != null ? cachedVersions : fallbackVersions();
                // Negative TTL: do not hammer a failing endpoint on every open.
                versionsFetchedAt = System.currentTimeMillis() - TTL_MS + 60_000L;
                return fallback;
            }
        }
    }

    /** @return the newest stable Fabric Loader versions (newest first). */
    public static List<FabricLoader> fabricLoaders() {
        List<FabricLoader> cached = cachedLoaders;
        if (cached != null && System.currentTimeMillis() - loadersFetchedAt < TTL_MS) {
            return cached;
        }
        synchronized (LOCK) {
            if (cachedLoaders != null && System.currentTimeMillis() - loadersFetchedAt < TTL_MS) {
                return cachedLoaders;
            }
            try {
                JsonArray array = Json.parse(Http.getString(FABRIC_LOADERS_URL)).getAsJsonArray();
                List<FabricLoader> loaders = new ArrayList<>();
                for (JsonElement element : array) {
                    JsonObject loader = element.getAsJsonObject();
                    JsonObject inner = loader.has("loader") && loader.get("loader").isJsonObject()
                            ? loader.getAsJsonObject("loader") : loader;
                    if (!inner.has("version")) {
                        continue;
                    }
                    loaders.add(new FabricLoader(
                            inner.get("version").getAsString(),
                            inner.has("stable") && inner.get("stable").getAsBoolean()));
                }
                if (loaders.isEmpty()) {
                    throw new IOException("Fabric meta returned no loaders");
                }
                cachedLoaders = List.copyOf(loaders);
                loadersFetchedAt = System.currentTimeMillis();
                return cachedLoaders;
            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                LOG.warn("Fabric loader list unavailable, using fallback: {}", e.toString());
                List<FabricLoader> fallback = cachedLoaders != null
                        ? cachedLoaders : List.of(new FabricLoader("0.16.10", true));
                loadersFetchedAt = System.currentTimeMillis() - TTL_MS + 60_000L;
                return fallback;
            }
        }
    }

    /**
     * Offline fallback: the historical releases the launcher officially
     * supports, newest first. Exposed for the UI's instant-first-fill
     * dropdown (the live list replaces it moments later).
     */
    public static List<String> fallbackVersionIds() {
        return List.of(
                "26.3", "26.2", "26.1", "1.21.11", "1.21.10", "1.21.9", "1.21.8", "1.21.5", "1.21.4", "1.21.1", "1.21", "1.20.6", "1.20.4",
                "1.20.1", "1.19.4", "1.19.2", "1.18.2", "1.17.1", "1.16.5",
                "1.15.2", "1.14.4", "1.13.2", "1.12.2", "1.11.2", "1.10.2",
                "1.9.4", "1.8.9", "1.7.10", "1.6.4", "1.5.2", "1.2.5", "b1.7.3");
    }

    private static List<McVersion> fallbackVersions() {
        List<McVersion> versions = new ArrayList<>();
        for (String id : fallbackVersionIds()) {
            versions.add(new McVersion(id, "release", ""));
        }
        return List.copyOf(versions);
    }
}
