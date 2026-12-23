package dev.freebuff.runtime;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;

/** Runtime bridge for portable profiles, crosshair configuration and local favorites. */
public final class RuntimeProfiles {
    private static CrosshairSettings crosshair;
    private static JsonObject preferences;
    private static boolean failed;
    private RuntimeProfiles(){}
    static Path directory(){return FabricLoader.getInstance().getConfigDir();}
    static Path crosshairFile(){return directory().resolve("centuria-crosshair.json");}
    public static CrosshairSettings crosshair(){
        if(crosshair==null)try{JsonObject json=WorkshopFiles.read(crosshairFile(),65536);crosshair=json.entrySet().isEmpty()?new CrosshairSettings():CrosshairSettings.fromJson(json);}
        catch(Exception invalid){crosshair=new CrosshairSettings();failed=true;RuntimeHooks.warn("crosshair-load",invalid);}
        return crosshair;
    }
    public static void saveCrosshair()throws Exception{crosshair();if(failed)throw new java.io.IOException("Existing crosshair file is invalid; preserve or repair it first");WorkshopFiles.write(crosshairFile(),crosshair.toJson());}
    static ProfileStore store()throws Exception{return new ProfileStore(directory().resolve("centuria-profiles.json"));}
    static JsonObject snapshot(String name)throws Exception{
        JsonObject flags=WorkshopFiles.read(RuntimeHooks.configFile(),262144);
        for(String flag:ProfileStore.FLAGS)flags.addProperty(flag,RuntimeHooks.State.class.getField(flag).getBoolean(RuntimeHooks.state));
        return ProfileStore.snapshot(name,RuntimeHud.layout(),crosshair(),flags);
    }
    static void apply(JsonObject profile)throws Exception{
        JsonObject clean=ProfileStore.validate(profile);Path[] files={directory().resolve("centuria-hud.json"),crosshairFile(),RuntimeHooks.configFile()};
        JsonObject features=WorkshopFiles.read(files[2],262144);JsonObject flags=clean.getAsJsonObject("features");
        for(Map.Entry<String,JsonElement> e:flags.entrySet())features.add(e.getKey(),e.getValue().deepCopy());
        features.add("togglesprint",features.get("toggleSprint"));features.add("togglesneak",features.get("toggleSneak"));
        JsonObject[] next={clean.getAsJsonObject("hud"),clean.getAsJsonObject("crosshair"),features};
        JsonObject[] previous=new JsonObject[3];boolean[] existed=new boolean[3];
        for(int i=0;i<3;i++){existed[i]=Files.exists(files[i],LinkOption.NOFOLLOW_LINKS);previous[i]=WorkshopFiles.read(files[i],262144);}
        int written=0;try{for(;written<3;written++)WorkshopFiles.write(files[written],next[written]);}
        catch(Exception failure){for(int i=written-1;i>=0;i--)try{if(existed[i])WorkshopFiles.write(files[i],previous[i]);else Files.deleteIfExists(files[i]);}catch(Exception rollback){failure.addSuppressed(rollback);}throw failure;}
        RuntimeHud.replace(HudLayout.fromJson(next[0]));crosshair=CrosshairSettings.fromJson(next[1]);failed=false;RuntimeHooks.refreshConfig();RuntimeNotices.show("profile",(RuntimeUi.tr()?"Profil uygulandı: ":"Profile applied: ")+clean.get("name").getAsString());
    }
    private static JsonObject preferences()throws Exception{
        if(preferences==null){preferences=WorkshopFiles.read(directory().resolve("centuria-workbench.json"),65536);if(!preferences.has("favorites"))preferences.add("favorites",new JsonArray());}
        return preferences;
    }
    static boolean favorite(String id){try{for(JsonElement e:preferences().getAsJsonArray("favorites"))if(id.equals(e.getAsString()))return true;}catch(Exception invalid){RuntimeHooks.warn("favorites-load",invalid);}return false;}
    static void favoriteToggle(String id)throws Exception{
        JsonObject next=preferences().deepCopy();JsonArray values=new JsonArray();boolean found=false;
        for(JsonElement e:next.getAsJsonArray("favorites"))if(id.equals(e.getAsString()))found=true;else values.add(e);
        if(!found&&values.size()<64)values.add(id);next.add("favorites",values);WorkshopFiles.write(directory().resolve("centuria-workbench.json"),next);preferences=next;
    }
}
