package dev.freebuff.launcher.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Json;
import dev.freebuff.launcher.util.Sha1;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Ensures the shared game asset store is complete for a version's
 * {@code assetIndex}: the index file itself plus every object
 * ({@code objects/<first-2-chars-of-sha1>/<sha1>}), downloaded with a small
 * parallel worker pool and SHA-1 verified.
 */
public final class AssetDownloader {

    private static final Logger LOG = LoggerFactory.getLogger(AssetDownloader.class);
    private static final String RESOURCE_BASE = "https://resources.download.minecraft.net/";

    private final LauncherPaths paths;
    private final String resourceBase;

    public AssetDownloader(LauncherPaths paths) {
        this(paths, RESOURCE_BASE);
    }

    AssetDownloader(LauncherPaths paths, String resourceBase) {
        this.paths = paths;
        this.resourceBase = resourceBase;
    }

    /**
     * Ensures all assets for the version exist.
     *
     * @param progress receives (completedCount, totalCount) pairs
     */
    public void ensureAssets(JsonObject versionJson, String mcVersion,
                             java.util.function.BiConsumer<Integer, Integer> progress)
            throws IOException, InterruptedException {
        JsonObject indexMeta = versionJson.getAsJsonObject("assetIndex");
        if (indexMeta == null) {
            return; // very old versions may not declare one
        }
        String indexId = indexMeta.get("id").getAsString();
        if(!indexId.matches("[A-Za-z0-9_.-]{1,100}")||indexId.equals(".")||indexId.equals(".."))throw new IOException("Invalid asset index id");
        Path indexFile = this.paths.assetIndexesDir().resolve(indexId + ".json");
        if (!Files.exists(indexFile)) {
            Http.downloadToFile(indexMeta.get("url").getAsString(), indexFile, null);
        }

        if(indexMeta.has("sha1")&&!indexMeta.get("sha1").getAsString().equalsIgnoreCase(Sha1.of(indexFile))){Files.deleteIfExists(indexFile);throw new IOException("Asset index checksum mismatch; retry launch");}
        JsonObject index = Json.parseFile(indexFile).getAsJsonObject();
        JsonObject objects = index.getAsJsonObject("objects");

        // Collect missing downloads first so progress denominators are exact.
        record Pending(String hash, long size) {
        }
        ConcurrentLinkedQueue<Pending> queue = new ConcurrentLinkedQueue<>();
        java.util.Set<String> uniqueHashes = new java.util.HashSet<>();
        objects.entrySet().forEach(entry -> {
            JsonObject object = entry.getValue().getAsJsonObject();
            String hash = object.get("hash").getAsString();
            if(!hash.matches("[a-f0-9]{40}"))throw new IllegalArgumentException("Invalid asset hash");
            // Multiple logical asset names can refer to the same physical file.
            // One worker per hash prevents concurrent writes to the same .part.
            if (!uniqueHashes.add(hash)) return;
            Path target = this.paths.assetObjectsDir()
                    .resolve(hash.substring(0, 2)).resolve(hash);
            if (!Files.exists(target)) {
                queue.add(new Pending(hash, object.has("size") ? object.get("size").getAsLong() : 0));
            }
        });

        int total = uniqueHashes.size();
        AtomicInteger done = new AtomicInteger(total - queue.size());
        progress.accept(done.get(), total);

        if (queue.isEmpty()) {
            materializeLegacy(index,indexId);return;
        }

        ExecutorService pool = Executors.newFixedThreadPool(Math.min(8, Runtime.getRuntime().availableProcessors()));
        try {
            AtomicInteger failures = new AtomicInteger();
            ConcurrentLinkedQueue<Future<?>> futures = new ConcurrentLinkedQueue<>();
            while (!queue.isEmpty()) {
                Pending pending = queue.poll();
                if (pending == null) {
                    break;
                }
                futures.add(pool.submit(() -> {
                    try {
                        String hash = pending.hash();
                        Path target = this.paths.assetObjectsDir()
                                .resolve(hash.substring(0, 2)).resolve(hash);
                        Http.downloadToFile(resourceBase + hash.substring(0, 2) + "/" + hash, target, null);
                        if (!hash.equalsIgnoreCase(Sha1.of(target))) {
                            Files.deleteIfExists(target);
                            throw new IOException("Asset hash mismatch: " + hash);
                        }
                        int finished = done.incrementAndGet();
                        progress.accept(finished, total);
                    } catch (Exception e) {
                        failures.incrementAndGet();
                        LOG.warn("Asset download failed: {}", e.toString());
                    }
                }));
            }
            for (Future<?> future : futures) {
                future.get();
            }
            if (failures.get() > 0) {
                throw new IOException(failures.get() + " asset(s) failed to download; retry the launch.");
            }
        } catch (java.util.concurrent.ExecutionException e) {
            throw new IOException("Asset download interrupted", e.getCause());
        } finally {
            pool.shutdown();
        }
        materializeLegacy(index,indexId);
    }

    private void materializeLegacy(JsonObject index,String id)throws IOException{
        if(!id.equals("pre-1.6")&&(!index.has("virtual")||!index.get("virtual").getAsBoolean()))return;
        Path root=paths.assetsDir().resolve("virtual").resolve(id).toAbsolutePath().normalize();
        for(var e:index.getAsJsonObject("objects").entrySet()){
            if(e.getKey().contains("\\")||e.getKey().contains(":"))throw new IOException("Invalid legacy asset path");Path target=root.resolve(e.getKey()).normalize();if(!target.startsWith(root)||target.equals(root))throw new IOException("Invalid legacy asset path");
            for(Path p=target;p!=null;p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("Symlink in legacy assets");
            String hash=e.getValue().getAsJsonObject().get("hash").getAsString();Path source=paths.assetObjectsDir().resolve(hash.substring(0,2)).resolve(hash);Files.createDirectories(target.getParent());
            if(!Files.isRegularFile(target)||Files.mismatch(source,target)!=-1)Files.copy(source,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** @return the JVM arg value for the assets index, e.g. "8" or "17". */
    public static String assetIndexId(JsonObject versionJson) {
        JsonObject indexMeta = versionJson.getAsJsonObject("assetIndex");
        return indexMeta != null && indexMeta.has("id") ? indexMeta.get("id").getAsString() : "legacy";
    }

    /** @return assets root argument value ({@code --assetsDir}). */
    public Path assetsDir() {
        return this.paths.assetsDir();
    }
}
