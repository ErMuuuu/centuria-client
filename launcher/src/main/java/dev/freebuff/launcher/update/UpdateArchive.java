package dev.freebuff.launcher.update;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Bounded, non-overwriting extraction. Links, device entries and path escapes are rejected. */
public final class UpdateArchive {
    private static final long MAX_BYTES=2L*1024*1024*1024;
    private long written; private int entries;
    private final Path root;
    private UpdateArchive(Path root){this.root=root.toAbsolutePath().normalize();}
    public static void extract(Path archive,Path destination,boolean windows)throws IOException{
        Files.createDirectory(destination);
        UpdateArchive extractor=new UpdateArchive(destination);
        if(windows)extractor.zip(archive);else extractor.tar(archive);
    }
    private Path target(String name)throws IOException{
        if(++entries>20000||name.isEmpty()||name.contains("\\")||name.contains(":")||name.startsWith("/")||name.indexOf('\0')>=0)throw new IOException("Invalid archive path");
        Path path=root.resolve(name).normalize();if(!path.startsWith(root)||path.equals(root))throw new IOException("Archive path escape");return path;
    }
    private void file(InputStream in,Path target,long size)throws IOException{
        if(size<0||size>MAX_BYTES-written)throw new IOException("Update archive too large");
        Files.createDirectories(target.getParent());
        try(OutputStream out=Files.newOutputStream(target,StandardOpenOption.CREATE_NEW)){
            byte[] bytes=new byte[65536];long left=size;
            while(left>0){int n=in.read(bytes,0,(int)Math.min(left,bytes.length));if(n<0)throw new EOFException("Truncated update");out.write(bytes,0,n);left-=n;}
        }
        written+=size;
    }
    private void zip(Path archive)throws IOException{
        try(ZipFile zip=new ZipFile(archive.toFile())){
            var items=zip.entries();while(items.hasMoreElements()){
                ZipEntry entry=items.nextElement();Path p=target(entry.getName());
                if(entry.isDirectory())Files.createDirectories(p);else try(InputStream in=zip.getInputStream(entry)){file(in,p,entry.getSize());}
            }
        }
    }
    private static String text(byte[] b,int offset,int size){int end=offset;while(end<offset+size&&b[end]!=0)end++;return new String(b,offset,end-offset,StandardCharsets.UTF_8);}
    private static long octal(byte[] b,int offset,int size)throws IOException{
        try{String s=text(b,offset,size).trim();return s.isEmpty()?0:Long.parseLong(s,8);}catch(NumberFormatException e){throw new IOException("Unsupported tar number",e);}
    }
    private static byte[] exactly(InputStream in,int count)throws IOException{byte[] b=in.readNBytes(count);if(b.length!=count)throw new EOFException("Truncated archive");return b;}
    private void tar(Path archive)throws IOException{
        try(InputStream in=new GZIPInputStream(Files.newInputStream(archive))){
            String extendedPath=null;
            for(;;){byte[] h=exactly(in,512);boolean zero=true;for(byte b:h)if(b!=0){zero=false;break;}if(zero)break;
                long sum=0;for(int i=0;i<h.length;i++)sum+=i>=148&&i<156?32:Byte.toUnsignedInt(h[i]);
                if(sum!=octal(h,148,8))throw new IOException("Invalid tar checksum");
                long size=octal(h,124,12);int type=h[156];String name=text(h,0,100),prefix=text(h,345,155);if(!prefix.isEmpty())name=prefix+"/"+name;
                if(type=='x'){
                    if(size>65536)throw new IOException("PAX header too large");byte[] bytes=exactly(in,(int)size);int pos=0;
                    while(pos<bytes.length){int space=pos;while(space<bytes.length&&bytes[space]!=' ')space++;int length;
                        try{length=Integer.parseInt(new String(bytes,pos,space-pos,StandardCharsets.US_ASCII));}catch(RuntimeException e){throw new IOException("Invalid PAX header",e);}
                        if(length<=space-pos+1||length>bytes.length-pos)throw new IOException("Invalid PAX length");
                        String value=new String(bytes,space+1,pos+length-space-2,StandardCharsets.UTF_8);
                        if(value.startsWith("path="))extendedPath=value.substring(5);
                        else if(!(value.startsWith("mtime=")||value.startsWith("atime=")||value.startsWith("ctime=")))throw new IOException("Unsupported PAX field");
                        pos+=length;
                    }
                }else{
                    if(extendedPath!=null){name=extendedPath;extendedPath=null;}
                    Path p=target(name);
                    if(type=='5'){if(size!=0)throw new IOException("Invalid directory");Files.createDirectories(p);}
                    else if(type==0||type=='0'){
                        file(in,p,size);int mode=(int)octal(h,100,8);Set<PosixFilePermission> permissions=EnumSet.noneOf(PosixFilePermission.class);
                        PosixFilePermission[] bits={PosixFilePermission.OTHERS_EXECUTE,PosixFilePermission.OTHERS_WRITE,PosixFilePermission.OTHERS_READ,PosixFilePermission.GROUP_EXECUTE,PosixFilePermission.GROUP_WRITE,PosixFilePermission.GROUP_READ,PosixFilePermission.OWNER_EXECUTE,PosixFilePermission.OWNER_WRITE,PosixFilePermission.OWNER_READ};
                        for(int bit=0;bit<bits.length;bit++)if((mode&(1<<bit))!=0)permissions.add(bits[bit]);Files.setPosixFilePermissions(p,permissions);
                    }else throw new IOException("Archive links and special entries are forbidden");
                }
                long padding=(512-size%512)%512;exactly(in,(int)padding);
            }
        }
    }
    public static String sha256(Path path)throws IOException{
        try{MessageDigest digest=MessageDigest.getInstance("SHA-256");try(InputStream in=Files.newInputStream(path)){byte[] bytes=new byte[65536];int n;while((n=in.read(bytes))!=-1)digest.update(bytes,0,n);}return HexFormat.of().formatHex(digest.digest());}
        catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    public static void verifyFiles(Path packageRoot)throws IOException{
        Path manifest=packageRoot.resolve("FILES.sha256");if(Files.size(manifest)>4*1024*1024)throw new IOException("Manifest too large");Set<Path> listed=new HashSet<>();
        for(String line:Files.readAllLines(manifest)){
            if(line.length()<67||!line.substring(0,64).matches("[0-9a-fA-F]{64}")||!line.substring(64,66).equals("  "))throw new IOException("Invalid file manifest");
            String name=line.substring(66);Path p=packageRoot.resolve(name).normalize();
            if(name.contains("\\")||!p.startsWith(packageRoot)||!listed.add(p)||!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||!sha256(p).equalsIgnoreCase(line.substring(0,64)))throw new IOException("Update file checksum mismatch");
        }
        try(var files=Files.walk(packageRoot)){for(Path p:files.filter(Files::isRegularFile).toList())if(!p.equals(manifest)&&!listed.contains(p))throw new IOException("Unlisted update file");}
    }
}
