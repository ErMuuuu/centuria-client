package dev.freebuff.launcher.game;

import com.google.gson.*;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.util.*;
import java.io.*;import java.nio.file.*;import java.security.*;import java.util.*;import java.util.concurrent.*;import java.util.function.Consumer;import java.util.zip.*;

/** Official loader metadata and isolated official Forge-family client installation. */
public final class ModLoaderResolver {
    private final LauncherPaths paths;private final FabricResolver fabric;
    private static final Map<String,Object> LOCKS=new ConcurrentHashMap<>();
    public ModLoaderResolver(LauncherPaths paths){this.paths=paths;fabric=new FabricResolver(paths);}
    public static boolean supported(String loader){return LoaderCatalog.known(loader);}
    public static void validatePack(Modpack pack)throws IOException{pack.loader=LoaderCatalog.canonical(pack.loader);if(!supported(pack.loader))throw new IOException("Unsupported mod loader");validate(pack.mcVersion);if(!LoaderCatalog.compatible(pack.loader,pack.mcVersion))throw new IOException("loaders.incompatibleVersion");if(!pack.loader.equals("vanilla"))validate(pack.loaderVersion);}
    public FabricResolver.FabricProfile resolve(Modpack pack,JsonObject vanilla,Consumer<String> progress)throws IOException,InterruptedException{
        validatePack(pack);
        if(pack.loader.equals("vanilla"))return new FabricResolver.FabricProfile(List.of(),vanilla.get("mainClass").getAsString(),vanilla);
        if(pack.loader.equals("fabric")){var p=fabric.resolve(pack.mcVersion,pack.loaderVersion,vanilla);return new FabricResolver.FabricProfile(p.libraries(),p.mainClass(),merge(vanilla,p.mergedJson()));}
        var kind=LoaderCatalog.get(pack.loader);
        if(kind.mode()==LoaderCatalog.Mode.AGENT||kind.mode()==LoaderCatalog.Mode.JAR_MOD){if(!LocalLoaderSupport.ready(paths,pack))throw new IOException("loaders.localRequired");return new FabricResolver.FabricProfile(List.of(),vanilla.get("mainClass").getAsString(),vanilla);}
        String key=paths.root()+"/"+pack.loader+"/"+pack.mcVersion+"/"+pack.loaderVersion;
        synchronized(LOCKS.computeIfAbsent(key,k->new Object())){
            JsonObject child;
            if(LocalLoaderSupport.ready(paths,pack))child=LocalLoaderSupport.profile(paths,pack);
            else if(Set.of("quilt","legacy-fabric","babric","ornithe").contains(pack.loader)){
                Path cache=paths.versionsDir().resolve(pack.mcVersion+"-"+pack.loader+"-"+pack.loaderVersion+".json");
                if(Files.isRegularFile(cache))child=Json.parseFile(cache).getAsJsonObject();else{child=Json.parse(Http.getString(profileUrl(pack))).getAsJsonObject();Json.writeFile(cache,child);}
            }else if(kind.mode()==LoaderCatalog.Mode.PROFILE)child=LocalLoaderSupport.profile(paths,pack);else child=forgeProfile(pack,vanilla,progress);
            if(pack.loader.equals("ornithe")&&child.has("inheritsFrom")&&child.get("inheritsFrom").getAsString().equals(pack.mcVersion+"-vanilla")){child=child.deepCopy();child.addProperty("inheritsFrom",pack.mcVersion);}
            if(child.has("inheritsFrom")&&!pack.mcVersion.equals(child.get("inheritsFrom").getAsString()))throw new IOException("Loader profile targets another Minecraft version");
            JsonObject normalized=child.deepCopy();JsonArray libs=normalized.has("libraries")?normalized.getAsJsonArray("libraries"):new JsonArray();
            JsonArray normalizedLibs=new JsonArray();for(JsonElement e:libs){JsonObject lib=e.getAsJsonObject().deepCopy();if(lib.has("clientreq")&&!lib.get("clientreq").getAsBoolean())continue;normalizeLibrary(lib,pack.loader);normalizedLibs.add(lib);}normalized.add("libraries",normalizedLibs);
            List<Path> extra=new LibraryResolver(paths).resolve(normalized,pack.mcVersion);
            return new FabricResolver.FabricProfile(extra,child.get("mainClass").getAsString(),merge(vanilla,child));
        }
    }
    static String profileUrl(Modpack pack)throws IOException{validatePack(pack);String base=switch(pack.loader){case "quilt"->"https://meta.quiltmc.org/v3/versions/loader/";case "legacy-fabric"->"https://meta.legacyfabric.net/v2/versions/loader/";case "babric"->"https://meta.babric.glass-launcher.net/v2/versions/loader/";case "ornithe"->"https://meta.ornithemc.net/v3/versions/fabric-loader/";default->throw new IOException("Unknown metadata provider");};return base+pack.mcVersion+"/"+pack.loaderVersion+"/profile/json";}
    private JsonObject forgeProfile(Modpack pack,JsonObject vanilla,Consumer<String> progress)throws IOException,InterruptedException{
        Path root=paths.root().resolve("loader-installs").resolve(pack.loader+"-"+pack.mcVersion+"-"+pack.loaderVersion);Files.createDirectories(root);rejectLinks(root);
        try(var channel=java.nio.channels.FileChannel.open(root.resolve(".install.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS);var lock=channel.lock()){
            return forgeProfileLocked(pack,vanilla,progress,root);
        }
    }
    private JsonObject forgeProfileLocked(Modpack pack,JsonObject vanilla,Consumer<String> progress,Path root)throws IOException,InterruptedException{
        Path profile=root.resolve("centuria-profile.json"),ready=root.resolve("complete.sha256"),installer=root.resolve("installer.jar");
        if(Files.isRegularFile(profile)&&Files.isRegularFile(ready)&&Files.isRegularFile(installer)&&Files.readString(ready).equals(hash(installer,"SHA-256"))){
            try{JsonObject cached=Json.parseFile(profile).getAsJsonObject();if(installedLibrariesPresent(cached))return cached;}catch(IOException|RuntimeException invalid){Files.deleteIfExists(ready);}
        }
        String url=installerUrl(pack);progress.accept("Downloading official "+pack.loader+" installer");String expected=Http.getString(url+".sha1").trim();if(!expected.matches("(?i)[0-9a-f]{40}"))throw new IOException("Invalid loader checksum");
        if(!Files.isRegularFile(installer)||!expected.equalsIgnoreCase(hash(installer,"SHA-1"))){Http.downloadToFile(url,installer,null);if(!expected.equalsIgnoreCase(hash(installer,"SHA-1"))){Files.deleteIfExists(installer);throw new IOException("Loader installer checksum mismatch");}}
        JsonObject install,child;try(ZipFile zip=new ZipFile(installer.toFile())){
            install=readJson(zip,"install_profile.json");if(install.has("minecraft")&&!pack.mcVersion.equals(install.get("minecraft").getAsString()))throw new IOException("Installer targets another Minecraft version");
            if(install.has("versionInfo")){
                child=install.getAsJsonObject("versionInfo");extractMaven(zip);
                JsonObject legacy=install.getAsJsonObject("install");if(legacy!=null&&legacy.has("path")&&legacy.has("filePath")){Path output=mavenPath(legacy.get("path").getAsString());extract(zip,legacy.get("filePath").getAsString(),output);}
            }else{
                String name=install.has("json")?install.get("json").getAsString():"/version.json";child=readJson(zip,name.replaceFirst("^/",""));
                Path versionDir=root.resolve("versions").resolve(pack.mcVersion);Files.createDirectories(versionDir);Json.writeFile(versionDir.resolve(pack.mcVersion+".json"),vanilla);
                Path client=paths.versionsDir().resolve(pack.mcVersion).resolve(pack.mcVersion+".jar");if(!Files.isRegularFile(client))throw new IOException("Vanilla client must be prepared before loader installation");
                Path staged=versionDir.resolve(pack.mcVersion+".jar");if(!Files.isRegularFile(staged)||Files.mismatch(client,staged)!=-1)Files.copy(client,staged,StandardCopyOption.REPLACE_EXISTING);
                Path launcher=root.resolve("launcher_profiles.json");if(!Files.exists(launcher))Files.writeString(launcher,"{\"profiles\":{}}");Files.createDirectories(root.resolve("home"));
                int major=Math.max(17,new JavaRuntimes(paths).requiredMajor(vanilla,pack.mcVersion));String java=new JavaRuntimes(paths).ensure(major,progress);
                progress.accept("Installing "+pack.loader+" client processors");runInstaller(java,installer,root,progress);
                Path generated=root.resolve("versions").resolve(child.get("id").getAsString()).resolve(child.get("id").getAsString()+".json");
                if(!generated.normalize().startsWith(root)||!Files.isRegularFile(generated))throw new IOException("Installer did not produce a client profile");
                adoptLibraries(root.resolve("libraries"));
            }
        }
        JsonObject normalized=child.deepCopy();for(JsonElement e:normalized.getAsJsonArray("libraries"))normalizeLibrary(e.getAsJsonObject(),pack.loader);new LibraryResolver(paths).resolve(normalized,pack.mcVersion);
        if(!installedLibrariesPresent(child))throw new IOException("Loader installation is incomplete");Json.writeFile(profile,child);Files.writeString(ready,hash(installer,"SHA-256"));return child;
    }
    static void runInstaller(String java,Path installer,Path root,Consumer<String> progress)throws IOException,InterruptedException{
        var builder=new ProcessBuilder(java,"-Xmx768M","-Djava.awt.headless=true","-Duser.home="+root.resolve("home"),"-jar",installer.toAbsolutePath().toString(),"--installClient",root.toAbsolutePath().toString());builder.directory(root.toFile());builder.redirectErrorStream(true);
        for(String key:List.of("JAVA_TOOL_OPTIONS","_JAVA_OPTIONS","JDK_JAVA_OPTIONS","_JPACKAGE_LAUNCHER","LD_LIBRARY_PATH"))builder.environment().remove(key);
        Process process=builder.start();Thread pump=new Thread(()->{try(var lines=new BufferedReader(new InputStreamReader(process.getInputStream()));var log=Files.newBufferedWriter(root.resolve("installer.log"))){String line;int count=0;while((line=lines.readLine())!=null){log.write(line);log.newLine();if(++count%300==0)progress.accept("Preparing mod loader files…");}}catch(IOException ignored){}},"centuria-loader-output");pump.setDaemon(true);pump.start();
        try{if(!process.waitFor(12,TimeUnit.MINUTES))throw new IOException("Loader installer timed out");pump.join(3000);if(process.exitValue()!=0)throw new IOException("Official loader installer failed (see loader-installs installer.log)");}
        catch(InterruptedException cancelled){Thread.currentThread().interrupt();throw cancelled;}
        finally{if(process.isAlive()){boolean interrupted=Thread.interrupted();var descendants=process.descendants().toList();descendants.forEach(ProcessHandle::destroy);process.destroy();try{if(!process.waitFor(2,TimeUnit.SECONDS)){descendants.forEach(ProcessHandle::destroyForcibly);process.destroyForcibly();}}catch(InterruptedException cancelled){interrupted=true;descendants.forEach(ProcessHandle::destroyForcibly);process.destroyForcibly();}finally{if(interrupted)Thread.currentThread().interrupt();}}}
    }
    static String installerUrl(Modpack p)throws IOException{
        validate(p.mcVersion);validate(p.loaderVersion);String v=p.loaderVersion.replaceFirst("^(?:forge|neoforge)-","");
        if(p.loader.equals("forge")){if(!v.startsWith(p.mcVersion+"-"))v=p.mcVersion+"-"+v;return "https://maven.minecraftforge.net/net/minecraftforge/forge/"+v+"/forge-"+v+"-installer.jar";}
        if(p.loader.equals("neoforge")){if(p.mcVersion.equals("1.20.1")){if(!v.startsWith("1.20.1-"))v="1.20.1-"+v;return "https://maven.neoforged.net/releases/net/neoforged/forge/"+v+"/forge-"+v+"-installer.jar";}return "https://maven.neoforged.net/releases/net/neoforged/neoforge/"+v+"/neoforge-"+v+"-installer.jar";}
        throw new IOException("Not a Forge installer family");
    }
    static JsonObject merge(JsonObject vanilla,JsonObject loader){
        JsonObject out=vanilla.deepCopy();for(var e:loader.entrySet())if(!Set.of("arguments","libraries","inheritsFrom").contains(e.getKey()))out.add(e.getKey(),e.getValue().deepCopy());
        JsonObject args=vanilla.has("arguments")?vanilla.getAsJsonObject("arguments").deepCopy():new JsonObject();if(!args.has("game")&&vanilla.has("minecraftArguments")){boolean full=loader.has("arguments")&&loader.getAsJsonObject("arguments").has("game")&&loader.getAsJsonObject("arguments").getAsJsonArray("game").toString().contains("${auth_player_name}");if(!full){JsonArray game=new JsonArray();String legacy=loader.has("minecraftArguments")?loader.get("minecraftArguments").getAsString():vanilla.get("minecraftArguments").getAsString();for(String token:legacy.split("\\s+"))if(!token.isBlank())game.add(token);args.add("game",game);}}if(loader.has("arguments"))for(var e:loader.getAsJsonObject("arguments").entrySet()){JsonArray combined=args.has(e.getKey())?args.getAsJsonArray(e.getKey()).deepCopy():new JsonArray();for(JsonElement value:e.getValue().getAsJsonArray())combined.add(value.deepCopy());args.add(e.getKey(),combined);}if(args.size()>0)out.add("arguments",args);
        JsonArray libs=new JsonArray();if(!loader.has("centuriaReplaceLibraries")&&vanilla.has("libraries"))for(JsonElement l:vanilla.getAsJsonArray("libraries"))libs.add(l.deepCopy());if(loader.has("libraries"))for(JsonElement l:loader.getAsJsonArray("libraries"))libs.add(l.deepCopy());out.add("libraries",libs);return out;
    }
    private boolean installedLibrariesPresent(JsonObject profile)throws IOException{
        if(!profile.has("libraries"))return false;for(JsonElement e:profile.getAsJsonArray("libraries")){JsonObject lib=e.getAsJsonObject();if(lib.has("clientreq")&&!lib.get("clientreq").getAsBoolean())continue;Path file=mavenPath(lib.get("name").getAsString());if(!Files.isRegularFile(file)||Files.size(file)==0)return false;}return true;
    }
    private void normalizeLibrary(JsonObject lib,String loader)throws IOException{
        if(lib.has("downloads")&&lib.getAsJsonObject("downloads").has("classifiers")&&!lib.getAsJsonObject("downloads").has("artifact"))return;if(lib.has("natives")&&!lib.has("downloads")){String name=lib.get("name").getAsString();JsonObject classifiers=new JsonObject();for(var e:lib.getAsJsonObject("natives").entrySet()){String classifier=e.getValue().getAsString().replace("${arch}",dev.freebuff.launcher.util.Os.current().bits());String rel=paths.librariesDir().relativize(mavenPath(name+":"+classifier)).toString().replace('\\','/');JsonObject a=new JsonObject();a.addProperty("path",rel);a.addProperty("url",https(lib.get("url").getAsString())+rel);classifiers.add(classifier,a);}JsonObject d=new JsonObject();d.add("classifiers",classifiers);lib.add("downloads",d);return;}if(lib.has("downloads")&&lib.getAsJsonObject("downloads").has("artifact")){JsonObject artifact=lib.getAsJsonObject("downloads").getAsJsonObject("artifact");if(!artifact.has("path"))artifact.addProperty("path",paths.librariesDir().relativize(mavenPath(lib.get("name").getAsString())).toString().replace('\\','/'));if(artifact.has("url")&&!artifact.get("url").getAsString().isBlank())artifact.addProperty("url",https(artifact.get("url").getAsString()));return;}String name=lib.get("name").getAsString();Path path=mavenPath(name);String relative=paths.librariesDir().relativize(path).toString().replace('\\','/');
        String repo=lib.has("url")?lib.get("url").getAsString():name.startsWith("net.minecraftforge:")?"https://maven.minecraftforge.net/":name.startsWith("net.neoforged:")?"https://maven.neoforged.net/releases/":loader.equals("quilt")?"https://maven.quiltmc.org/repository/release/":"https://libraries.minecraft.net/";
        repo=https(repo);if(!repo.endsWith("/"))repo+="/";JsonObject artifact=new JsonObject();artifact.addProperty("path",relative);artifact.addProperty("url",repo+relative);if(lib.has("sha1"))artifact.add("sha1",lib.get("sha1"));if(lib.has("checksums"))for(JsonElement checksum:lib.getAsJsonArray("checksums"))if(checksum.getAsString().matches("(?i)[a-f0-9]{40}")){artifact.addProperty("sha1",checksum.getAsString());break;}JsonObject downloads=lib.has("downloads")?lib.getAsJsonObject("downloads"):new JsonObject();downloads.add("artifact",artifact);lib.add("downloads",downloads);
    }
    private static String https(String url)throws IOException{try{var uri=java.net.URI.create(url);if(uri.getUserInfo()!=null||uri.getHost()==null)throw new IllegalArgumentException();if("http".equals(uri.getScheme()))return "https"+url.substring(4);if(!"https".equals(uri.getScheme()))throw new IllegalArgumentException();return url;}catch(IllegalArgumentException invalid){throw new IOException("Invalid loader repository URL");}}
    private Path mavenPath(String coordinate)throws IOException{
        if(!coordinate.matches("[A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+:[A-Za-z0-9_.+\\-]+(?::[A-Za-z0-9_.-]+)?(?:@[A-Za-z0-9]+)?"))throw new IOException("Invalid Maven coordinate");String[] ext=coordinate.split("@"),p=ext[0].split(":");String rel=p[0].replace('.','/')+"/"+p[1]+"/"+p[2]+"/"+p[1]+"-"+p[2]+(p.length==4?"-"+p[3]:"")+"."+(ext.length>1?ext[1]:"jar");Path root=paths.librariesDir().toAbsolutePath().normalize(),file=root.resolve(rel).normalize();if(!file.startsWith(root)||file.equals(root))throw new IOException("Invalid library path");return file;
    }
    private void extractMaven(ZipFile zip)throws IOException{for(var entries=zip.entries();entries.hasMoreElements();){ZipEntry e=entries.nextElement();if(!e.isDirectory()&&e.getName().startsWith("maven/")){Path root=paths.librariesDir().toAbsolutePath().normalize(),target=root.resolve(e.getName().substring(6)).normalize();if(!target.startsWith(root))throw new IOException("Invalid embedded Maven path");extract(zip,e.getName(),target);}}}
    private static void extract(ZipFile zip,String entry,Path target)throws IOException{ZipEntry e=zip.getEntry(entry);if(e==null)throw new IOException("Installer resource missing");rejectLinks(target.getParent());Files.createDirectories(target.getParent());try(var in=zip.getInputStream(e)){Files.copy(in,target,StandardCopyOption.REPLACE_EXISTING);}}
    private void adoptLibraries(Path source)throws IOException{if(!Files.isDirectory(source))throw new IOException("Installer libraries missing");try(var tree=Files.walk(source)){for(var it=tree.iterator();it.hasNext();){Path file=it.next();if(Files.isSymbolicLink(file))throw new IOException("Symlink in loader libraries");if(!Files.isRegularFile(file))continue;Path target=paths.librariesDir().resolve(source.relativize(file));rejectLinks(target);Files.createDirectories(target.getParent());if(!Files.isRegularFile(target)||Files.mismatch(file,target)!=-1){Path temp=Files.createTempFile(target.getParent(),"loader-",".tmp");try{Files.copy(file,temp,StandardCopyOption.REPLACE_EXISTING);Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}}}}}
    private static JsonObject readJson(ZipFile zip,String name)throws IOException{ZipEntry e=zip.getEntry(name);if(e==null||e.getSize()>8*1024*1024)throw new IOException("Invalid installer profile");try(var in=zip.getInputStream(e)){return JsonParser.parseString(new String(in.readNBytes(8*1024*1024+1),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}}
    private static String hash(Path file,String algorithm)throws IOException{try{MessageDigest digest=MessageDigest.getInstance(algorithm);try(var in=Files.newInputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}return HexFormat.of().formatHex(digest.digest());}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}}
    private static void rejectLinks(Path path)throws IOException{for(Path p=path.toAbsolutePath();p!=null;p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("Symlink in loader installation path");}
    private static void validate(String version)throws IOException{if(version==null||!version.matches("[A-Za-z0-9][A-Za-z0-9._+\\-]{0,119}"))throw new IOException("Invalid loader version");}
}
