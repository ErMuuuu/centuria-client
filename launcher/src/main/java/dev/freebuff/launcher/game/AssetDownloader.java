package dev.freebuff.launcher.game;

import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Http;
import dev.freebuff.launcher.util.Json;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Bounded asset workers; all existing and downloaded objects are verified before use. */
public final class AssetDownloader {
    private static final String RESOURCE_BASE = "https://resources.download.minecraft.net/";
    private static final long MAX_INDEX_BYTES = 16L * 1024 * 1024;
    private static final long MAX_OBJECT_BYTES = 4L * 1024 * 1024 * 1024;
    private static final int MAX_OBJECTS = 100000;
    private static final java.util.regex.Pattern HASH = java.util.regex.Pattern.compile("[a-fA-F0-9]{40}");
    private final LauncherPaths paths;
    private final String resourceBase;
    private final FileVerificationCache verification = new FileVerificationCache(32768);
    private record ObjectFile(String hash,long size) { }
    public AssetDownloader(LauncherPaths paths) { this(paths,RESOURCE_BASE); }
    AssetDownloader(LauncherPaths paths,String resourceBase) { this.paths=paths;this.resourceBase=resourceBase; }

    /** Shared by game preparation and the launcher panorama loader. Does not download game objects. */
    public JsonObject ensureIndex(JsonObject versionJson) throws IOException,InterruptedException {
        JsonObject meta=versionJson.getAsJsonObject("assetIndex");
        if(meta==null)return null;
        try {
            String id=meta.get("id").getAsString();validateIndexId(id);
            Path file=paths.assetIndexesDir().resolve(id+".json");
            long size=meta.has("size")?meta.get("size").getAsLong():-1;
            if(size< -1||size>MAX_INDEX_BYTES)throw new IOException("Invalid asset index size");
            if(meta.has("sha1")){
                String sha1=meta.get("sha1").getAsString();
                if(!HASH.matcher(sha1).matches())throw new IOException("Invalid asset index hash");
                if(!verification.matches(file,"SHA-1",sha1,size))
                    verification.downloadSha1(meta.get("url").getAsString(),file,sha1,size,null,MAX_INDEX_BYTES);
            }else if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)){
                Http.downloadToFile(meta.get("url").getAsString(),file,null,MAX_INDEX_BYTES);
            }
            if(Files.size(file)>MAX_INDEX_BYTES)throw new IOException("Asset index exceeds byte limit");
            JsonObject index=Json.parseFile(file).getAsJsonObject();
            if(!index.has("objects")||!index.get("objects").isJsonObject()
                    ||index.getAsJsonObject("objects").size()>MAX_OBJECTS)throw new IOException("Invalid asset index objects");
            return index;
        }catch(RuntimeException invalid){throw new IOException("Invalid asset index metadata");}
    }
    public Path ensureObject(JsonObject descriptor,long byteLimit) throws IOException,InterruptedException {
        if(byteLimit<1||byteLimit>MAX_OBJECT_BYTES)throw new IllegalArgumentException("Invalid asset byte limit");
        return ensureObject(object(descriptor),byteLimit);
    }
    private Path ensureObject(ObjectFile object,long limit) throws IOException,InterruptedException {
        if(object.size()>limit)throw new IOException("Asset exceeds byte limit");
        Path target=paths.assetObjectsDir().resolve(object.hash().substring(0,2)).resolve(object.hash());
        if((Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS)&&Files.size(target)>limit)
                ||!verification.matches(target,"SHA-1",object.hash(),object.size()))
            verification.downloadSha1(resourceBase+object.hash().substring(0,2)+"/"+object.hash(),target,
                    object.hash(),object.size(),null,limit);
        return target;
    }
    private static ObjectFile object(JsonObject descriptor)throws IOException{
        try{
            String hash=descriptor.get("hash").getAsString().toLowerCase(Locale.ROOT);
            long size=descriptor.has("size")?descriptor.get("size").getAsLong():-1;
            if(!HASH.matcher(hash).matches()||size< -1||size>MAX_OBJECT_BYTES)
                throw new IOException("Invalid asset object descriptor");
            return new ObjectFile(hash,size);
        }catch(RuntimeException invalid){throw new IOException("Invalid asset object descriptor");}
    }
    public void ensureAssets(JsonObject versionJson,String mcVersion,
                             java.util.function.BiConsumer<Integer,Integer> progress)
            throws IOException,InterruptedException {
        JsonObject index=ensureIndex(versionJson);if(index==null)return;
        Map<String,ObjectFile> unique=new LinkedHashMap<>();
        for(var entry:index.getAsJsonObject("objects").entrySet()){
            ObjectFile candidate=object(entry.getValue().getAsJsonObject());
            ObjectFile previous=unique.putIfAbsent(candidate.hash(),candidate);
            if(previous!=null&&previous.size()!=candidate.size())throw new IOException("Conflicting asset sizes");
        }
        int total=unique.size();AtomicInteger done=new AtomicInteger();
        var notify=progress==null?(java.util.function.BiConsumer<Integer,Integer>)(a,b)->{}:progress;
        notify.accept(0,total);
        if(total==0){materializeLegacy(index,assetIndexId(versionJson));return;}
        var queue=new ConcurrentLinkedQueue<>(unique.values());
        ExecutorService pool=Executors.newFixedThreadPool(Math.max(1,Math.min(8,
                Math.min(Math.max(1,total),Runtime.getRuntime().availableProcessors()))));
        List<Future<?>> futures=new ArrayList<>();
        int workers=Math.max(1,Math.min(8,Math.min(Math.max(1,total),Runtime.getRuntime().availableProcessors())));
        try{
            // Only one future per worker; a large index cannot create an unbounded executor queue.
            for(int i=0;i<workers;i++)futures.add(pool.submit(()->{
                ObjectFile next;
                while(!Thread.currentThread().isInterrupted()&&(next=queue.poll())!=null){
                    try{ensureObject(next,MAX_OBJECT_BYTES);notify.accept(done.incrementAndGet(),total);}
                    catch(InterruptedException cancelled){Thread.currentThread().interrupt();throw new CompletionException(cancelled);}
                    catch(IOException failed){throw new CompletionException(failed);}
                }
            }));
            for(Future<?> future:futures)future.get();
        }catch(ExecutionException failed){throw new IOException("Asset verification or download failed");}
        finally{
            for(Future<?> future:futures)if(!future.isDone())future.cancel(true);
            pool.shutdownNow();
        }
        if(done.get()!=total)throw new IOException("Asset preparation was interrupted");
        materializeLegacy(index,assetIndexId(versionJson));
    }
    private void materializeLegacy(JsonObject index,String id)throws IOException{
        if(!id.equals("pre-1.6")&&(!index.has("virtual")||!index.get("virtual").getAsBoolean()))return;
        Path root=paths.assetsDir().resolve("virtual").resolve(id).toAbsolutePath().normalize();
        for(var entry:index.getAsJsonObject("objects").entrySet()){
            String name=entry.getKey();
            if(name.contains("\\")||name.contains(":"))throw new IOException("Invalid legacy asset path");
            Path target=root.resolve(name).normalize();
            if(!target.startsWith(root)||target.equals(root))throw new IOException("Invalid legacy asset path");
            for(Path parent=target;parent!=null;parent=parent.getParent())
                if(Files.isSymbolicLink(parent))throw new IOException("Symlink in legacy assets");
            ObjectFile object=object(entry.getValue().getAsJsonObject());
            Path source=paths.assetObjectsDir().resolve(object.hash().substring(0,2)).resolve(object.hash());
            Files.createDirectories(target.getParent());
            if(!Files.isRegularFile(target)||Files.mismatch(source,target)!=-1)
                Files.copy(source,target,StandardCopyOption.REPLACE_EXISTING);
        }
    }
    private static void validateIndexId(String id)throws IOException{
        if(!id.matches("[A-Za-z0-9_.-]{1,100}")||id.equals(".")||id.equals(".."))
            throw new IOException("Invalid asset index id");
    }
    public static String assetIndexId(JsonObject versionJson){
        JsonObject meta=versionJson.getAsJsonObject("assetIndex");
        String id=meta!=null&&meta.has("id")?meta.get("id").getAsString():"legacy";
        try{validateIndexId(id);}catch(IOException invalid){throw new IllegalArgumentException("Invalid asset index id");}
        return id;
    }
    public Path assetsDir(){return paths.assetsDir();}
}
