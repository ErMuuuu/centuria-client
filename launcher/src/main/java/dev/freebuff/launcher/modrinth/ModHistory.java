package dev.freebuff.launcher.modrinth;

import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.util.Json;
import dev.freebuff.launcher.util.Sha1;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** A verified copy of the previous mod directory, with guarded one-step undo. */
public final class ModHistory {
    private final LauncherPaths paths;
    public ModHistory(LauncherPaths paths){this.paths=paths;}
    private Path directory(Modpack pack){return paths.root().resolve("mod-history").resolve(pack.storageId());}
    public Path snapshot(Modpack pack)throws IOException {
        Path target=directory(pack).resolve(UUID.randomUUID().toString());Files.createDirectories(target);
        for(Path file:jars(paths.modpackModsDir(pack.name)))Files.copy(file,target.resolve(file.getFileName()));
        Path disabled=paths.modpackDir(pack.name).resolve("disabled_mods");Path stored=target.resolve("disabled_mods");Files.createDirectories(stored);
        for(Path file:jars(disabled))Files.copy(file,stored.resolve(file.getFileName()));
        Json.writeFile(target.resolve("disabled-state.json"),fingerprint(disabled));
        Json.writeFile(target.resolve("features.json"),pack.featureJars);
        return target;
    }
    public void committed(Modpack pack,Path backup)throws IOException {
        Json.writeFile(backup.resolve("after.json"),fingerprint(paths.modpackModsDir(pack.name)));
        Json.writeFile(backup.resolve("after-disabled.json"),fingerprint(paths.modpackDir(pack.name).resolve("disabled_mods")));
        Files.writeString(directory(pack).resolve("latest.txt"),backup.getFileName().toString());
    }
    public boolean available(Modpack pack){return Files.isRegularFile(directory(pack).resolve("latest.txt"));}
    public void undo(Modpack pack)throws IOException {
        if(!pack.operation.compareAndSet(false,true))throw new IOException("ux.working");
        try {
            if(pack.busy||pack.sessionStart>0)throw new IOException("ux.closeGame");
            Path root=directory(pack);String id=Files.readString(root.resolve("latest.txt")).trim();
            if(!id.matches("[0-9a-f\\-]{36}"))throw new IOException("ux.undoChanged");
            Path backup=root.resolve(id);
            var expected=Json.parseFile(backup.resolve("after.json"));
            if(!expected.equals(Json.gson().toJsonTree(fingerprint(paths.modpackModsDir(pack.name)))))throw new IOException("ux.undoChanged");
            if(Files.isRegularFile(backup.resolve("after-disabled.json"))&&!Json.parseFile(backup.resolve("after-disabled.json")).equals(Json.gson().toJsonTree(fingerprint(paths.modpackDir(pack.name).resolve("disabled_mods")))))throw new IOException("ux.undoChanged");
            restore(pack,backup);Files.delete(root.resolve("latest.txt"));
        } finally {pack.operation.set(false);}
    }
    public void restore(Modpack pack,Path backup)throws IOException {
        Path mods=paths.modpackModsDir(pack.name);Files.createDirectories(mods);
        restoreDirectory(backup,mods);
        if(Files.isRegularFile(backup.resolve("disabled-state.json"))){
            Path disabled=paths.modpackDir(pack.name).resolve("disabled_mods");Files.createDirectories(disabled);
            restoreDirectory(backup.resolve("disabled_mods"),disabled);
        }
        if(Files.isRegularFile(backup.resolve("features.json"))){
            var body=Json.parseFile(backup.resolve("features.json"));pack.featureJars.clear();
            body.getAsJsonObject().entrySet().forEach(e->pack.featureJars.put(e.getKey(),e.getValue().getAsString()));
        }
    }
    private static void restoreDirectory(Path backup,Path destination)throws IOException{
        Files.createDirectories(destination);Map<String,Path> originals=new HashMap<>();
        for(Path file:jars(backup))originals.put(file.getFileName().toString(),file);
        for(Path file:jars(destination))if(!originals.containsKey(file.getFileName().toString()))Files.delete(file);
        for(var entry:originals.entrySet()){
            Path target=destination.resolve(entry.getKey());
            if(Files.isRegularFile(target)&&Sha1.of(target).equals(Sha1.of(entry.getValue())))continue;
            Files.copy(entry.getValue(),target,StandardCopyOption.REPLACE_EXISTING);
        }
    }
    public static Map<String,String> fingerprint(Path directory)throws IOException {
        Map<String,String> result=new TreeMap<>();for(Path jar:jars(directory))result.put(jar.getFileName().toString(),Sha1.of(jar));return result;
    }
    private static List<Path> jars(Path directory)throws IOException {
        if(!Files.isDirectory(directory))return List.of();
        try(var files=Files.list(directory)){return files.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")).toList();}
    }
}
