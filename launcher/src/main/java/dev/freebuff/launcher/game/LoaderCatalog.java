package dev.freebuff.launcher.game;
import java.util.*;
/** Client-side loader identities. Badges never imply every Minecraft version is compatible. */
public final class LoaderCatalog {
 public enum Mode { MANAGED, PROFILE, AGENT, JAR_MOD }
 public record Loader(String id,String title,String color,String symbol,Mode mode){}
 private static final List<Loader> ALL=List.of(
  new Loader("fabric","Fabric","#d8b38d","fabric",Mode.MANAGED),new Loader("forge","Forge","#a8a5f2","forge",Mode.MANAGED),new Loader("neoforge","NeoForge","#f69b62","fox",Mode.MANAGED),
  new Loader("babric","Babric","#9cafbd","fabric",Mode.MANAGED),new Loader("bta-babric","BTA (Babric)","#91d94b","bta",Mode.PROFILE),new Loader("java-agent","Java Agent","#90b8cb","agent",Mode.AGENT),
  new Loader("legacy-fabric","Legacy Fabric","#9daaba","fabric",Mode.MANAGED),new Loader("liteloader","LiteLoader","#66b9e8","feather",Mode.PROFILE),new Loader("modloader","Risugami’s ModLoader","#adbac9","modloader",Mode.JAR_MOD),
  new Loader("nilloader","NilLoader","#f56aa1","nil",Mode.AGENT),new Loader("ornithe","Ornithe","#80d0ef","bird",Mode.MANAGED),new Loader("quilt","Quilt","#c9a1ec","quilt",Mode.MANAGED),new Loader("rift","Rift","#aeb8c9","cube",Mode.PROFILE),new Loader("vanilla","Vanilla","#b9c5b4","cube",Mode.MANAGED));
 public static List<Loader> all(){return ALL;}public static List<String> ids(){return ALL.stream().map(Loader::id).toList();}
 public static String canonical(String id){if(id==null)return "";return switch(id.toLowerCase(Locale.ROOT).strip()){case "legacyfabric","legacy_fabric"->"legacy-fabric";case "bta","btw-babric","btababric"->"bta-babric";case "risugamis-modloader","risugami","jar-mod"->"modloader";case "javaagent","agent"->"java-agent";default->id.toLowerCase(Locale.ROOT).strip();};}
 public static Optional<Loader> find(String id){String key=canonical(id);return ALL.stream().filter(l->l.id().equals(key)).findFirst();}
 public static Loader get(String id){return find(id).orElse(new Loader(canonical(id),id==null?"Unknown":id,"#aeb8c9","cube",Mode.PROFILE));}
 public static boolean known(String id){return find(id).isPresent();}
 public static boolean legacyMinecraft(String mc){if(mc==null)return false;if(mc.startsWith("a")||mc.startsWith("b"))return true;try{String[] p=mc.split("\\.");return p[0].equals("1")&&p.length>1&&Integer.parseInt(p[1])<14;}catch(Exception ignored){return mc!=null&&(mc.startsWith("b")||mc.startsWith("a"));}}
 public static boolean requiresLocal(String id){return get(id).mode()!=Mode.MANAGED;}
 public static boolean compatible(String id,String mc){if(mc==null)return false;id=canonical(id);return switch(id){
  case "babric","bta-babric"->mc.equals("b1.7.3");
  case "rift"->mc.equals("1.13")||mc.equals("1.13.2");
  case "liteloader"->legacyMinecraft(mc)&&mc.startsWith("1.")&&!mc.startsWith("1.13");
  case "modloader"->mc.startsWith("a")||mc.startsWith("b")||mc.matches("1\\.[0-5](\\..*)?");
  default->true;};}
 private LoaderCatalog(){}
}
