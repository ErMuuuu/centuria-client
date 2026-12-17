package dev.freebuff.runtime;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Whitelisted, named snapshots only: no account data, JVM arguments, mods or external paths. */
public final class ProfileStore {
    public static final int LIMIT=24;
    public static final String[] FLAGS={"freelook","zoom","toggleSprint","toggleSneak","fullbright","nightvision","nohurtcam"};
    private final Path file;
    private JsonObject document;
    public ProfileStore(Path file)throws IOException{
        this.file=file;document=WorkshopFiles.read(file,524288);
        if(document.entrySet().isEmpty()){document.addProperty("schema",1);document.add("profiles",new JsonArray());}
        if(!document.has("schema")||document.get("schema").getAsInt()!=1||!document.has("profiles")||!document.get("profiles").isJsonArray())throw new IOException("Unsupported profile file");
        if(entries().size()>LIMIT)throw new IOException("Too many profiles");
        Set<String> ids=new HashSet<String>();for(JsonElement e:entries()){JsonObject p=e.getAsJsonObject();if(!ids.add(p.get("id").getAsString()))throw new IOException("Duplicate profile id");validate(p);}
    }
    public List<JsonObject> list(){List<JsonObject> out=new ArrayList<JsonObject>();for(JsonElement e:entries())out.add(e.getAsJsonObject().deepCopy());return out;}
    private JsonArray entries(){return document.getAsJsonArray("profiles");}
    public static String name(String name){
        if(name==null)throw new IllegalArgumentException("Profile name required");name=name.trim();
        if(name.isEmpty()||name.length()>40)throw new IllegalArgumentException("Use a name of 1-40 characters");
        for(int i=0;i<name.length();i++)if(Character.isISOControl(name.charAt(i)))throw new IllegalArgumentException("Profile names cannot contain control characters");return name;
    }
    public static JsonObject snapshot(String name,HudLayout hud,CrosshairSettings crosshair,JsonObject features){
        JsonObject p=new JsonObject();p.addProperty("product","centuria-profile");p.addProperty("schema",1);p.addProperty("name",name(name));p.add("hud",hud.toJson());p.add("crosshair",crosshair.toJson());JsonObject flags=new JsonObject();
        for(String flag:FLAGS){boolean enabled=false;if(features.has(flag)){JsonElement e=features.get(flag);if(!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isBoolean())throw new IllegalArgumentException("Invalid feature toggle");enabled=e.getAsBoolean();}flags.addProperty(flag,enabled);}
        JsonObject keys=new JsonObject();if(features.has("keybinds")){JsonObject original=features.getAsJsonObject("keybinds");for(String flag:FLAGS)if(original.has(flag)){String key=original.get(flag).getAsString();if(!RuntimeBindings.validKey(key)||"KEY_ESCAPE".equals(key)||"KEY_RSHIFT".equals(key)||flag.equals("zoom")&&"KEY_LALT".equals(key))throw new IllegalArgumentException("Invalid key binding");keys.addProperty(flag,key);}}
        for(String flag:FLAGS)if(!keys.has(flag))keys.addProperty(flag,flag.equals("zoom")?"KEY_C":flag.equals("freelook")?"KEY_RALT":"UNBOUND");
        Set<String> used=new HashSet<String>();for(Map.Entry<String,JsonElement> e:keys.entrySet())if(!"UNBOUND".equals(e.getValue().getAsString())&&!used.add(e.getValue().getAsString()))throw new IllegalArgumentException("Duplicate feature key");
        flags.add("keybinds",keys);p.add("features",flags);return p;
    }
    public static JsonObject validate(JsonObject p){
        if(!p.has("product")||!"centuria-profile".equals(p.get("product").getAsString())||p.get("schema").getAsInt()!=1)throw new IllegalArgumentException("Not a supported Centuria profile");
        if(!p.has("name")||!p.has("hud")||!p.get("hud").isJsonObject()||!p.has("crosshair")||!p.get("crosshair").isJsonObject()||!p.has("features")||!p.get("features").isJsonObject())throw new IllegalArgumentException("Incomplete Centuria profile");
        return snapshot(p.get("name").getAsString(),HudLayout.fromJson(p.getAsJsonObject("hud")),CrosshairSettings.fromJson(p.getAsJsonObject("crosshair")),p.getAsJsonObject("features"));
    }
    public String add(JsonObject profile)throws IOException{
        if(entries().size()>=LIMIT)throw new IOException("Profile limit reached (24)");JsonObject p=validate(profile);String id=UUID.randomUUID().toString();p.addProperty("id",id);JsonObject next=document.deepCopy();next.getAsJsonArray("profiles").add(p);WorkshopFiles.write(file,next);document=next;return id;
    }
    public void addAll(List<JsonObject> profiles)throws IOException{
        if(entries().size()+profiles.size()>LIMIT)throw new IOException("Profile limit reached (24)");JsonObject next=document.deepCopy();
        for(JsonObject profile:profiles){JsonObject p=validate(profile);p.addProperty("id",UUID.randomUUID().toString());next.getAsJsonArray("profiles").add(p);}
        WorkshopFiles.write(file,next);document=next;
    }
    public void remove(String id)throws IOException{
        JsonObject next=document.deepCopy();JsonArray keep=new JsonArray();boolean found=false;for(JsonElement e:entries())if(e.getAsJsonObject().get("id").getAsString().equals(id))found=true;else keep.add(e.deepCopy());
        if(!found)throw new IOException("Unknown profile");next.add("profiles",keep);WorkshopFiles.write(file,next);document=next;
    }
    public void replace(String id,JsonObject snapshot)throws IOException{
        JsonObject next=document.deepCopy();JsonObject p=validate(snapshot);p.addProperty("id",id);JsonArray all=next.getAsJsonArray("profiles");boolean found=false;for(int i=0;i<all.size();i++)if(all.get(i).getAsJsonObject().get("id").getAsString().equals(id)){all.set(i,p);found=true;break;}
        if(!found)throw new IOException("Unknown profile");WorkshopFiles.write(file,next);document=next;
    }
    public static JsonObject importFile(Path file)throws IOException{return validate(WorkshopFiles.read(file,65536));}
    public static void exportFile(Path file,JsonObject profile)throws IOException{
        if(Files.exists(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("Choose a new file; existing files are preserved");
        byte[] bytes=new GsonBuilder().setPrettyPrinting().create().toJson(validate(profile)).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(file,bytes,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
    }
}
