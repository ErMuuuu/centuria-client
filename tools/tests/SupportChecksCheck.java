import dev.freebuff.launcher.support.SupportChecks;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
public final class SupportChecksCheck {
 static int checks;static void require(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static void jar(Path file,String name,String text)throws Exception{try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(file))){z.putNextEntry(new ZipEntry(name));z.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));z.closeEntry();}}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("centuria-support-test-");try{
   Path game=root.resolve("game"),mods=game.resolve("mods"),logs=game.resolve("logs");Files.createDirectories(mods);Files.createDirectories(logs);
   jar(mods.resolve("one.jar"),"fabric.mod.json","{\"id\":\"sample\",\"depends\":{\"minecraft\":\"1.21.1\"}}");jar(mods.resolve("two.jar"),"fabric.mod.json","{\"id\":\"sample\"}");jar(mods.resolve("forge.jar"),"META-INF/mods.toml","private-test@example.org");Files.writeString(mods.resolve("broken.jar"),"not zip");
   jar(mods.resolve("range.jar"),"fabric.mod.json","{\"id\":\"ranged\",\"depends\":{\"minecraft\":\">=1.20 <1.22\"}}");
   int[] n=SupportChecks.auditMods(mods,"26.3");require(n[0]==5&&n[1]==1&&n[2]==1&&n[3]==1&&n[4]==1,"Exact duplicate/invalid/loader/version counts; ranges not guessed");
   jar(mods.resolve("trailing.jar"),"fabric.mod.json","{\"id\":\"normalized\",\"depends\":{\"minecraft\":\"26.3.0\"}}");require(SupportChecks.auditMods(mods,"26.3")[4]==1,"Equivalent trailing-zero releases retained");
   jar(mods.resolve("bomb.jar"),"fabric.mod.json"," ".repeat(65537));require(SupportChecks.auditMods(mods,"26.3")[1]==2,"Oversized expanded metadata bounded");
   for(String[] test:new String[][]{{"java.lang.OutOfMemoryError: Java heap space","support.crashMemory"},{"UnsupportedClassVersionError","support.crashJava"},{"ModResolutionException: fail","support.crashMods"},{"GLFW error 65542","support.crashGraphics"},{"Normal clean shutdown","support.crashNone"}})require(SupportChecks.classify(test[0]).equals(test[1]),"Crash category");
   Files.writeString(logs.resolve("latest.log"),"private-test@example.org Bearer very-private-token 203.0.113.20 /private/home/player/accounts.json\nOutOfMemoryError: heap\n");
   Files.createDirectories(game.resolve("config"));Files.writeString(game.resolve("config/centuria-hud.json"),"broken json");
   var report=SupportChecks.inspect(root,game,"26.3","fabric",32L*1024*1024*1024,8192,true,true);String safe=report.safeText();require(safe.contains("support.crashMemory"),"Known crash category retained as a fixed diagnostic code");
   for(String secret:List.of("private-test","very-private-token","203.0.113.20","/private/home",root.toString()))require(!safe.contains(secret),"Report excludes raw logs, identities and paths");
   require(report.checks().stream().anyMatch(c->c.code().equals("settings-centuria-hud")&&c.level()==SupportChecks.Level.WARNING),"Damaged settings detected");require(report.checks().stream().anyMatch(c->c.detail().equals("support.accountTemporary")),"Memory-only account state explained");require(SupportChecks.crashKey(game).equals("support.crashMemory"),"Bounded tail classifies recognized error");
   try{new SupportChecks.Check("account",SupportChecks.Level.INFO,"support.accountMissing","private");throw new AssertionError("String report payload accepted");}catch(IllegalArgumentException expected){checks++;}
   Object[] values={123};var check=new SupportChecks.Check("memory",SupportChecks.Level.INFO,"support.memory",values);values[0]="secret";require(check.values()[0].equals(123),"Diagnostic payload copied");Object[] exposed=check.values();exposed[0]="secret";require(check.values()[0].equals(123),"Diagnostic payload immutable");
   var fresh=SupportChecks.inspect(root,null,null,null,0,1024,false,false);require(fresh.checks().stream().anyMatch(c->c.code().equals("pack")),"Fresh install remains diagnosable");
   require(Files.readString(logs.resolve("latest.log")).contains("very-private-token"),"Read-only inspection leaves source log unchanged");
   System.out.println("PASS: "+checks+" local health, mod metadata, crash hints and credential-free report checks");
  }finally{try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
