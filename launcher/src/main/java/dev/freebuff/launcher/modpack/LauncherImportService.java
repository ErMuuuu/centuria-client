package dev.freebuff.launcher.modpack;

import com.google.gson.*;
import dev.freebuff.launcher.game.LoaderCatalog;
import dev.freebuff.launcher.game.LocalLoaderSupport;
import com.google.gson.stream.JsonReader;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.*;
import java.util.*;
import java.util.function.Consumer;

/** Bounded local launcher discovery; metadata is read, commands and accounts are never imported. */
public final class LauncherImportService {
    public record Instance(String launcher,ModrinthAppImporter.Instance pack,boolean clientDataOnly,Path runtimeInput){
        public Instance(String launcher,ModrinthAppImporter.Instance pack,boolean clientDataOnly){this(launcher,pack,clientDataOnly,null);}
        public String name(){return pack.name();}public String minecraft(){return pack.minecraft();}public String loader(){return pack.loader();}
        public String loaderVersion(){return pack.loaderVersion();}public Path directory(){return pack.directory();}public String sourceId(){return pack.sourceId();}
        public boolean supported(){return pack.supported()&&(!LoaderCatalog.requiresLocal(pack.loader())||runtimeInput!=null||Files.isRegularFile(pack.directory().resolve(LocalLoaderSupport.DIRECTORY).resolve("profile.json")));}
    }
    public record Scan(List<Instance> instances,int unreadableRoots){}
    private final ModrinthAppImporter copier;
    public LauncherImportService(ModpackManager manager){copier=new ModrinthAppImporter(manager);}
    public static List<Path> defaultRoots(){
        return roots(Path.of(System.getProperty("user.home")),System.getProperty("os.name",""),System.getenv());
    }
    static List<Path> roots(Path home,String os,Map<String,String> env){
        Set<Path> roots=new LinkedHashSet<>();String lower=os.toLowerCase(Locale.ROOT);
        Path data=home.resolve(".local/share");String xdg=env.get("XDG_DATA_HOME");if(xdg!=null&&!xdg.isBlank()&&Path.of(xdg).isAbsolute())data=Path.of(xdg);
        Path base=lower.startsWith("windows")?Path.of(env.getOrDefault("APPDATA",home.toString())):lower.contains("mac")?home.resolve("Library/Application Support"):data;
        for(String app:List.of("ModrinthApp","com.modrinth.theseus","PrismLauncher","MultiMC","PolyMC","ATLauncher","gdlauncher_next","GDLauncher","Badlion Client","BadlionClient","CurseForge","curseforge/minecraft"))roots.add(base.resolve(app));
        roots.add(home.resolve(lower.contains("mac")?"Library/Application Support/minecraft":".minecraft"));
        if(lower.startsWith("windows"))roots.add(base.resolve(".minecraft"));
        for(String app:List.of(".lunarclient",".badlionclient",".atlauncher",".multimc",".polymc",".technic"))roots.add(home.resolve(app));
        roots.add(home.resolve("curseforge/minecraft"));roots.add(home.resolve("CurseForge/minecraft"));roots.add(home.resolve("Documents/Curse/Minecraft"));
        if(!lower.startsWith("windows")&&!lower.contains("mac"))for(String[] app:List.of(
            new String[]{"com.modrinth.ModrinthApp","ModrinthApp"},new String[]{"com.modrinth.ModrinthApp","com.modrinth.theseus"},
            new String[]{"org.prismlauncher.PrismLauncher","PrismLauncher"},new String[]{"org.polymc.PolyMC","PolyMC"},new String[]{"com.atlauncher.ATLauncher","ATLauncher"},
            new String[]{"com.mojang.Minecraft","minecraft"}))roots.add(home.resolve(".var/app").resolve(app[0]).resolve("data").resolve(app[1]));
        // Explicit launcher settings may point to portable/custom instance folders.
        for(Path root:List.copyOf(roots))for(String cfg:List.of("prismlauncher.cfg","multimc.cfg","polymc.cfg"))try{
            String custom=ini(root.resolve(cfg)).get("InstanceDir");if(custom!=null&&!custom.isBlank()){Path p=Path.of(custom);roots.add(p.isAbsolute()?p:root.resolve(p));}
        }catch(Exception ignored){}
        return List.copyOf(roots);
    }
    public Scan scan(List<Path> roots){
        Map<String,Instance> found=new LinkedHashMap<>();int failed=0;
        for(Path root:new LinkedHashSet<>(roots)){if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))continue;try{for(Instance i:inspect(root)){
            // The same game directory/version can be exposed by more than one launcher.
            String key=i.directory()+"\0"+i.minecraft()+"\0"+i.loader()+"\0"+i.loaderVersion();found.putIfAbsent(key,i);
        }}catch(Exception failure){failed++;}}
        return new Scan(List.copyOf(found.values()),failed);
    }
    public List<Instance> inspect(Path selected)throws IOException{
        Path root=selected.toRealPath();
        if(root.getFileName().toString().equalsIgnoreCase("profiles")&&root.getParent()!=null&&(
            Files.isRegularFile(root.getParent().resolve("app.db"),LinkOption.NOFOLLOW_LINKS)||Files.isRegularFile(root.getParent().resolve("db/profiles.db"),LinkOption.NOFOLLOW_LINKS)||hasLegacyModrinth(root.getParent())))root=root.getParent();
        if(Set.of(".minecraft","minecraft","game").contains(root.getFileName().toString())&&root.getParent()!=null)for(String metadata:List.of("mmc-pack.json","minecraftinstance.json","instance.json"))if(Files.isRegularFile(root.getParent().resolve(metadata),LinkOption.NOFOLLOW_LINKS)){root=root.getParent();break;}
        List<Instance> result=new ArrayList<>();
        if(Files.isRegularFile(root.resolve("app.db"),LinkOption.NOFOLLOW_LINKS)||hasLegacyModrinth(root)){
            for(var p:copier.inspect(root))result.add(new Instance("Modrinth App",p,false));
        }
        if(Files.isRegularFile(root.resolve("db/profiles.db"),LinkOption.NOFOLLOW_LINKS))lunarDatabase(root,result);
        String label=label(root);
        safeReadInstance(root,root,label,result);
        for(String container:List.of("instances","Instances","profiles","modpacks")){
            Path dir=root.resolve(container);if(!directory(dir))continue;
            for(Path child:children(dir))safeReadInstance(root,child,label,result);
        }
        // Also accept an explicitly selected instances directory.
        if(Set.of("instances","profiles","modpacks").contains(root.getFileName().toString().toLowerCase(Locale.ROOT)))for(Path child:children(root))safeReadInstance(root,child,label,result);
        // Official/TLauncher-style installations and shared Lunar/Badlion game data.
        readMinecraft(root,root,label,result);
        for(String relative:List.of(".minecraft","minecraft"))if(directory(root.resolve(relative)))readMinecraft(root,root.resolve(relative),label,result);
        Map<String,Instance> distinct=new LinkedHashMap<>();for(Instance i:result)distinct.putIfAbsent(i.sourceId(),i);return List.copyOf(distinct.values());
    }
    public boolean alreadyImported(Instance i){return copier.alreadyImported(i.pack());}
    public Modpack copy(Instance i,Consumer<String> progress)throws IOException{
        if(!i.supported())throw new IOException("migration.unsupported");
        Modpack pack=copier.copy(i.pack(),root->inspect(root).stream().map(Instance::pack).toList(),progress,(prepared,staging)->{if(i.runtimeInput()!=null){
            Instance fresh=inspect(i.pack().appRoot()).stream().filter(v->v.sourceId().equals(i.sourceId())).findFirst().orElseThrow(()->new IOException("migration.changed"));
            if(!Objects.equals(fresh.runtimeInput(),i.runtimeInput()))throw new IOException("migration.changed");
            LocalLoaderSupport.installInto(prepared,i.runtimeInput(),staging.resolve(LocalLoaderSupport.DIRECTORY));
        }});pack.importSourceLauncher=i.launcher();return pack;
    }
    private static boolean hasLegacyModrinth(Path root)throws IOException{
        if(!directory(root.resolve("profiles")))return false;
        for(Path dir:children(root.resolve("profiles")))if(Files.isRegularFile(dir.resolve("profile.json"),LinkOption.NOFOLLOW_LINKS)){
            try{JsonObject json=json(dir.resolve("profile.json"));if(json.has("metadata")&&object(json,"metadata").has("game_version"))return true;}catch(IOException|RuntimeException corrupt){/* Continue with healthy legacy metadata. */}
        }return false;
    }
    private static String label(Path root){
        String s=root.toString().toLowerCase(Locale.ROOT);if(s.contains("lunar"))return "Lunar Client";if(s.contains("badlion")||Files.isDirectory(root.resolve("BLClient-Mod-Profiles")))return "Badlion Client / Minecraft";
        if(s.contains("prism")||Files.exists(root.resolve("prismlauncher.cfg")))return "Prism Launcher";if(s.contains("multimc")||Files.exists(root.resolve("multimc.cfg")))return "MultiMC";
        if(s.contains("polymc"))return "PolyMC";if(s.contains("atlauncher"))return "ATLauncher";if(s.contains("curse"))return "CurseForge";if(s.contains("gdlauncher"))return "GDLauncher";if(s.contains("technic"))return "Technic";
        return "Minecraft / Other launcher";
    }
    private static void safeReadInstance(Path root,Path dir,String source,List<Instance> result){try{readInstance(root,dir,source,result);}catch(IOException|RuntimeException corrupt){/* A broken instance does not hide healthy siblings. */}}
    private static void readInstance(Path root,Path dir,String source,List<Instance> result)throws IOException{
        if(!directory(dir))return;
        if(Files.isRegularFile(dir.resolve("mmc-pack.json"),LinkOption.NOFOLLOW_LINKS)){
            JsonObject data=json(dir.resolve("mmc-pack.json"));String mc="",loader="vanilla",lv="";
            for(JsonElement c:array(data,"components")){JsonObject o=c.getAsJsonObject();String uid=text(o,"uid","");if(uid.equals("net.minecraft"))mc=text(o,"version","");
                String type=switch(uid){case "net.fabricmc.fabric-loader"->"fabric";case "net.minecraftforge"->"forge";case "net.neoforged","net.neoforged.neoforge"->"neoforge";case "org.quiltmc.quilt-loader"->"quilt";case "babric","babric-loader"->"babric";case "net.legacyfabric.fabric-loader","legacy-fabric"->"legacy-fabric";case "net.ornithemc.fabric-loader","ornithe"->"ornithe";case "com.mumfrey.liteloader"->"liteloader";case "org.dimdev.rift","rift"->"rift";case "custom.jarmod.bta"->"bta-babric";default->"";};
                if(!type.isEmpty()&&!loader.equals("bta-babric")){loader=type;lv=text(o,"version",text(o,"cachedVersion","local"));}}
            for(JsonElement c:array(data,"components")){String uid=text(c.getAsJsonObject(),"uid","");if(uid.equals("babric")&&!loader.equals("bta-babric"))loader="babric";if(uid.contains("legacyfabric"))loader="legacy-fabric";if(uid.contains("ornithe"))loader="ornithe";}
            add(result,root,gameDir(dir,mc),ini(dir.resolve("instance.cfg")).getOrDefault("name",dir.getFileName().toString()),mc,loader,lv,source,false,"installed");
            if(!result.isEmpty()&&(LoaderCatalog.requiresLocal(loader)||Set.of("babric","legacy-fabric","ornithe").contains(loader))){Instance last=result.remove(result.size()-1);result.add(new Instance(last.launcher(),last.pack(),last.clientDataOnly(),dir.resolve("mmc-pack.json")));}return;
        }
        if(Files.isRegularFile(dir.resolve("minecraftinstance.json"),LinkOption.NOFOLLOW_LINKS)){
            JsonObject data=json(dir.resolve("minecraftinstance.json")),mod=object(data,"baseModLoader");String mc=text(data,"gameVersion",text(mod,"minecraftVersion",""));
            String id=text(mod,"name","");String loader=id.toLowerCase(Locale.ROOT).startsWith("fabric")?"fabric":id.toLowerCase(Locale.ROOT).contains("neoforge")?"neoforge":id.toLowerCase(Locale.ROOT).contains("forge")?"forge":id.toLowerCase(Locale.ROOT).contains("quilt")?"quilt":mod.size()==0?"vanilla":"unknown";
            String lv=loader.equals("fabric")?id.replaceFirst("(?i)^fabric[- ]",""):text(mod,"forgeVersion",id.replaceFirst("(?i)^(forge|neoforge|quilt)[- ]",""));
            add(result,root,gameDir(dir,mc),text(data,"name",dir.getFileName().toString()),mc,loader,lv,"CurseForge",false,"installed");return;
        }
        if(Files.isRegularFile(dir.resolve("instance.json"),LinkOption.NOFOLLOW_LINKS)){
            JsonObject data=json(dir.resolve("instance.json")),launcher=object(data,"launcher"),loader=object(launcher,"loaderVersion");
            if(launcher.size()>0){String type=text(loader,"type","vanilla").toLowerCase(Locale.ROOT);String mc=text(data,"inheritsFrom",text(data,"id",""));
                add(result,root,gameDir(dir,mc),text(launcher,"name",dir.getFileName().toString()),mc,type,text(loader,"version",""),"ATLauncher",false,"installed");return;}
        }
        if(Files.isRegularFile(dir.resolve("manifest.json"),LinkOption.NOFOLLOW_LINKS)){
            JsonObject data=json(dir.resolve("manifest.json"));JsonObject mc=object(data,"minecraft");if(mc.has("version")){
                String loader="vanilla",lv="";for(JsonElement e:array(mc,"modLoaders")){JsonObject l=e.getAsJsonObject();if(l.has("primary")&&!l.get("primary").getAsBoolean())continue;String id=text(l,"id","");int split=id.indexOf('-');if(split>0){loader=id.substring(0,split).toLowerCase(Locale.ROOT);lv=id.substring(split+1);}break;}
                add(result,root,gameDir(dir,text(mc,"version","")),text(data,"name",dir.getFileName().toString()),text(mc,"version",""),loader,lv,source,false,"installed");return;}
        }
        // Lunar folder layouts are verified from their ordinary Minecraft version descriptors.
        readMinecraft(root,dir,source,result);
    }
    private static void lunarDatabase(Path root,List<Instance> result)throws IOException{
        try(Connection c=DriverManager.getConnection("jdbc:sqlite:"+root.resolve("db/profiles.db").toUri()+"?mode=ro")){
            try(var s=c.createStatement()){s.execute("PRAGMA query_only=ON");s.execute("PRAGMA busy_timeout=2000");}
            Set<String> columns=new HashSet<>();try(var s=c.createStatement();var rs=s.executeQuery("PRAGMA table_info(profiles)")){while(rs.next())columns.add(rs.getString("name"));}
            if(!columns.containsAll(Set.of("id","path","name","type","game_version")))throw new IOException("migration.database");
            String loaderColumn=columns.contains("loader_version")?"loader_version":columns.contains("mod_loader_version")?"mod_loader_version":null;
            String query="SELECT id,path,name,type,game_version"+(loaderColumn==null?"":","+loaderColumn)+" FROM profiles";
            try(var s=c.createStatement();var rs=s.executeQuery(query)){while(rs.next()){
                String path=rs.getString("path");if(path==null||!safeSegment(path))continue;Path dir=root.resolve("profiles").resolve(path);if(!directory(dir))continue;
                String mc=rs.getString("game_version"),type=rs.getString("type");String lv=loaderColumn==null?"":rs.getString(loaderColumn);
                Path game=gameDir(dir,mc);String loader="fabric".equalsIgnoreCase(type)?"fabric":"forge".equalsIgnoreCase(type)?"forge":"vanilla";
                Version actual=findVersion(dir,mc);if(actual!=null&&!actual.loader().equals("unknown")){mc=actual.minecraft();loader=actual.loader();lv=actual.loaderVersion();}
                add(result,root,game,rs.getString("name"),mc,loader,lv,"Lunar Client",true,hasContent(game)?"installed":"missing");
            }}
        }catch(SQLException failure){throw new IOException("migration.database",failure);}
    }
    private record Version(String minecraft,String loader,String loaderVersion){}
    private static Version version(Path dir,String id)throws IOException{
        if(!safeSegment(id))return null;Path file=dir.resolve("versions").resolve(id).resolve(id+".json");if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))return null;
        JsonObject data=json(file);String mc=text(data,"inheritsFrom",text(data,"id",id)),loader="vanilla",lv="";
        for(JsonElement element:array(data,"libraries")){String artifact=text(element.getAsJsonObject(),"name","");for(String prefix:List.of("net.fabricmc:fabric-loader:","net.minecraftforge:forge:","net.neoforged:neoforge:","org.quiltmc:quilt-loader:"))if(artifact.startsWith(prefix)){loader=prefix.contains("fabricmc")?"fabric":prefix.contains("neoforged")?"neoforge":prefix.contains("quiltmc")?"quilt":"forge";lv=artifact.substring(prefix.length());}}
        for(JsonElement e:array(data,"libraries")){String name=text(e.getAsJsonObject(),"name","");if(name.startsWith("com.mumfrey:liteloader:")){loader="liteloader";lv=name.substring("com.mumfrey:liteloader:".length());}if(name.startsWith("org.dimdev:rift:")){loader="rift";lv=name.substring("org.dimdev:rift:".length());}}
        String main=text(data,"mainClass","");if(loader.equals("vanilla")&&!main.isEmpty()&&!main.equals("net.minecraft.client.main.Main")&&!main.equals("net.minecraft.client.Minecraft"))loader="unknown";
        return new Version(mc,loader,lv);
    }
    private static Version findVersion(Path dir,String mc)throws IOException{
        if(!directory(dir.resolve("versions")))return null;Version found=null;
        for(Path p:children(dir.resolve("versions"))){Version v=version(dir,p.getFileName().toString());if(v!=null&&(mc==null||mc.isBlank()||v.minecraft().equals(mc))){if(found!=null)return null;found=v;}}
        return found;
    }
    private static void readMinecraft(Path root,Path dir,String source,List<Instance> result)throws IOException{
        if(!directory(dir))return;
        boolean fromProfiles=false;
        for(String filename:List.of("launcher_profiles.json","launcher_profiles_microsoft_store.json")){
            Path file=dir.resolve(filename);if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))continue;
            JsonObject profiles=profileSection(file);
            for(var entry:profiles.entrySet())if(entry.getValue().isJsonObject()){
                JsonObject p=entry.getValue().getAsJsonObject();String id=text(p,"lastVersionId","");Version v=version(dir,id);if(v==null)continue;
                Path game=dir;String path=text(p,"gameDir","");if(!path.isBlank()){try{Path chosen=Path.of(path);game=chosen.isAbsolute()?chosen:dir.resolve(chosen);}catch(InvalidPathException invalid){continue;}}
                add(result,root,game,text(p,"name",entry.getKey()),v.minecraft(),v.loader(),v.loaderVersion(),source,source.startsWith("Lunar")||source.startsWith("Badlion"),"installed");attachRuntime(result,dir,id,v.loader());fromProfiles=true;
            }
        }
        if(fromProfiles)return;
        if(directory(dir.resolve("versions")))for(Path p:children(dir.resolve("versions"))){Version v=version(dir,p.getFileName().toString());if(v!=null&&hasContent(gameDir(dir,v.minecraft()))){add(result,root,gameDir(dir,v.minecraft()),dir.getFileName()+" · "+v.minecraft(),v.minecraft(),v.loader(),v.loaderVersion(),source,source.startsWith("Lunar")||source.startsWith("Badlion"),"installed");attachRuntime(result,dir,p.getFileName().toString(),v.loader());}}
    }
    private static void attachRuntime(List<Instance> result,Path dir,String id,String loader){if(LoaderCatalog.requiresLocal(loader)&&!result.isEmpty()){Instance i=result.remove(result.size()-1);result.add(new Instance(i.launcher(),i.pack(),i.clientDataOnly(),dir.resolve("versions").resolve(id).resolve(id+".json")));}}
    private static JsonObject profileSection(Path file)throws IOException{
        if(Files.size(file)>8*1024*1024)throw new IOException("migration.tooLarge");
        try(JsonReader reader=new JsonReader(Files.newBufferedReader(file))){JsonObject profiles=new JsonObject();reader.beginObject();while(reader.hasNext()){String key=reader.nextName();if(key.equals("profiles"))profiles=JsonParser.parseReader(reader).getAsJsonObject();else reader.skipValue();}reader.endObject();return profiles;}
    }
    private static Path gameDir(Path dir,String mc){
        for(String child:List.of(".minecraft","minecraft","game"))if(directory(dir.resolve(child)))return dir.resolve(child);
        if(hasContent(dir))return dir;
        if(safeSegment(mc)){Path version=dir.resolve("versions").resolve(mc);for(String child:List.of(".minecraft","minecraft","game"))if(directory(version.resolve(child)))return version.resolve(child);if(hasContent(version))return version;}
        return dir;
    }
    private static void add(List<Instance> list,Path root,Path game,String name,String mc,String loader,String lv,String source,boolean clientOnly,String stage)throws IOException{
        if(!directory(game)||hasSymlinkAncestor(game))return;if(!hasContent(game))stage="missing";game=game.toRealPath();String id=hash(game+"\0"+mc+"\0"+loader+"\0"+lv);
        list.add(new Instance(source,new ModrinthAppImporter.Instance(root,game,name,mc==null?"":mc,loader==null?"unknown":loader,lv==null?"":lv,stage,id),clientOnly));
    }
    private static boolean hasSymlinkAncestor(Path path){for(Path p=path.toAbsolutePath();p!=null;p=p.getParent())if(Files.isSymbolicLink(p))return true;return false;}
    private static boolean hasContent(Path dir){return directory(dir.resolve("mods"))||directory(dir.resolve("saves"))||directory(dir.resolve("resourcepacks"))||Files.isRegularFile(dir.resolve("options.txt"),LinkOption.NOFOLLOW_LINKS);}
    private static boolean directory(Path p){return Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS);}
    private static boolean safeSegment(String s){return s!=null&&s.matches("[A-Za-z0-9_+ .\\-]{1,150}")&&!s.equals(".")&&!s.equals("..");}
    private static List<Path> children(Path dir)throws IOException{try(var list=Files.list(dir)){return list.filter(LauncherImportService::directory).sorted().limit(4096).toList();}}
    private static JsonObject json(Path file)throws IOException{if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>8*1024*1024)throw new IOException("migration.changed");try(var reader=Files.newBufferedReader(file)){return JsonParser.parseReader(reader).getAsJsonObject();}catch(RuntimeException failure){throw new IOException("migration.changed");}}
    private static JsonObject object(JsonObject o,String key){JsonElement e=o.get(key);return e!=null&&e.isJsonObject()?e.getAsJsonObject():new JsonObject();}
    private static JsonArray array(JsonObject o,String key){JsonElement e=o.get(key);return e!=null&&e.isJsonArray()?e.getAsJsonArray():new JsonArray();}
    private static String text(JsonObject o,String key,String fallback){JsonElement e=o.get(key);return e!=null&&e.isJsonPrimitive()?e.getAsString():fallback;}
    private static Map<String,String> ini(Path file)throws IOException{
        Map<String,String> result=new HashMap<>();if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))return result;if(Files.size(file)>1024*1024)throw new IOException("migration.tooLarge");
        for(String line:Files.readAllLines(file,StandardCharsets.UTF_8)){int split=line.indexOf('=');if(split>0){String key=line.substring(0,split).trim();if(Set.of("name","InstanceDir").contains(key))result.put(key,line.substring(split+1).trim().replace("\\\\","\\"));}}return result;
    }
    private static String hash(String text){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}}
}
