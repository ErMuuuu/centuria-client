package dev.freebuff.launcher.auth;

import com.google.gson.*;
import dev.freebuff.launcher.util.Json;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Disk-backed wardrobe. Retains paths/metadata only, never image bytes or account credentials. */
public final class SkinHistory {
    public static final int MAX_ENTRIES=24;
    public record Entry(String id,String source,String sourceDigest,String label,MinecraftSkinService.Model model,long usedAt) {}
    public record Resolved(SkinFile file,Path path,boolean recovered) {}
    private final Path root;
    private final Set<String> paused=ConcurrentHashMap.newKeySet();
    private final Map<String,Object> locks=new ConcurrentHashMap<>();
    public SkinHistory(Path root){this.root=root.toAbsolutePath().normalize();}
    private String key(String uuid)throws IOException{
        String id=uuid==null?"":uuid.replace("-","").toLowerCase(Locale.ROOT);
        if(!id.matches("[0-9a-f]{32}"))throw new IOException("Invalid wardrobe account");return id;
    }
    private Path directory(String uuid)throws IOException{return root.resolve(key(uuid));}
    private Object lock(String uuid)throws IOException{return locks.computeIfAbsent(key(uuid),k->new Object());}
    private static boolean digestId(String id){return id!=null&&id.matches("[0-9a-f]{64}");}
    private Path backup(String uuid,Entry entry)throws IOException{
        if(!digestId(entry.id()))throw new IOException("Invalid wardrobe entry");return directory(uuid).resolve(entry.id()+".png");
    }
    public Path thumbnailPath(String uuid,Entry entry)throws IOException{
        backup(uuid,entry);return directory(uuid).resolve(entry.id()+"-"+entry.model().api()+"-preview.png");
    }
    public List<Entry> list(String uuid)throws IOException{synchronized(lock(uuid)){return read(uuid);}}
    private List<Entry> read(String uuid)throws IOException{
        Path file=directory(uuid).resolve("index.json");safe(file);
        if(!Files.exists(file))return List.of();if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>128*1024)throw new IOException("Invalid wardrobe index");
        try{
            List<Entry> entries=new ArrayList<>();Set<String> ids=new HashSet<>();
            for(JsonElement element:Json.parseFile(file).getAsJsonArray()){
                if(entries.size()>=MAX_ENTRIES)break;JsonObject e=element.getAsJsonObject();
                String id=e.get("id").getAsString();if(!digestId(id)||!ids.add(id))continue;
                String source=e.has("source")?e.get("source").getAsString():"",raw=e.has("sourceDigest")?e.get("sourceDigest").getAsString():"";
                String label=e.has("label")?e.get("label").getAsString():"";
                if(source.length()>4096||label.length()>255||!raw.isEmpty()&&!digestId(raw))continue;
                entries.add(new Entry(id,source,raw,label,MinecraftSkinService.Model.valueOf(e.get("model").getAsString()),e.get("usedAt").getAsLong()));
            }
            return List.copyOf(entries);
        }catch(RuntimeException invalid){throw new IOException("Invalid wardrobe index",invalid);}
    }
    /** Canonical PNG copy on disk is a recovery fallback if a user moves/deletes the original. */
    public Entry remember(String uuid,SkinFile skin,Path source,MinecraftSkinService.Model model)throws IOException{
        synchronized(lock(uuid)){
            if(skin.legacy())model=MinecraftSkinService.Model.CLASSIC;
            byte[] png=skin.png();String id=hash(png);
            if(paused.contains(key(uuid))||!isRecording())return new Entry(id,"","","",model,System.currentTimeMillis());
            List<Entry> entries=new ArrayList<>(read(uuid));
            Entry previous=entries.stream().filter(e->e.id().equals(id)).findFirst().orElse(null);
            String path=previous==null?"":previous.source(),raw=previous==null?"":previous.sourceDigest(),label=previous==null?"":previous.label();
            if(source!=null&&!source.toAbsolutePath().normalize().startsWith(root))try{
                byte[] bytes=readBytes(source,SkinFile.LIMIT);
                if(hash(SkinFile.decode(bytes).png()).equals(id)){path=source.toAbsolutePath().normalize().toString();raw=hash(bytes);label=source.getFileName().toString();}
            }catch(IOException ignored){/* The validated draft is still recoverable from the disk copy. */}
            Entry entry=new Entry(id,path,raw,label,model,System.currentTimeMillis());
            Path copy=backup(uuid,entry);safe(copy);Files.createDirectories(copy.getParent());
            boolean valid=false;try{valid=hash(readBytes(copy,SkinFile.LIMIT)).equals(id);}catch(IOException ignored){}if(!valid)atomic(copy,png);
            entries.removeIf(e->e.id().equals(id));entries.addFirst(entry);
            List<Entry> removed=entries.size()>MAX_ENTRIES?List.copyOf(entries.subList(MAX_ENTRIES,entries.size())):List.of();
            entries=new ArrayList<>(entries.subList(0,Math.min(MAX_ENTRIES,entries.size())));write(uuid,entries);
            for(Entry old:removed){Files.deleteIfExists(backup(uuid,old));for(var variant:MinecraftSkinService.Model.values())Files.deleteIfExists(thumbnailPath(uuid,new Entry(old.id(),"","","",variant,0)));}
            return entry;
        }
    }
    /** Selection may repair a renamed path; thumbnail loading never scans directories. */
    public Resolved resolve(String uuid,Entry requested,boolean findMoved)throws IOException{
        synchronized(lock(uuid)){
            List<Entry> entries=read(uuid);Entry entry=entries.stream().filter(e->e.id().equals(requested.id())).findFirst().orElseThrow(()->new IOException("Wardrobe entry missing"));
            Path source=null;try{if(!entry.source().isBlank())source=Path.of(entry.source());}catch(InvalidPathException ignored){}
            SkinFile original=matching(source,entry);if(original!=null)return new Resolved(original,source,false);
            if(findMoved&&source!=null&&!entry.sourceDigest().isEmpty()){
                Path moved=findMoved(source,entry,entries);SkinFile skin=matching(moved,entry);
                if(skin!=null){Entry repaired=new Entry(entry.id(),moved.toString(),entry.sourceDigest(),moved.getFileName().toString(),entry.model(),entry.usedAt());entries=new ArrayList<>(entries);entries.set(entries.indexOf(entry),repaired);write(uuid,entries);return new Resolved(skin,moved,true);}
            }
            Path copy=backup(uuid,entry);byte[] bytes=readBytes(copy,SkinFile.LIMIT);
            if(!hash(bytes).equals(entry.id()))throw new IOException("Wardrobe copy changed");
            return new Resolved(SkinFile.decode(bytes),copy,source!=null);
        }
    }
    private static SkinFile matching(Path source,Entry entry){
        if(source==null)return null;try{byte[] bytes=readBytes(source,SkinFile.LIMIT);SkinFile skin=SkinFile.decode(bytes);return hash(skin.png()).equals(entry.id())?skin:null;}catch(IOException|RuntimeException invalid){return null;}
    }
    private static Path findMoved(Path original,Entry entry,List<Entry> entries){
        // No recursive home/disk scans. A small nearby search, then the verified disk fallback.
        Set<Path> parents=new LinkedHashSet<>();if(original.getParent()!=null)parents.add(original.getParent());
        for(Entry e:entries)try{if(!e.source().isBlank()){Path p=Path.of(e.source()).getParent();if(p!=null)parents.add(p);}}catch(InvalidPathException ignored){}
        long deadline=System.nanoTime()+100_000_000L;int visited=0;
        for(Path parent:parents){
            if(System.nanoTime()>deadline||Thread.currentThread().isInterrupted())break;
            try{safe(parent);if(!Files.isDirectory(parent,LinkOption.NOFOLLOW_LINKS))continue;
                try(var files=Files.newDirectoryStream(parent)){
                    for(Path file:files){if(++visited>128||System.nanoTime()>deadline||Thread.currentThread().isInterrupted())return null;
                        if(!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))continue;
                        try{if(hash(readBytes(file,SkinFile.LIMIT)).equals(entry.sourceDigest()))return file.toAbsolutePath().normalize();}catch(IOException ignored){}
                    }
                }
            }catch(IOException ignored){}
        }
        return null;
    }
    public boolean isRecording(){
        Path file=root.resolve("recording.json");try{safe(file);if(!Files.exists(file))return true;if(Files.size(file)>128)return false;return Json.parseFile(file).getAsJsonObject().get("enabled").getAsBoolean();}catch(Exception invalid){return false;}
    }
    public void setRecording(boolean enabled)throws IOException{JsonObject value=new JsonObject();value.addProperty("enabled",enabled);atomic(root.resolve("recording.json"),Json.gson().toJson(value).getBytes(java.nio.charset.StandardCharsets.UTF_8));if(enabled)paused.clear();}
    public void allowAccount(String uuid){try{paused.remove(key(uuid));}catch(IOException invalid){/* Invalid IDs are rejected by data operations. */}}
    /** Explicit user-requested erasure; original PNGs and game/world files are never touched. */
    public void clearAccount(String uuid)throws IOException{synchronized(lock(uuid)){
        paused.add(key(uuid));Path dir=directory(uuid);safe(dir);if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS))return;
        try(var files=Files.newDirectoryStream(dir)){for(Path file:files){String name=file.getFileName().toString();
            if(name.equals("index.json")||name.matches("[0-9a-f]{64}(?:-(?:classic|slim)-preview)?\\.png")||name.matches("skin-history-.*\\.tmp"))Files.deleteIfExists(file);
        }}
        try(var remaining=Files.newDirectoryStream(dir)){if(!remaining.iterator().hasNext())Files.deleteIfExists(dir);}
    }}
    public void cacheThumbnail(String uuid,Entry entry,byte[] png)throws IOException{synchronized(lock(uuid)){
        if(png.length>65536)throw new IOException("Thumbnail too large");
        if(paused.contains(key(uuid))||read(uuid).stream().noneMatch(e->e.id().equals(entry.id())))return;
        atomic(thumbnailPath(uuid,entry),png);
    }}
    public void remove(String uuid,String id)throws IOException{synchronized(lock(uuid)){
        if(!digestId(id))throw new IOException("Invalid wardrobe entry");List<Entry> entries=new ArrayList<>(read(uuid));Entry old=entries.stream().filter(e->e.id().equals(id)).findFirst().orElse(null);if(old==null)return;
        entries.remove(old);write(uuid,entries);Files.deleteIfExists(backup(uuid,old));for(var model:MinecraftSkinService.Model.values())Files.deleteIfExists(thumbnailPath(uuid,new Entry(id,"","","",model,0)));
    }}
    private void write(String uuid,List<Entry> entries)throws IOException{atomic(directory(uuid).resolve("index.json"),Json.gson().toJson(entries).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    public static void atomic(Path target,byte[] bytes)throws IOException{
        safe(target);Files.createDirectories(target.getParent());Path temporary=Files.createTempFile(target.getParent(),"skin-history-",".tmp");
        try{Files.write(temporary,bytes);try{Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temporary);}
    }
    private static byte[] readBytes(Path path,int limit)throws IOException{
        safe(path);if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>limit)throw new IOException("Invalid wardrobe image");
        try(var in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){byte[] bytes=in.readNBytes(limit+1);if(bytes.length>limit)throw new IOException("Wardrobe image too large");return bytes;}
    }
    private static void safe(Path path)throws IOException{for(Path p=path.toAbsolutePath();p!=null;p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("Symlink in wardrobe path");}
    private static String hash(byte[] bytes){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}}
}
