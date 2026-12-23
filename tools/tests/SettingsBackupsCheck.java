import dev.freebuff.centuria.config.SettingsBackups;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class SettingsBackupsCheck {
 static int checks;static void require(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}interface Action{void run()throws Exception;}static void rejects(Action a)throws Exception{try{a.run();throw new AssertionError("Expected refusal");}catch(java.io.IOException expected){checks++;}}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("centuria-history-test-");try{
   for(String name:List.of("centuria-hud.json","centuria-crosshair.json","centuriafeatures.json","centuria-workbench.json","centuria-profiles.json"))require(SettingsBackups.eligible(root.resolve(name)),"Owned settings");
   Path account=root.resolve("accounts.json");Files.writeString(account,"{\"token\":\"private-test-value\"}");rejects(()->SettingsBackups.snapshot(account));require(Files.readString(account).contains("private-test-value"),"Accounts untouched");
   Path file=root.resolve("centuria-hud.json");require(SettingsBackups.snapshot(file)==null&&SettingsBackups.list(file).isEmpty(),"Fresh settings create no history");
   for(int i=0;i<16;i++){Files.writeString(file,"{\"revision\":"+i+"}");SettingsBackups.snapshot(file);require(SettingsBackups.list(file).size()<=10,"History bounded");}
   var history=SettingsBackups.list(file);require(history.size()==10,"Last ten retained");require(Files.readString(history.get(0)).contains(":15}"),"Latest revision retained");Path same=SettingsBackups.snapshot(file);require(same.equals(history.get(0))&&SettingsBackups.list(file).size()==10,"Duplicate snapshot suppressed");
   Path chosen=history.get(history.size()-1);String saved=Files.readString(chosen);Files.writeString(file,"{\"revision\":99}");SettingsBackups.restore(file,chosen);require(Files.readString(file).equals(saved),"Old snapshot restored even when retention rotates");Path undo=SettingsBackups.list(file).stream().filter(p->{try{return Files.readString(p).contains(":99}");}catch(Exception e){return false;}}).findFirst().orElseThrow();SettingsBackups.restore(file,undo);require(Files.readString(file).contains(":99}"),"Restore is undoable");
   Path good=SettingsBackups.list(file).get(0);Files.writeString(file,"damaged current bytes");SettingsBackups.restore(file,good);require(Files.readString(file).equals(Files.readString(good)),"Damaged active settings recovered");try(var files=Files.list(SettingsBackups.directory(file))){require(files.anyMatch(p->{try{return p.toString().endsWith(".bin")&&Files.readString(p).equals("damaged current bytes");}catch(Exception e){return false;}}),"Damaged current bytes preserved");}
   String current=Files.readString(file);Path wrong=root.resolve("centuria-crosshair.json");Files.writeString(wrong,"{}");Path other=SettingsBackups.snapshot(wrong);rejects(()->SettingsBackups.restore(file,other));require(Files.readString(file).equals(current),"Cross-component restore refused");
   Files.writeString(good,"not json");rejects(()->SettingsBackups.restore(file,good));require(Files.readString(file).equals(current),"Malformed snapshot cannot overwrite current settings");
   Files.write(file,new byte[SettingsBackups.LIMIT+1]);rejects(()->SettingsBackups.snapshot(file));rejects(()->SettingsBackups.restore(file,other));Path valid=SettingsBackups.list(file).stream().filter(p->!p.equals(good)).findFirst().orElseThrow();rejects(()->SettingsBackups.restore(file,valid));require(Files.size(file)==SettingsBackups.LIMIT+1,"Oversized current file preserved");
   Files.writeString(file,"[]");rejects(()->SettingsBackups.snapshot(file));
   try{Path link=root.resolve("linked");Files.createSymbolicLink(link,root);rejects(()->SettingsBackups.snapshot(link.resolve("centuria-hud.json")));}catch(UnsupportedOperationException|java.nio.file.FileSystemException unsupported){System.out.println("Symlink creation unavailable on this test host; remaining cases still run.");}
   require(Files.readString(account).contains("private-test-value"),"No credential file read or modified by recovery");
   Path pack=root.resolve("launcher-pack");Path flags=pack.resolve("config/centuriafeatures.json");
   dev.freebuff.launcher.game.CenturiaFeaturesConfig.write(pack,"togglesprint",true);require(Files.readString(flags).contains("toggleSprint"),"Launcher updates runtime alias");
   dev.freebuff.launcher.game.CenturiaFeaturesConfig.write(pack,"fullbright",true);require(SettingsBackups.list(flags).size()==1,"Launcher feature save creates history");
   String before=Files.readString(flags);rejects(()->dev.freebuff.launcher.game.CenturiaFeaturesConfig.write(pack,"unknown",true));require(Files.readString(flags).equals(before),"Unknown feature does not alter settings");
   Files.writeString(flags,"broken launcher JSON");rejects(()->dev.freebuff.launcher.game.CenturiaFeaturesConfig.write(pack,"fullbright",false));require(Files.readString(flags).equals("broken launcher JSON"),"Launcher preserves damaged config and reports save failure");
   System.out.println("PASS: "+checks+" bounded settings history, retention, deduplication, recovery, undo and private-file exclusion checks");
  }finally{try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
