package dev.freebuff.launcher.auth;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Crypt32Util;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;

/** Current-user DPAPI and an owner-only NTFS ACL. No cleartext disk fallback. */
final class DpapiTokenStore implements SecureTokenStore {
    private final Path directory;
    DpapiTokenStore(Path directory){this.directory=directory.toAbsolutePath().normalize();}
    private Path file(String id)throws AuthException{
        try{return directory.resolve(UUID.fromString(id)+".bin");}catch(RuntimeException ex){throw new AuthException(AuthException.Code.STORAGE);}
    }
    private static void requireWindows()throws AuthException{if(!Platform.isWindows())throw new AuthException(AuthException.Code.UNSUPPORTED_OS);}
    /** Reject reparse points before touching a vault; never follow a redirected session path. */
    private static void ordinaryPath(Path path)throws java.io.IOException{
        for(Path part=path;part!=null;part=part.getParent())if(Files.exists(part,LinkOption.NOFOLLOW_LINKS)){
            var attributes=Files.readAttributes(part,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(attributes.isSymbolicLink()||attributes.isOther())throw new java.io.IOException("Unsafe session storage");
        }
    }
    private static void restrict(Path path,boolean directory)throws java.io.IOException{
        var view=Files.getFileAttributeView(path,AclFileAttributeView.class,LinkOption.NOFOLLOW_LINKS);
        if(view==null)throw new java.io.IOException("Private storage permissions unavailable");
        var builder=AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(path.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByName(com.sun.jna.platform.win32.Secur32Util.getUserNameEx(com.sun.jna.platform.win32.Secur32.EXTENDED_NAME_FORMAT.NameSamCompatible))).setPermissions(EnumSet.allOf(AclEntryPermission.class));
        if(directory)builder.setFlags(AclEntryFlag.FILE_INHERIT,AclEntryFlag.DIRECTORY_INHERIT);
        view.setAcl(List.of(builder.build()));
    }
    @Override public byte[] read(String id)throws AuthException{
        requireWindows();Path file=file(id);byte[] encrypted=null;
        try{
            ordinaryPath(file);if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return null;
            restrict(directory,true);restrict(file,false);
            if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>2_000_000)throw new java.io.IOException("Invalid session file");
            encrypted=Files.readAllBytes(file);return Crypt32Util.cryptUnprotectData(encrypted);
        }catch(Exception|LinkageError failure){throw new AuthException(AuthException.Code.STORAGE);}
        finally{if(encrypted!=null)Arrays.fill(encrypted,(byte)0);}
    }
    @Override public void write(String id,byte[] cleartext)throws AuthException{
        requireWindows();Path target=file(id),temporary=null;byte[] protectedBytes=null;
        try{
            ordinaryPath(target);Files.createDirectories(directory);restrict(directory,true);
            protectedBytes=Crypt32Util.cryptProtectData(cleartext);
            temporary=Files.createTempFile(directory,"session-",".tmp");restrict(temporary,false);Files.write(temporary,protectedBytes);
            try{Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception|LinkageError failure){throw new AuthException(AuthException.Code.STORAGE);}
        finally{if(protectedBytes!=null)Arrays.fill(protectedBytes,(byte)0);if(temporary!=null)try{Files.deleteIfExists(temporary);}catch(Exception ignored){}}
    }
    @Override public void delete(String id)throws AuthException{
        requireWindows();try{Path target=file(id);ordinaryPath(target);Files.deleteIfExists(target);}catch(Exception failure){throw new AuthException(AuthException.Code.STORAGE);}
    }
}
