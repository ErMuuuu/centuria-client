package dev.freebuff.launcher.support;

import com.google.gson.*;
import dev.freebuff.launcher.game.LoaderCatalog;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Read-only local checks. Reports contain fixed codes and numeric data, never raw logs or identities. */
public final class SupportChecks {
 public enum Level { OK,INFO,WARNING }
 public record Check(String code,Level level,String detail,Object... values){
  public Check {if(code==null||!code.matches("[a-z0-9-]{1,80}")||level==null||detail==null||!detail.matches("support\\.[A-Za-z]+"))throw new IllegalArgumentException("Invalid diagnostic item");values=values.clone();for(Object v:values)if(!(v instanceof Integer)&&!(v instanceof Long))throw new IllegalArgumentException("Only numeric diagnostic values are allowed");}
  @Override public Object[] values(){return values.clone();}
 }
 public record Report(List<Check> checks){
  public Report{checks=List.copyOf(checks);}
  public String safeText(){StringBuilder s=new StringBuilder("Centuria diagnostic report / schema 1\n");String version=dev.freebuff.launcher.update.UpdateService.currentVersion();s.append("Client version: ").append(version!=null&&version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")?version:"development").append('\n');s.append("Launcher Java: ").append(Runtime.version().feature()).append('\n');String os=System.getProperty("os.name","").toLowerCase(Locale.ROOT);s.append("Platform: ").append(os.contains("win")?"Windows":os.contains("mac")?"macOS":os.contains("linux")?"Linux":"Other").append('\n');for(Check c:checks){s.append(c.level()).append(' ').append(c.code()).append(' ').append(c.detail());for(Object v:c.values())if(v instanceof Number)s.append(' ').append(v);s.append('\n');}return s.append("No raw logs, account identifiers, paths, server addresses or settings are included.\n").toString();}
 }
 private SupportChecks(){}
 public static Report inspect(Path root,Path game,String mc,String loader,long ram,int heap,boolean account,boolean temporary)throws IOException{
  List<Check> checks=new ArrayList<>();checks.add(new Check("java",Runtime.version().feature()>=21?Level.OK:Level.WARNING,"support.java",Runtime.version().feature()));
  checks.add(new Check("account",account&&!temporary?Level.OK:Level.INFO,account?(temporary?"support.accountTemporary":"support.accountSelected"):"support.accountMissing"));
  checks.add(new Check("memory",ram>0&&heap*1048576L<=ram*3/4?Level.OK:Level.WARNING,ram>0?"support.memory":"support.memoryUnknown",heap,ram/1048576L));
  Path existing=root.toAbsolutePath().normalize();while(existing!=null&&!Files.exists(existing))existing=existing.getParent();
  if(existing!=null){long free=Files.getFileStore(existing).getUsableSpace()/1048576L;checks.add(new Check("disk",free>=2048?Level.OK:Level.WARNING,"support.disk",free));checks.add(new Check("write",Files.isWritable(existing)?Level.OK:Level.WARNING,Files.isWritable(existing)?"support.writable":"support.readOnly"));}
  if(game==null){checks.add(new Check("pack",Level.INFO,"support.choosePack"));return new Report(checks);}
  checks.add(new Check("loader",LoaderCatalog.compatible(loader,mc)?Level.OK:Level.WARNING,LoaderCatalog.compatible(loader,mc)?"support.loaderOk":"support.loaderMismatch"));
  if("fabric".equals(loader)){int[] counts=auditMods(game.resolve("mods"),mc);boolean bad=counts[1]+counts[2]+counts[3]+counts[4]>0;checks.add(new Check("mods",bad?Level.WARNING:Level.OK,"support.mods",counts[0],counts[1],counts[2],counts[3],counts[4]));if(counts[5]>0)checks.add(new Check("mods-limited",Level.INFO,"support.modLimit"));}
  for(String name:List.of("centuria-hud.json","centuria-crosshair.json","centuriafeatures.json","centuria-workbench.json","centuria-profiles.json")){
   Path f=game.resolve("config").resolve(name);if(!Files.exists(f,LinkOption.NOFOLLOW_LINKS))continue;
   boolean valid=true;try{object(f);}catch(Exception invalid){valid=false;}checks.add(new Check("settings-"+name.substring(0,name.length()-5),valid?Level.OK:Level.WARNING,valid?"support.settingsOk":"support.settingsInvalid"));
  }
  String crash=crashKey(game);checks.add(new Check("last-log",crash.equals("support.crashNone")?Level.INFO:Level.WARNING,crash));return new Report(checks);
 }
 public static int[] auditMods(Path mods,String mc)throws IOException{
  int[] n=new int[6];Set<String> ids=new HashSet<>();if(!Files.isDirectory(mods,LinkOption.NOFOLLOW_LINKS))return n;
  try(DirectoryStream<Path> files=Files.newDirectoryStream(mods,"*.jar")){
   for(Path p:files){if(n[0]>=400){n[5]++;break;}n[0]++;
    if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>512L*1024*1024){n[1]++;continue;}
    try(ZipFile zip=new ZipFile(p.toFile())){
     ZipEntry entry=zip.getEntry("fabric.mod.json");
     if(entry==null){if(zip.getEntry("META-INF/mods.toml")!=null||zip.getEntry("META-INF/neoforge.mods.toml")!=null)n[3]++;continue;}
     JsonObject meta;try(InputStream in=zip.getInputStream(entry)){byte[] bytes=in.readNBytes(65537);if(bytes.length>65536)throw new IOException();meta=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();}
     String id=meta.get("id").getAsString();if(!id.matches("[a-z][a-z0-9_-]{1,63}"))throw new IOException();if(!ids.add(id))n[2]++;
     if(meta.has("depends")&&meta.get("depends").isJsonObject()){
      JsonElement v=meta.getAsJsonObject("depends").get("minecraft");if(v!=null&&v.isJsonPrimitive()&&v.getAsJsonPrimitive().isString()){
       String exact=v.getAsString();if(exact.matches("[0-9]{1,4}(\\.[0-9]{1,4}){1,2}")&&mc!=null&&mc.matches("[0-9]{1,4}(\\.[0-9]{1,4}){1,2}")&&!normalized(exact).equals(normalized(mc)))n[4]++;
      }
     }
    }catch(Exception invalid){n[1]++;}
   }
  }return n;
 }
 private static List<Integer> normalized(String v){List<Integer> n=new ArrayList<>();for(String s:v.split("\\."))n.add(Integer.parseInt(s));while(n.size()<3)n.add(0);return n;}
 private static JsonObject object(Path p)throws IOException{if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.size(p)>262144)throw new IOException();try(InputStream in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS)){byte[] bytes=in.readNBytes(262145);if(bytes.length>262144)throw new IOException();return JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();}}
 public static String classify(String text){
  if(text==null||text.isBlank())return "support.crashNone";
  if(text.contains("OutOfMemoryError")||text.contains("Java heap space"))return "support.crashMemory";
  if(text.contains("UnsupportedClassVersionError"))return "support.crashJava";
  if(text.contains("Incompatible mod set")||text.contains("incompatible mod set")||text.contains("ModResolutionException"))return "support.crashMods";
  if(text.contains("GLFW error 65542")||text.contains("No available graphics backend")||text.contains("Failed to create window"))return "support.crashGraphics";
  return "support.crashNone";
 }
 public static String crashKey(Path game){try{return classify(tail(game.resolve("logs/latest.log")));}catch(Exception unavailable){return "support.crashUnreadable";}}
 private static String tail(Path path)throws IOException{
  if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))return "";
  if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException();
  try(SeekableByteChannel c=Files.newByteChannel(path,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){c.position(Math.max(0,c.size()-196608));ByteBuffer b=ByteBuffer.allocate(196608);while(b.hasRemaining()&&c.read(b)>0){}return new String(b.array(),0,b.position(),StandardCharsets.UTF_8);}
 }
}
