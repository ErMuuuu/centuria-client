package dev.freebuff.centuria.config;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Finds an older feature configuration by schema and copies it without removing the source. */
public final class FeatureFiles {
    public static final String NAME="centuriafeatures.json";
    private FeatureFiles() {}
    public static Path resolve(Path directory) {
        Path target=directory.resolve(NAME);
        if(Files.exists(target,LinkOption.NOFOLLOW_LINKS)||!Files.isDirectory(directory,LinkOption.NOFOLLOW_LINKS))return target;
        Path candidate=null;int inspected=0;
        try(DirectoryStream<Path> files=Files.newDirectoryStream(directory,"*.json")) {
            for(Path file:files) {
                if(++inspected>128)break;
                if(Files.isSymbolicLink(file)||!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>262144)continue;
                try {
                    JsonObject json=new Gson().fromJson(new String(Files.readAllBytes(file),StandardCharsets.UTF_8),JsonObject.class);
                    if(!matches(file,json))continue;
                    if(candidate!=null)return target; // Ambiguity must never pick an unrelated mod's state.
                    candidate=file;
                }catch(Exception invalid){/* Other mods' JSON files are unrelated. */}
            }
            if(candidate!=null)try{Files.copy(candidate,target);}
            catch(FileAlreadyExistsException race){return target;}
            catch(Exception readOnly){return candidate;}
        }catch(Exception ignored){/* Defaults remain playable when configuration is unavailable. */}
        return target;
    }
    private static boolean matches(Path file,JsonObject json) {
        if(json==null)return false;int toggles=0;
        for(String key:Arrays.asList("zoom","freelook","fullbright","nightvision","nohurtcam","togglesprint","togglesneak","toggleSprint","toggleSneak"))
            if(json.has(key)&&json.get(key).isJsonPrimitive()&&json.getAsJsonPrimitive(key).isBoolean())toggles++;
        if(toggles>=3)return true;
        if(json.has("keybinds")&&json.get("keybinds").isJsonObject()){
            JsonObject keys=json.getAsJsonObject("keybinds");if(keys.has("zoom")&&keys.has("freelook"))return true;
        }
        return toggles>0&&file.getFileName().toString().endsWith("features.json");
    }
}
