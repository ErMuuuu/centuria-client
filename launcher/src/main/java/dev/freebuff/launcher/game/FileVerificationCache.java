package dev.freebuff.launcher.game;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.security.*;
import java.util.*;
import com.sun.jna.platform.win32.*;

/** Session-only receipts: never trust an on-disk cache or size/mtime alone. */
final class FileVerificationCache {
    record Stamp(long size, String modified, String created, Object fileKey, String change) {}
    record Receipt(String algorithm,String digest,Stamp stamp) {}
    interface StampReader { Stamp read(Path file)throws IOException; }
    interface Hasher { String hash(Path file,String algorithm)throws IOException; }
    private final StampReader stamps;
    private final Hasher hasher;
    private final Map<Path,Receipt> receipts=new LinkedHashMap<>(128,0.75f,true){
        protected boolean removeEldestEntry(Map.Entry<Path,Receipt> entry){return size()>4096;}
    };
    private long hashes,bytes;
    FileVerificationCache(){this(FileVerificationCache::stamp,FileVerificationCache::digest);}
    FileVerificationCache(StampReader stamps,Hasher hasher){this.stamps=stamps;this.hasher=hasher;}
    synchronized boolean matches(Path file,String algorithm,String expected,long expectedSize)throws IOException {
        Path key=file.toAbsolutePath().normalize();
        Stamp before;
        try{before=stamps.read(key);}catch(NoSuchFileException missing){receipts.remove(key);return false;}
        long size;
        if(before!=null)size=before.size;
        else{
            if(!Files.isRegularFile(key,LinkOption.NOFOLLOW_LINKS)){receipts.remove(key);return false;}
            size=Files.size(key);
        }
        if(expectedSize>=0&&size!=expectedSize){receipts.remove(key);return false;}
        Receipt known=receipts.get(key);
        if(before!=null&&known!=null&&known.algorithm.equals(algorithm)&&known.digest.equalsIgnoreCase(expected)&&before.equals(known.stamp))return true;
        hashes++;bytes+=size;
        String actual=hasher.hash(key,algorithm);
        Stamp after=stamps.read(key);
        if(before!=null&&!before.equals(after)){receipts.remove(key);throw new IOException("File changed during verification");}
        if(!actual.equalsIgnoreCase(expected)){receipts.remove(key);return false;}
        if(after!=null)receipts.put(key,new Receipt(algorithm,expected.toLowerCase(Locale.ROOT),after));
        return true;
    }
    /** Only called after this process atomically adopts bytes copied from a verified archive. */
    synchronized void adopted(Path file,String algorithm,String digest)throws IOException{
        Stamp value=stamps.read(file);
        if(value!=null)receipts.put(file.toAbsolutePath().normalize(),new Receipt(algorithm,digest,value));
    }
    synchronized long hashCount(){return hashes;}
    synchronized long hashedBytes(){return bytes;}
    static String digest(Path file,String algorithm)throws IOException{
        try(InputStream input=Files.newInputStream(file)){return digest(input,algorithm);}
    }
    static String digest(InputStream input,String algorithm)throws IOException{
        MessageDigest digest=messageDigest(algorithm);byte[] buffer=new byte[64*1024];int count;
        while((count=input.read(buffer))!=-1)digest.update(buffer,0,count);
        return HexFormat.of().formatHex(digest.digest());
    }
    static MessageDigest messageDigest(String algorithm)throws IOException{
        try{return MessageDigest.getInstance(algorithm);}catch(NoSuchAlgorithmException failure){throw new IOException("Missing digest algorithm",failure);}
    }
    static Stamp stamp(Path file)throws IOException{
        if(System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win")){
            try{return WindowsStamp.read(file);}catch(RuntimeException|LinkageError unavailable){return null;}
        }
        BasicFileAttributes first=Files.readAttributes(file,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(!first.isRegularFile()||first.isSymbolicLink()||first.fileKey()==null)return null;
        String change;
        try{change=Files.getAttribute(file,"unix:ctime",LinkOption.NOFOLLOW_LINKS).toString();}
        catch(UnsupportedOperationException|IllegalArgumentException unavailable){return null;}
        BasicFileAttributes last=Files.readAttributes(file,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(first.size()!=last.size()||!first.lastModifiedTime().equals(last.lastModifiedTime())||!first.creationTime().equals(last.creationTime())||!first.fileKey().equals(last.fileKey()))return null;
        return new Stamp(last.size(),last.lastModifiedTime().toString(),last.creationTime().toString(),last.fileKey(),change);
    }
    private static final class WindowsStamp {
        static Stamp read(Path file){
            WinNT.HANDLE handle=Kernel32.INSTANCE.CreateFile(file.toAbsolutePath().toString(),0x80,0x7,null,3,0x00200000,null);
            if(WinBase.INVALID_HANDLE_VALUE.equals(handle))return null;
            try(com.sun.jna.Memory basic=new com.sun.jna.Memory(40);com.sun.jna.Memory id=new com.sun.jna.Memory(24);com.sun.jna.Memory standard=new com.sun.jna.Memory(24)){
                if(!Kernel32.INSTANCE.GetFileInformationByHandleEx(handle,0,basic,new WinDef.DWORD(40))
                        ||!Kernel32.INSTANCE.GetFileInformationByHandleEx(handle,18,id,new WinDef.DWORD(24))
                        ||!Kernel32.INSTANCE.GetFileInformationByHandleEx(handle,1,standard,new WinDef.DWORD(24)))return null;
                long change=basic.getLong(24);
                if(change==0||(basic.getInt(32)&0x410)!=0)return null;
                return new Stamp(standard.getLong(8),Long.toUnsignedString(basic.getLong(16)),Long.toUnsignedString(basic.getLong(0)),HexFormat.of().formatHex(id.getByteArray(0,24)),Long.toUnsignedString(change));
            }finally{Kernel32.INSTANCE.CloseHandle(handle);}
        }
    }
}
