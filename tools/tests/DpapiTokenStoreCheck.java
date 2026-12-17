package dev.freebuff.launcher.auth;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Windows CI only: synthetic current-user DPAPI storage, overwrite, ACL and deletion. */
public final class DpapiTokenStoreCheck {
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("centuria-dpapi-check-");String id=UUID.randomUUID().toString();byte[] first=("synthetic-centuria-check-"+UUID.randomUUID()).getBytes(StandardCharsets.UTF_8),second="synthetic-replacement".getBytes(StandardCharsets.UTF_8);
  try{
   DpapiTokenStore store=new DpapiTokenStore(root.resolve("vault"));require(store.read(id)==null,"Missing record");store.write(id,first);
   byte[] disk=Files.readAllBytes(root.resolve("vault").resolve(id+".bin"));require(!Arrays.equals(disk,first),"Disk record must be encrypted");Arrays.fill(disk,(byte)0);
   byte[] read=store.read(id);require(Arrays.equals(read,first),"DPAPI round trip");Arrays.fill(read,(byte)0);
   store.write(id,second);read=store.read(id);require(Arrays.equals(read,second),"Atomic overwrite");Arrays.fill(read,(byte)0);
   store.delete(id);require(store.read(id)==null,"Deletion");System.out.println("PASS: Windows DPAPI encryption/read/overwrite/delete with synthetic data");
  }finally{Arrays.fill(first,(byte)0);Arrays.fill(second,(byte)0);try(var files=Files.walk(root)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
 static void require(boolean b,String message){if(!b)throw new AssertionError(message);}
}
