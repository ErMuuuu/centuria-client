package dev.freebuff.launcher.game;

import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modpack.Modpack;
import com.google.gson.JsonObject;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

/** Installs the shared runtime and preserves superseded first-party mods in disabled_mods. */
public final class CenturiaFeaturesInstaller {
    private static final String RESOURCE="/game/centuria-features.jar",FILE_NAME="centuria-features.jar";
    private CenturiaFeaturesInstaller(){}
    public static boolean supportsInGameFeatures(String version){return version!=null&&!version.trim().isEmpty();}
    public static boolean isFeatureRuntime(String id,String name){
        return Set.of("centuriafeatures","centuria-features").contains(id)||"Centuria Features".equals(name);
    }
    public static boolean owns(JsonObject json){
        try{return isFeatureRuntime(json.has("id")?json.get("id").getAsString():"",json.has("name")?json.get("name").getAsString():"");}
        catch(RuntimeException invalid){return false;}
    }
    public static boolean ensureInstalled(LauncherPaths paths,Modpack pack){
        if(!"fabric".equals(pack.loader)||!supportsInGameFeatures(pack.mcVersion))return false;
        Path mods=paths.modpackModsDir(pack.name);
        try{
            Files.createDirectories(mods);Path target=mods.resolve(FILE_NAME);
            Path temporary=Files.createTempFile(mods,"centuria-features-",".tmp");
            try(InputStream input=CenturiaFeaturesInstaller.class.getResourceAsStream(RESOURCE)){
                if(input==null)throw new IOException("Shared features runtime is missing");
                Files.copy(input,temporary,StandardCopyOption.REPLACE_EXISTING);
                List<Path> superseded=new ArrayList<>();
                try(var files=Files.list(mods)){
                    for(Path jar:files.filter(f->f.getFileName().toString().endsWith(".jar")&&!f.equals(target)&&Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS)).limit(1024).toList()){
                        if(owns(dev.freebuff.launcher.modrinth.PackMods.metadata(jar)))superseded.add(jar);
                    }
                }
                for(Path previous:superseded){Path disabled=paths.modpackDir(pack.name).resolve("disabled_mods");Files.createDirectories(disabled);
                    Path destination=disabled.resolve("centuria-previous-features-"+UUID.randomUUID()+".jar");Files.move(previous,destination);}
                if(!Files.isRegularFile(target)||Files.mismatch(temporary,target)!=-1)Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);
                dev.freebuff.centuria.config.FeatureFiles.resolve(paths.modpackDir(pack.name).resolve("config"));
            }finally{Files.deleteIfExists(temporary);}
            return true;
        }catch(IOException failure){org.slf4j.LoggerFactory.getLogger(CenturiaFeaturesInstaller.class).warn("Shared features could not be installed",failure);return false;}
    }
}
