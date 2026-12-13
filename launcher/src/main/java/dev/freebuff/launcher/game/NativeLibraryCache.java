package dev.freebuff.launcher.game;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Verified native outputs shared by vanilla and Fabric, with one last-wins launch plan. */
final class NativeLibraryCache {
    private static final ThreadLocal<Scope> ACTIVE=new ThreadLocal<>();
    private static final FileVerificationCache OUTPUTS=new FileVerificationCache();
    private static final Map<Path,Plan> PLANS=new LinkedHashMap<>(32,0.75f,true){
        protected boolean removeEldestEntry(Map.Entry<Path,Plan> entry){return size()>128;}
    };
    private static long plansBuilt,writes,bytesWritten;
    private record Plan(FileVerificationCache.Stamp stamp,List<Entry> entries) {}
    private static final class Entry {
        final Path archive;final String zipName,name;final long size,crc;String digest;
        Entry(Path archive,ZipEntry entry,String name){this.archive=archive;this.zipName=entry.getName();this.name=name;this.size=entry.getSize();this.crc=entry.getCrc();}
        String digest()throws IOException{
            if(digest==null)try(ZipFile zip=new ZipFile(archive.toFile());InputStream input=zip.getInputStream(zip.getEntry(zipName))){
                MessageDigest hash=FileVerificationCache.messageDigest("SHA-256");CRC32 crc32=new CRC32();long bytes=0;
                byte[] buffer=new byte[64*1024];int count;
                while((count=input.read(buffer))!=-1){hash.update(buffer,0,count);crc32.update(buffer,0,count);bytes+=count;}
                if(bytes!=size||crc32.getValue()!=crc)throw new IOException("Native archive integrity check failed");
                digest=HexFormat.of().formatHex(hash.digest());
            }
            return digest;
        }
    }
    static final class Scope implements AutoCloseable {
        private final Scope parent;private final Path directory;
        private final List<Path> sources;private boolean committed,closed;
        Scope(Scope parent,Path directory){
            this.parent=parent;this.directory=directory;
            this.sources=parent==null?new ArrayList<>():parent.sources;
        }
        void commit()throws IOException{
            if(closed)throw new IllegalStateException("Native scope closed");
            if(parent==null){ensureNow(sources,directory);committed=true;}
        }
        public void close(){if(!closed){closed=true;if(parent==null)ACTIVE.remove();else ACTIVE.set(parent);}}
    }
    static Scope begin(Path directory){
        Path normalized=directory.toAbsolutePath().normalize();Scope parent=ACTIVE.get();
        if(parent!=null&&!parent.directory.equals(normalized))throw new IllegalStateException("Different native targets in one batch");
        Scope scope=new Scope(parent,normalized);ACTIVE.set(scope);return scope;
    }
    static void extract(Path archive,Path directory)throws IOException{
        Scope scope=ACTIVE.get();Path target=directory.toAbsolutePath().normalize();
        if(scope!=null){
            if(scope.closed||scope.committed||!scope.directory.equals(target))throw new IllegalStateException("Invalid native extraction scope");
            scope.sources.add(archive.toAbsolutePath().normalize());return;
        }
        ensureNow(List.of(archive),target);
    }
    private static Plan plan(Path archive)throws IOException{
        Path key=archive.toAbsolutePath().normalize();var stamp=FileVerificationCache.stamp(key);Plan existing=PLANS.get(key);
        if(stamp!=null&&existing!=null&&stamp.equals(existing.stamp))return existing;
        LinkedHashMap<String,Entry> entries=new LinkedHashMap<>();
        try(ZipFile zip=new ZipFile(key.toFile())){
            var contents=zip.entries();
            while(contents.hasMoreElements()){
                ZipEntry entry=contents.nextElement();String path=entry.getName();
                if(entry.isDirectory()||path.startsWith("META-INF/")||!(path.endsWith(".dll")||path.endsWith(".so")||path.endsWith(".dylib")))continue;
                String name=path.substring(path.lastIndexOf('/')+1);
                if(path.indexOf('\\')>=0||!name.matches("[A-Za-z0-9][A-Za-z0-9._+-]*\\.(dll|so|dylib)")||entry.getSize()<0||entry.getCrc()<0)
                    throw new IOException("Invalid native archive entry");
                entries.put(outputKey(name),new Entry(key,entry,name));
            }
        }
        var after=FileVerificationCache.stamp(key);
        if(stamp!=null&&!stamp.equals(after))throw new IOException("Native archive changed during indexing");
        Plan result=new Plan(after,List.copyOf(entries.values()));plansBuilt++;
        if(after!=null)PLANS.put(key,result);
        return result;
    }
    private static String outputKey(String name){return System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win")?name.toLowerCase(Locale.ROOT):name;}
    private static synchronized void ensureNow(List<Path> sources,Path directory)throws IOException{
        if(sources.isEmpty())return;
        Files.createDirectories(directory);
        if(Files.isSymbolicLink(directory))throw new IOException("Native output directory must not be a symbolic link");
        LinkedHashMap<String,Entry> winners=new LinkedHashMap<>();
        for(Path source:sources)for(Entry entry:plan(source).entries)winners.put(outputKey(entry.name),entry);
        for(Entry entry:winners.values()){
            Path target=directory.resolve(entry.name);
            if(Files.isSymbolicLink(target))throw new IOException("Native output must not be a symbolic link");
            if(Files.isRegularFile(target)&&Files.size(target)==entry.size&&OUTPUTS.matches(target,"SHA-256",entry.digest(),entry.size))continue;
            write(entry,target);
        }
    }
    private static void write(Entry entry,Path target)throws IOException{
        Path temporary=Files.createTempFile(target.getParent(),".centuria-native-",".tmp");
        MessageDigest hash=FileVerificationCache.messageDigest("SHA-256");CRC32 crc=new CRC32();long size=0;
        try{
            try(ZipFile zip=new ZipFile(entry.archive.toFile());InputStream input=zip.getInputStream(zip.getEntry(entry.zipName));OutputStream output=Files.newOutputStream(temporary)){
                byte[] buffer=new byte[64*1024];int count;
                while((count=input.read(buffer))!=-1){output.write(buffer,0,count);hash.update(buffer,0,count);crc.update(buffer,0,count);size+=count;}
            }
            String actual=HexFormat.of().formatHex(hash.digest());
            if(size!=entry.size||crc.getValue()!=entry.crc||(entry.digest!=null&&!entry.digest.equals(actual)))throw new IOException("Native archive integrity check failed");
            if(entry.digest==null)entry.digest=actual;
            try{Files.move(temporary,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException unavailable){Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);}
            OUTPUTS.adopted(target,"SHA-256",actual);writes++;bytesWritten+=size;
        }finally{Files.deleteIfExists(temporary);}
    }
    static synchronized long[] statistics(){return new long[]{plansBuilt,writes,bytesWritten,OUTPUTS.hashCount(),OUTPUTS.hashedBytes()};}
}
