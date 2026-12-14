package dev.freebuff.launcher.modrinth;

import com.google.gson.JsonObject;
import dev.freebuff.launcher.modpack.*;
import dev.freebuff.launcher.util.Json;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

/** Offline inventory and reversible state changes, shared by the detail view and updater. */
public final class PackMods {
    public record Entry(String key,String filename,Path path,boolean enabled){}
    /** Portable single-file names only; imported feature mappings must never act as paths. */
    public static boolean safeJarName(String name){
        if(name==null||name.isBlank()||name.length()>240||!name.toLowerCase(Locale.ROOT).endsWith(".jar")
                ||name.chars().anyMatch(c->c<32||c==127||"/\\:<>\"|?*".indexOf(c)>=0))return false;
        String stem=name.split("\\.",2)[0].toUpperCase(Locale.ROOT);
        return !stem.matches("CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]");
    }
    public static final class Failure extends IOException {
        public final String key,detail;
        public Failure(String key){this(key,"");}
        public Failure(String key,String detail){super(key);this.key=key;this.detail=detail;}
    }
    private final ModpackManager manager;
    public PackMods(ModpackManager manager){this.manager=manager;}
    public Path root(Modpack pack)throws IOException{
        Path root=manager.paths().modpackDir(pack.name).toAbsolutePath().normalize();
        Path library=manager.paths().modpacksDir().toAbsolutePath().normalize();
        if(!root.startsWith(library)||root.equals(library)||Files.isSymbolicLink(root))throw new Failure("modops.filesChanged");
        return root;
    }
    public List<Entry> list(Modpack pack)throws IOException{
        Path root=root(pack);var result=new ArrayList<Entry>();
        for(String folder:List.of("mods","disabled_mods")){
            Path dir=root.resolve(folder);if(Files.isSymbolicLink(dir))throw new Failure("modops.filesChanged");
            if(!Files.isDirectory(dir))continue;
            try(var files=Files.list(dir)){
                for(Path file:files.sorted().toList()){
                    String name=file.getFileName().toString();
                    if(name.toLowerCase(Locale.ROOT).endsWith(".jar")&&Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))
                        result.add(new Entry(folder+"/"+name,name,file,folder.equals("mods")));
                }
            }
        }return List.copyOf(result);
    }
    public Map<String,String> fingerprint(Modpack pack)throws IOException{
        var result=new TreeMap<String,String>();
        for(Entry entry:list(pack))result.put(entry.key(),dev.freebuff.launcher.util.Sha1.of(entry.path()));
        return Map.copyOf(result);
    }
    public Entry find(Modpack pack,String key)throws IOException{
        return list(pack).stream().filter(e->e.key().equals(key)).findFirst().orElseThrow(()->new Failure("modops.filesChanged"));
    }
    public static JsonObject metadata(Path jar){
        try(var zip=new ZipFile(jar.toFile())){
            var entry=zip.getEntry("fabric.mod.json");if(entry==null)return new JsonObject();
            try(var in=zip.getInputStream(entry)){byte[] bytes=in.readNBytes(1024*1024+1);if(bytes.length>1024*1024)return new JsonObject();
                return Json.parse(new String(bytes,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}
        }catch(Exception invalid){return new JsonObject();}
    }
    public static boolean clientRuntime(Path jar){
        return dev.freebuff.launcher.game.CenturiaFeaturesInstaller.owns(metadata(jar));
    }
    public void toggle(Modpack pack,String key)throws IOException{
        changeState(pack,Set.of(key),null);
    }
    /** One transaction for an explicit desired state, not a series of independent toggles. */
    public Set<String> setEnabled(Modpack pack,Set<String> keys,boolean enabled)throws IOException{
        return changeState(pack,Set.copyOf(keys),enabled);
    }
    private Set<String> changeState(Modpack pack,Set<String> keys,Boolean desired)throws IOException{
        if(!pack.operation.compareAndSet(false,true))throw new Failure("ux.working");
        try{
            if(pack.busy||pack.sessionStart>0)throw new Failure("ux.closeGame");
            if(keys.isEmpty())return Set.of();
            List<Entry> inventory=list(pack);
            Map<String,Entry> byKey=new LinkedHashMap<>();
            for(Entry entry:inventory)byKey.put(entry.key(),entry);
            if(!byKey.keySet().containsAll(keys))throw new Failure("modops.filesChanged");
            Map<String,JsonObject> metadata=new HashMap<>();
            for(Entry entry:inventory)metadata.put(entry.key(),metadata(entry.path()));
            Map<String,Boolean> finalStates=new HashMap<>();
            Map<Entry,Path> moves=new LinkedHashMap<>();
            Set<String> result=new LinkedHashSet<>();
            for(Entry entry:inventory){
                boolean state=keys.contains(entry.key())?(desired==null?!entry.enabled():desired):entry.enabled();
                finalStates.put(entry.key(),state);
                if(!keys.contains(entry.key()))continue;
                String id=ModrinthService.str(metadata.get(entry.key()),"id");
                if(dev.freebuff.launcher.game.CenturiaFeaturesInstaller.owns(metadata.get(entry.key())))throw new Failure("modops.clientRuntime");
                result.add((state?"mods/":"disabled_mods/")+entry.filename());
                if(state==entry.enabled())continue;
                Path target=root(pack).resolve(state?"mods":"disabled_mods").resolve(entry.filename());
                if(Files.exists(target,LinkOption.NOFOLLOW_LINKS))throw new Failure("modops.nameConflict");
                if(Files.isSymbolicLink(target.getParent()))throw new Failure("modops.filesChanged");
                moves.put(entry,target);
            }
            // Validate the resulting set as a whole: selected dependents and dependencies can move together.
            for(Entry moved:moves.keySet()){
                Set<String> ids=providedIds(metadata.get(moved.key()));
                if(moved.enabled()){
                    for(Entry other:inventory)if(finalStates.get(other.key())&&requires(metadata.get(other.key()),ids))
                        throw new Failure("modops.requiredBy",displayName(other,metadata.get(other.key())));
                }else{
                    for(Entry other:inventory)if(!finalStates.get(other.key())&&requires(metadata.get(moved.key()),providedIds(metadata.get(other.key()))))
                        throw new Failure("modops.disabledDependency",other.filename());
                }
            }
            // Only moves are journalled. No whole-pack copy, hashing, download or config change.
            List<Map.Entry<Entry,Path>> completed=new ArrayList<>();
            try{
                for(var move:moves.entrySet()){
                    if(Thread.currentThread().isInterrupted())throw new Failure("modselect.cancelled");
                    Files.createDirectories(move.getValue().getParent());
                    Files.move(move.getKey().path(),move.getValue());completed.add(move);
                }
                if(!moves.isEmpty())manager.refreshMods(pack);
            }catch(IOException|RuntimeException failure){
                Collections.reverse(completed);
                for(var move:completed)try{Files.move(move.getValue(),move.getKey().path());}catch(Exception rollback){failure.addSuppressed(rollback);}
                try{manager.refreshMods(pack);}catch(Exception rollback){failure.addSuppressed(rollback);}
                throw failure;
            }
            return Set.copyOf(result);
        }finally{pack.operation.set(false);}
    }
    private static Set<String> providedIds(JsonObject meta){
        Set<String> ids=new HashSet<>();String id=ModrinthService.str(meta,"id");if(!id.isBlank())ids.add(id);
        if(meta.has("provides"))try{meta.getAsJsonArray("provides").forEach(v->ids.add(v.getAsString()));}catch(RuntimeException ignored){}
        return ids;
    }
    private static boolean requires(JsonObject meta,Set<String> ids){
        return meta.has("depends")&&meta.get("depends").isJsonObject()&&ids.stream().anyMatch(meta.getAsJsonObject("depends")::has);
    }
    private static String displayName(Entry entry,JsonObject meta){
        String name=ModrinthService.str(meta,"name");return name.isBlank()?entry.filename():name;
    }
    public void remove(Modpack pack,String key)throws IOException{
        if(!pack.operation.compareAndSet(false,true))throw new Failure("ux.working");
        try{
            if(pack.busy||pack.sessionStart>0)throw new Failure("ux.closeGame");
            Entry entry=find(pack,key);if(clientRuntime(entry.path()))throw new Failure("modops.clientRuntime");
            Files.delete(entry.path());manager.refreshMods(pack);
        }finally{pack.operation.set(false);}
    }
}
