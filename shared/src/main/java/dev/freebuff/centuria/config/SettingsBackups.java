package dev.freebuff.centuria.config;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Local, bounded history for Centuria-owned settings only. No account/session files. */
public final class SettingsBackups {
 public static final int LIMIT=262144,KEEP=10;
 private static final Set<String> NAMES=new HashSet<String>(Arrays.asList("centuria-hud.json","centuria-crosshair.json","centuriafeatures.json","centuria-workbench.json","centuria-profiles.json"));
 private SettingsBackups(){}
 public static boolean eligible(Path file){return file!=null&&NAMES.contains(file.getFileName().toString());}
 public static Path directory(Path file)throws IOException{owned(file);return file.toAbsolutePath().normalize().getParent().resolve(".centuria-backups").resolve(file.getFileName().toString());}
 private static void owned(Path file)throws IOException{if(!eligible(file))throw new IOException("Not a Centuria settings file");safe(file);}
 private static void safe(Path file)throws IOException{for(Path p=file.toAbsolutePath().normalize();p!=null;p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("Linked settings paths are not supported");}
 private static void object(byte[] data)throws IOException{try{if(!new JsonParser().parse(new String(data,java.nio.charset.StandardCharsets.UTF_8)).isJsonObject())throw new IOException("Expected a settings object");}catch(RuntimeException invalid){throw new IOException("Invalid settings JSON",invalid);}}
 private static byte[] bytes(Path file)throws IOException{
  safe(file);if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>LIMIT)throw new IOException("Settings file is unavailable or too large");
  try(InputStream in=Files.newInputStream(file,LinkOption.NOFOLLOW_LINKS);ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>LIMIT)throw new IOException("Settings file is too large");out.write(b,0,n);}return out.toByteArray();
  }
 }
 private static void create(Path dir)throws IOException{safe(dir);Files.createDirectories(dir);safe(dir);try{Files.setPosixFilePermissions(dir,java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));}catch(UnsupportedOperationException ignored){/* Windows inherits the user's ACL. */}}
 public static synchronized List<Path> list(Path file)throws IOException{
  Path dir=directory(file);safe(dir);List<Path> found=new ArrayList<Path>();if(!Files.exists(dir,LinkOption.NOFOLLOW_LINKS))return found;
  if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS))throw new IOException("History is not a directory");
  try(DirectoryStream<Path> files=Files.newDirectoryStream(dir,"*.json")){int count=0;for(Path p:files){if(++count>128)throw new IOException("History has too many entries");if(p.getFileName().toString().matches("[0-9]{1,17}-[a-f0-9]{8}\\.json")&&Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))found.add(p);}}
  Collections.sort(found,Collections.reverseOrder());return found;
 }
 public static synchronized Path snapshot(Path file)throws IOException{
  owned(file);if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return null;
  byte[] data=bytes(file);object(data);List<Path> old=list(file);
  if(!old.isEmpty()&&Arrays.equals(data,bytes(old.get(0))))return old.get(0);
  long time=Math.max(System.currentTimeMillis(),old.isEmpty()?0:Long.parseLong(old.get(0).getFileName().toString().split("-")[0])+1);Path dir=directory(file);create(dir);Path target=dir.resolve(time+"-"+UUID.randomUUID().toString().substring(0,8)+".json");atomic(target,data);
  old=list(file);for(int i=KEEP;i<old.size();i++)Files.delete(old.get(i));return target;
 }
 public static synchronized void restore(Path file,Path snapshot)throws IOException{
  owned(file);Path dir=directory(file);safe(dir);Path chosen=snapshot.toAbsolutePath().normalize();
  if(!chosen.getParent().equals(dir)||!list(file).contains(chosen))throw new IOException("Snapshot does not belong to these settings");
  byte[] replacement=bytes(chosen);object(replacement);
  if(Files.exists(file,LinkOption.NOFOLLOW_LINKS)){
   byte[] current=bytes(file);if(Arrays.equals(current,replacement))return;
   boolean valid=true;try{object(current);}catch(IOException invalid){valid=false;}
   if(valid)snapshot(file);else{
    // Preserve damaged current bytes before recovery; never silently erase them.
    create(dir);Path damaged=dir.resolve("corrupt-"+System.currentTimeMillis()+"-"+UUID.randomUUID().toString().substring(0,8)+".bin");atomic(damaged,current);
    List<Path> saved=new ArrayList<Path>();try(DirectoryStream<Path> entries=Files.newDirectoryStream(dir,"corrupt-*.bin")){for(Path p:entries)if(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))saved.add(p);}Collections.sort(saved,Collections.reverseOrder());for(int i=3;i<saved.size();i++)Files.delete(saved.get(i));
   }
  }
  atomic(file,replacement);
 }
 private static void atomic(Path file,byte[] data)throws IOException{
  safe(file);Files.createDirectories(file.getParent());Path tmp=Files.createTempFile(file.getParent(),".centuria-recovery-",".tmp");
  try{Files.write(tmp,data);safe(file);try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException unsupported){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}
 }
}
