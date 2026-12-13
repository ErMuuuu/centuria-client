package dev.freebuff.launcher.game;
import com.google.gson.*;import dev.freebuff.launcher.config.*;import dev.freebuff.launcher.modpack.*;import dev.freebuff.launcher.util.Json;
import java.io.*;import java.net.*;import java.net.http.*;import java.time.Duration;import java.nio.file.*;import java.security.*;import java.util.*;import java.util.jar.*;import java.util.zip.*;
/** Explicit local runtime inputs. Inspection never loads or executes a supplied class. */
public final class LocalLoaderSupport {
 public static final String DIRECTORY=".centuria-loader";
 private static final long LIMIT=512L*1024*1024;
 public static Path root(LauncherPaths paths,Modpack p){return paths.modpackDir(p.name).resolve(DIRECTORY);}
 public static void install(LauncherPaths paths,Modpack pack,Path input)throws IOException{
  installInto(pack,input,root(paths,pack));
 }
 public static void installInto(Modpack pack,Path input,Path dir)throws IOException{
  if(input==null||!Files.isRegularFile(input,LinkOption.NOFOLLOW_LINKS)||Files.size(input)>LIMIT)throw new IOException("loaders.localRequired");
  safeParents(dir);Files.createDirectories(dir);String mode=LoaderCatalog.get(pack.loader).mode().name();
  if(mode.equals("AGENT")){
   try(JarFile jar=new JarFile(input.toFile())){Manifest m=jar.getManifest();if(m==null||m.getMainAttributes().getValue("Premain-Class")==null)throw new IOException("loaders.invalidAgent");String cp=m.getMainAttributes().getValue("Class-Path");if(cp!=null&&!cp.isBlank())throw new IOException("loaders.agentDependencies");}
   adopt(input,dir.resolve("agent.jar"));Files.writeString(dir.resolve("agent.sha256"),hash(dir.resolve("agent.jar")));return;
  }
  if(mode.equals("JAR_MOD")){
   validateZip(input);adopt(input,dir.resolve("patch.zip"));Files.writeString(dir.resolve("patch.sha256"),hash(dir.resolve("patch.zip")));return;
  }
  if(Files.size(input)>8*1024*1024)throw new IOException("loaders.invalidProfile");
  String sourceHash=hash(input);
  JsonObject profile=Json.parseFile(input).getAsJsonObject();boolean prism=profile.has("components");if(prism)profile=prism(pack,input,profile,dir);else profile.remove("centuriaReplaceLibraries");JsonObject clean=new JsonObject();for(String key:List.of("id","inheritsFrom","mainClass","minecraftArguments","arguments","libraries","javaVersion","assetIndex","centuriaReplaceLibraries"))if(profile.has(key))clean.add(key,profile.get(key).deepCopy());
  if(!clean.has("mainClass")||!clean.get("mainClass").getAsString().matches("[A-Za-z_$][A-Za-z0-9_.$]+"))throw new IOException("loaders.invalidProfile");
  if(clean.has("inheritsFrom")&&!pack.mcVersion.equals(clean.get("inheritsFrom").getAsString()))throw new IOException("loaders.profileVersion");
  if(clean.has("arguments")&&clean.getAsJsonObject("arguments").has("jvm"))for(JsonElement e:clean.getAsJsonObject("arguments").getAsJsonArray("jvm")){
   if(!e.isJsonPrimitive())throw new IOException("loaders.invalidProfile");String value=e.getAsString();if(value.startsWith("-javaagent")||value.startsWith("-agent")||value.startsWith("-XX:On")||value.startsWith("@"))throw new IOException("loaders.invalidProfile");
  }
  List<Path> libraries=new ArrayList<>();for(Path p=input.toAbsolutePath().getParent();p!=null&&libraries.size()<6;p=p.getParent())libraries.add(p.resolve("libraries"));
  if(clean.has("libraries"))for(JsonElement item:clean.getAsJsonArray("libraries")){JsonObject lib=item.getAsJsonObject();Path relative=relative(lib.get("name").getAsString());for(Path libRoot:libraries){Path source=libRoot.resolve(relative);if(Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS)){adopt(source,dir.resolve("libraries").resolve(relative));break;}}}
  JsonObject sums=new JsonObject();Path libDir=dir.resolve("libraries");if(Files.isDirectory(libDir))try(var files=Files.walk(libDir)){for(Path file:files.filter(Files::isRegularFile).toList())sums.addProperty(libDir.relativize(file).toString(),hash(file));}Json.writeFile(dir.resolve("libraries.json"),sums);clean.add("centuriaLocalLibraries",sums);
  if(clean.has("assetIndex")){JsonObject a=clean.getAsJsonObject("assetIndex");if(!a.has("id")||!a.get("id").getAsString().matches("[A-Za-z0-9_.-]{1,100}")||!a.has("sha1")||!a.get("sha1").getAsString().matches("(?i)[a-f0-9]{40}")||!a.has("url"))throw new IOException("loaders.invalidProfile");URI uri=URI.create(a.get("url").getAsString());if(!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)throw new IOException("loaders.invalidProfile");}
  validateArguments(clean);
  Path sourceJar=input.resolveSibling(input.getFileName().toString().replaceFirst("\\.json$",".jar"));if(Files.isRegularFile(sourceJar,LinkOption.NOFOLLOW_LINKS)&&containsGame(sourceJar)){adopt(sourceJar,dir.resolve("client.jar"));Files.writeString(dir.resolve("client.sha256"),hash(dir.resolve("client.jar")));}
  if(!sourceHash.equals(hash(input)))throw new IOException("migration.changed");
  Json.writeFile(dir.resolve("profile.json"),clean);Files.writeString(dir.resolve("profile.sha256"),hash(dir.resolve("profile.json")));
 }
 /** Prepare in isolation; no registry entry exists until all runtime files are copied. */
 public static Modpack preparePack(ModpackManager manager,String name,String mc,String loader,String version,Path input)throws IOException{
  if(name==null||name.isBlank())throw new IOException("error.emptyName");
  Modpack pack=new Modpack(name.trim(),mc,version);pack.loader=LoaderCatalog.canonical(loader);ModLoaderResolver.validatePack(pack);
  Path target=manager.paths().modpackDir(pack.name);if(Files.exists(target,LinkOption.NOFOLLOW_LINKS))throw new IOException("error.duplicateName");
  Files.createDirectories(manager.paths().root());Path scratch=Files.createTempDirectory(manager.paths().root(),"local-loader-");
  try{LauncherPaths staged=new LauncherPaths(scratch);install(staged,pack,input);Files.createDirectories(staged.modpackModsDir(pack.name));safeParents(target);Files.createDirectories(target.getParent());Files.move(staged.modpackDir(pack.name),target);return pack;}
  finally{remove(scratch);}
 }
 private static void remove(Path dir)throws IOException{if(!Files.exists(dir,LinkOption.NOFOLLOW_LINKS))return;try(var files=Files.walk(dir)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 private static JsonObject prism(Modpack pack,Path input,JsonObject manifest,Path dir)throws IOException{
  JsonObject result=new JsonObject();result.addProperty("inheritsFrom",pack.mcVersion);result.addProperty("centuriaReplaceLibraries",true);JsonArray libs=new JsonArray(),game=new JsonArray();
  Path patches=input.getParent().resolve("patches");JsonObject mainJar=null;List<JsonObject> jarMods=new ArrayList<>();boolean minecraft=false;Map<Path,String> patchHashes=new LinkedHashMap<>();
  for(JsonElement component:manifest.getAsJsonArray("components")){
   String uid=component.getAsJsonObject().get("uid").getAsString();if(!uid.matches("[A-Za-z0-9_.-]{1,120}"))throw new IOException("loaders.invalidProfile");Path file=patches.resolve(uid+".json");safeParents(file);
   if(!Files.isRegularFile(file)||Files.size(file)>8*1024*1024)throw new IOException("loaders.missingPatch");patchHashes.put(file,hash(file));JsonObject patch=Json.parseFile(file).getAsJsonObject();
   if(uid.equals("net.minecraft")){minecraft=true;if(!pack.mcVersion.equals(patch.get("version").getAsString()))throw new IOException("loaders.profileVersion");}
   for(String key:List.of("mainClass","minecraftArguments","assetIndex"))if(patch.has(key))result.add(key,patch.get(key).deepCopy());
   if(patch.has("compatibleJavaMajors")){JsonObject java=new JsonObject();java.addProperty("majorVersion",patch.getAsJsonArray("compatibleJavaMajors").get(0).getAsInt());result.add("javaVersion",java);}
   for(String key:List.of("libraries","+libraries"))if(patch.has(key))for(JsonElement lib:patch.getAsJsonArray(key))libs.add(lib.deepCopy());
   if(patch.has("+tweakers"))for(JsonElement tweak:patch.getAsJsonArray("+tweakers")){game.add("--tweakClass");game.add(tweak.deepCopy());}
   if(patch.has("mainJar"))mainJar=patch.getAsJsonObject("mainJar");if(patch.has("jarMods"))for(JsonElement mod:patch.getAsJsonArray("jarMods"))jarMods.add(mod.getAsJsonObject());
  }
  if(!minecraft||mainJar==null)throw new IOException("loaders.invalidProfile");
  List<Path> roots=new ArrayList<>();for(Path ancestor=input.toAbsolutePath().getParent();ancestor!=null&&roots.size()<6;ancestor=ancestor.getParent())roots.add(ancestor.resolve("libraries"));
  for(JsonElement e:libs){JsonObject lib=e.getAsJsonObject();Path rel=relative(lib.get("name").getAsString());boolean local=false;for(Path root:roots){Path source=root.resolve(rel);if(!Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS)&&lib.has("MMC-hint")){String filename=lib.has("MMC-filename")?lib.get("MMC-filename").getAsString():rel.getFileName().toString();if(!filename.matches("[A-Za-z0-9_+ .\\-]+\\.jar"))throw new IOException("loaders.invalidProfile");source=root.resolve(filename);}if(Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS)){adopt(source,dir.resolve("libraries").resolve(rel));local=true;break;}}
   if(lib.has("MMC-hint")&&lib.get("MMC-hint").getAsString().equals("local")&&!local)throw new IOException("loaders.missingLibrary");
  }
  Path client=dir.resolve("client.jar");artifact(mainJar,roots,client);
  for(JsonObject mod:jarMods){Path patch=dir.resolve("jarmod.tmp");try{artifact(mod,roots,patch);mergeJar(client,patch,dir.resolve("merged.jar"));Files.move(dir.resolve("merged.jar"),client,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(patch);}}
  for(var e:patchHashes.entrySet())if(!e.getValue().equals(hash(e.getKey())))throw new IOException("migration.changed");
  Files.writeString(dir.resolve("client.sha256"),hash(client));result.add("libraries",libs);
  if(!game.isEmpty()){JsonArray full=new JsonArray();if(result.has("minecraftArguments"))for(String token:result.get("minecraftArguments").getAsString().split("\\s+"))if(!token.isBlank())full.add(token);for(JsonElement e:game)full.add(e);game=full;JsonObject args=new JsonObject();args.add("game",game);result.add("arguments",args);}return result;
 }
 private static void artifact(JsonObject descriptor,List<Path> roots,Path target)throws IOException{
  Path rel=relative(descriptor.get("name").getAsString());for(Path root:roots){Path file=root.resolve(rel);if(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)){adopt(file,target);return;}}
  if(!descriptor.has("downloads"))throw new IOException("loaders.missingLibrary");JsonObject a=descriptor.getAsJsonObject("downloads").getAsJsonObject("artifact");String sha=a.has("sha1")?a.get("sha1").getAsString():"";URI uri=URI.create(a.get("url").getAsString());
  if(!sha.matches("(?i)[a-f0-9]{40}")||!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)throw new IOException("loaders.invalidProfile");
  try{var response=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build().send(HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(5)).GET().build(),HttpResponse.BodyHandlers.ofInputStream());
   try(var in=response.body()){if(response.statusCode()/100!=2)throw new IOException("loaders.downloadFailed");Files.createDirectories(target.getParent());try(var out=Files.newOutputStream(target)){byte[] buffer=new byte[65536];long total=0;int n;while((n=in.read(buffer))!=-1){if((total+=n)>LIMIT)throw new IOException("loaders.invalidProfile");out.write(buffer,0,n);}}}
   var digest=MessageDigest.getInstance("SHA-1");try(var in=Files.newInputStream(target)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}if(!sha.equalsIgnoreCase(HexFormat.of().formatHex(digest.digest())))throw new IOException("loaders.downloadFailed");
  }catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("loaders.downloadFailed",e);}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
 }
 private static void validateArguments(JsonObject profile)throws IOException{
  // Imported profiles may add tweak classes and game options, never replace the launcher JVM or its classpath.
  if(profile.has("arguments")&&profile.getAsJsonObject("arguments").has("jvm")){
   for(JsonElement e:profile.getAsJsonObject("arguments").getAsJsonArray("jvm")){String v=e.getAsString();if(!v.matches("-D[A-Za-z0-9_.-]+=[A-Za-z0-9_.,:/+ =${}\\-]*")||v.startsWith("-Djava.")||v.startsWith("-Dsun.")||v.startsWith("-Djdk.")||v.startsWith("-Dlog4j"))throw new IOException("loaders.invalidProfile");}
  }
 }
 static JsonObject profile(LauncherPaths paths,Modpack pack)throws IOException{
  Path dir=root(paths,pack),file=dir.resolve("profile.json");verify(file,dir.resolve("profile.sha256"));
  JsonObject profile=Json.parseFile(file).getAsJsonObject();Path libs=dir.resolve("libraries");if(profile.has("centuriaLocalLibraries"))for(var e:profile.getAsJsonObject("centuriaLocalLibraries").entrySet()){Path local=libs.resolve(e.getKey()).normalize();if(!local.startsWith(libs)||!hash(local).equals(e.getValue().getAsString()))throw new IOException("loaders.invalidProfile");}
  if(Files.isDirectory(libs,LinkOption.NOFOLLOW_LINKS))try(var files=Files.walk(libs)){for(var iterator=files.iterator();iterator.hasNext();){Path p=iterator.next();if(Files.isSymbolicLink(p))throw new IOException("loaders.invalidProfile");if(Files.isRegularFile(p))adopt(p,paths.librariesDir().resolve(libs.relativize(p)));}}
  return profile;
 }
 static boolean replacesLibraries(LauncherPaths paths,Modpack pack)throws IOException{if(!ready(paths,pack)||!Files.isRegularFile(root(paths,pack).resolve("profile.json")))return false;Path dir=root(paths,pack);verify(dir.resolve("profile.json"),dir.resolve("profile.sha256"));return Json.parseFile(dir.resolve("profile.json")).getAsJsonObject().has("centuriaReplaceLibraries");}
 static Path client(LauncherPaths paths,Modpack pack,Path vanilla)throws IOException{
  Path dir=root(paths,pack);if(LoaderCatalog.get(pack.loader).mode()==LoaderCatalog.Mode.JAR_MOD){
   Path patch=dir.resolve("patch.zip");verify(patch,dir.resolve("patch.sha256"));String revision=hash(vanilla)+"/"+hash(patch);Path output=dir.resolve("client.jar"),stamp=dir.resolve("patch-result.sha256");
   if(!Files.isRegularFile(output)||!Files.isRegularFile(stamp)||!Files.readString(stamp).equals(revision)){mergeJar(vanilla,patch,output);Files.writeString(stamp,revision);Files.writeString(dir.resolve("client.sha256"),hash(output));}
  }
  if(Files.isRegularFile(dir.resolve("client.jar"))){verify(dir.resolve("client.jar"),dir.resolve("client.sha256"));return dir.resolve("client.jar");}return vanilla;
 }
 static List<String> agents(LauncherPaths paths,Modpack pack)throws IOException{
  if(LoaderCatalog.get(pack.loader).mode()!=LoaderCatalog.Mode.AGENT)return List.of();Path dir=root(paths,pack);verify(dir.resolve("agent.jar"),dir.resolve("agent.sha256"));return List.of("-javaagent:"+dir.resolve("agent.jar").toAbsolutePath());
 }
 public static boolean ready(LauncherPaths paths,Modpack pack){var mode=LoaderCatalog.get(pack.loader).mode();String file=mode==LoaderCatalog.Mode.AGENT?"agent.jar":mode==LoaderCatalog.Mode.JAR_MOD?"patch.zip":"profile.json";return Files.isRegularFile(root(paths,pack).resolve(file),LinkOption.NOFOLLOW_LINKS);}
 static void mergeJar(Path base,Path patch,Path target)throws IOException{
  validateZip(patch);safeParents(target);Files.createDirectories(target.getParent());Path temporary=Files.createTempFile(target.getParent(),"client-patch-",".jar");
  try(ZipFile vanilla=new ZipFile(base.toFile());ZipFile mods=new ZipFile(patch.toFile());ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(temporary))){
   Set<String> names=new HashSet<>();long total=0;for(ZipFile zip:List.of(mods,vanilla))for(var entries=zip.entries();entries.hasMoreElements();){ZipEntry e=entries.nextElement();String name=e.getName();safeEntry(name);if(name.toUpperCase(Locale.ROOT).startsWith("META-INF/")||e.isDirectory()||!names.add(name))continue;total+=e.getSize();if(total>LIMIT)throw new IOException("loaders.invalidProfile");out.putNextEntry(new ZipEntry(name));try(var in=zip.getInputStream(e)){in.transferTo(out);}out.closeEntry();}
  }catch(Throwable failure){Files.deleteIfExists(temporary);throw failure;}
  Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);
 }
 private static void validateZip(Path file)throws IOException{long bytes=0;int count=0;try(ZipFile zip=new ZipFile(file.toFile())){for(var es=zip.entries();es.hasMoreElements();){var e=es.nextElement();safeEntry(e.getName());if(e.getSize()<0||(bytes+=e.getSize())>LIMIT||++count>100000)throw new IOException("loaders.invalidProfile");}}}
 private static void safeEntry(String name)throws IOException{if(name.startsWith("/")||name.contains("\\")||name.contains(":"))throw new IOException("loaders.invalidProfile");for(String p:name.split("/"))if(p.equals("..")||p.equals("."))throw new IOException("loaders.invalidProfile");}
 private static Path relative(String coordinate)throws IOException{
  if(!coordinate.matches("[A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+:[A-Za-z0-9_.+\\-]+(?::[A-Za-z0-9_.-]+)?"))throw new IOException("loaders.invalidProfile");String[] p=coordinate.split(":");Path result=Path.of(p[0].replace('.','/'),p[1],p[2],p[1]+"-"+p[2]+(p.length>3?"-"+p[3]:"")+".jar").normalize();if(result.isAbsolute()||result.startsWith(".."))throw new IOException("loaders.invalidProfile");return result;
 }
 private static boolean containsGame(Path jar)throws IOException{try(ZipFile z=new ZipFile(jar.toFile())){return z.getEntry("net/minecraft/client/Minecraft.class")!=null||z.getEntry("net/minecraft/client/main/Main.class")!=null;}}
 private static void adopt(Path source,Path target)throws IOException{safeParents(source);safeParents(target);if(Files.size(source)>LIMIT)throw new IOException("loaders.invalidProfile");Files.createDirectories(target.getParent());if(Files.isRegularFile(target)&&Files.mismatch(source,target)==-1)return;Path temp=Files.createTempFile(target.getParent(),"loader-file-",".tmp");try{String before=hash(source);Files.copy(source,temp,StandardCopyOption.REPLACE_EXISTING);if(!before.equals(hash(temp))||!before.equals(hash(source)))throw new IOException("migration.changed");Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}}
 private static void verify(Path file,Path sum)throws IOException{safeParents(file);if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||!Files.isRegularFile(sum,LinkOption.NOFOLLOW_LINKS)||!hash(file).equals(Files.readString(sum)))throw new IOException("loaders.localRequired");}
 private static void safeParents(Path file)throws IOException{for(Path p=file.toAbsolutePath();p!=null;p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("loaders.invalidProfile");}
 private static String hash(Path p)throws IOException{try{var d=MessageDigest.getInstance("SHA-256");try(var in=Files.newInputStream(p)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}return HexFormat.of().formatHex(d.digest());}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
 private LocalLoaderSupport(){}
}
