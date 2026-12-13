package dev.freebuff.launcher.modpack;

import com.google.gson.*;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Http;
import java.io.*;
import java.net.URI;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.zip.*;

/** Client-side Modrinth format v1 import. All work is staged before a new pack is adopted. */
public final class MrpackImporter {
    private static final long MAX_BYTES=32L*1024*1024*1024;
    private static final int MAX_ENTRIES=100000,MAX_INDEX=2*1024*1024;
    private static final Set<String> HOSTS=Set.of("cdn.modrinth.com","github.com","raw.githubusercontent.com","gitlab.com");
    private static final Set<String> REDIRECT_HOSTS=Set.of("cdn.modrinth.com","github.com","raw.githubusercontent.com","gitlab.com","objects.githubusercontent.com","release-assets.githubusercontent.com","github-releases.githubusercontent.com","codeload.github.com","storage.googleapis.com","cdn.artifacts.gitlab-static.net");
    public record FileSpec(String path,long size,String sha1,String sha512,List<URI> downloads,String client){}
    public record Plan(Path archive,String indexHash,String name,String minecraft,String fabric,List<FileSpec> files,String loader){
        public Plan(Path archive,String indexHash,String name,String minecraft,String fabric,List<FileSpec> files){this(archive,indexHash,name,minecraft,fabric,files,"fabric");}
        public List<FileSpec> optional(){return files.stream().filter(f->f.client().equals("optional")).toList();}
        public int required(){return (int)files.stream().filter(f->f.client().equals("required")).count();}
    }
    @FunctionalInterface interface Fetcher {InputStream open(URI uri)throws IOException;}
    private final ModpackManager manager;private final LauncherPaths paths;private final Fetcher fetcher;
    public MrpackImporter(ModpackManager manager){this(manager,MrpackImporter::openHttps);}
    MrpackImporter(ModpackManager manager,Fetcher fetcher){this.manager=manager;this.paths=manager.paths();this.fetcher=fetcher;}
    public static boolean isMrpack(Path archive)throws IOException{try(ZipFile zip=new ZipFile(archive.toFile())){return zip.getEntry("modrinth.index.json")!=null;}}
    public Plan inspect(Path archive)throws IOException{
        try(ZipFile zip=new ZipFile(archive.toFile())){
            validateArchive(zip);ZipEntry entry=zip.getEntry("modrinth.index.json");if(entry==null||entry.isDirectory())throw invalid();
            byte[] bytes;try(var in=zip.getInputStream(entry)){bytes=in.readNBytes(MAX_INDEX+1);}if(bytes.length>MAX_INDEX||bytes.length!=entry.getSize())throw invalid();CRC32 indexCrc=new CRC32();indexCrc.update(bytes);if(indexCrc.getValue()!=entry.getCrc())throw invalid();
            JsonObject index=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
            if(!index.get("formatVersion").getAsJsonPrimitive().isNumber()||index.get("formatVersion").getAsBigDecimal().compareTo(java.math.BigDecimal.ONE)!=0||!text(index,"game").equals("minecraft"))throw new IOException("mrpack.format");
            String name=text(index,"name");if(name.isBlank()||name.length()>256||text(index,"versionId").isBlank())throw invalid();
            JsonObject dependencies=index.getAsJsonObject("dependencies");
            if(dependencies==null||!dependencies.has("minecraft"))throw new IOException("mrpack.loader");
            var loaders=dependencies.keySet().stream().filter(k->!k.equals("minecraft")).toList();
            if(loaders.size()!=1||!Set.of("fabric-loader","quilt-loader","forge","neoforge").contains(loaders.getFirst()))throw new IOException("mrpack.loader");
            String loaderKey=loaders.getFirst(),loader=loaderKey.replace("-loader","");
            String minecraft=text(dependencies,"minecraft"),fabric=text(dependencies,loaderKey);if(!version(minecraft)||!version(fabric))throw invalid();
            JsonArray files=index.getAsJsonArray("files");if(files==null||files.size()>MAX_ENTRIES)throw invalid();
            var result=new ArrayList<FileSpec>();Set<String> seen=new HashSet<>();long total=0;
            for(JsonElement element:files){JsonObject file=element.getAsJsonObject();String path=safePath(text(file,"path"));if(!seen.add(path.toLowerCase(Locale.ROOT)))throw invalid();
                var sizeValue=file.get("fileSize");if(sizeValue==null||!sizeValue.getAsJsonPrimitive().isNumber())throw invalid();long size=sizeValue.getAsBigDecimal().longValueExact();if(size<0||size>MAX_BYTES||(total=Math.addExact(total,size))>MAX_BYTES)throw invalid();
                JsonObject hashes=file.getAsJsonObject("hashes");String sha1=text(hashes,"sha1"),sha512=text(hashes,"sha512");if(!sha1.matches("[0-9a-fA-F]{40}")||!sha512.matches("[0-9a-fA-F]{128}"))throw invalid();
                String client="required";if(file.has("env")){JsonObject env=file.getAsJsonObject("env");if(env.has("client"))client=text(env,"client");if(env.has("server")&&!environment(text(env,"server")))throw invalid();}if(!environment(client))throw invalid();
                JsonArray downloads=file.getAsJsonArray("downloads");if(downloads==null||downloads.isEmpty()||downloads.size()>16)throw invalid();var urls=new ArrayList<URI>();for(JsonElement url:downloads){if(!url.getAsJsonPrimitive().isString())throw invalid();URI uri=URI.create(url.getAsString());validateUrl(uri,false);urls.add(uri);}
                result.add(new FileSpec(path,size,sha1,sha512,List.copyOf(urls),client));
            }
            long overrides=0;for(var it=zip.entries();it.hasMoreElements();){ZipEntry e=it.nextElement();if(!e.isDirectory()&&(e.getName().replace('\\','/').startsWith("overrides/")||e.getName().replace('\\','/').startsWith("client-overrides/")))overrides=Math.addExact(overrides,e.getSize());}if(Math.addExact(total,overrides)>MAX_BYTES)throw invalid();
            return new Plan(archive.toAbsolutePath().normalize(),hex("SHA-256",bytes),name,minecraft,fabric,List.copyOf(result),loader);
        }catch(IOException failure){throw failure;}catch(RuntimeException|StackOverflowError malformed){throw invalid();}
    }
    public Modpack importPack(Plan plan,String name,Set<String> selectedOptional,BiConsumer<Integer,Integer> progress)throws IOException{
        Plan current=inspect(plan.archive());if(!current.indexHash().equals(plan.indexHash()))throw new IOException("mrpack.changed");
        if(name==null||name.isBlank())throw new IOException("error.emptyName");String clean=name.trim();Path target=paths.modpackDir(clean).toAbsolutePath().normalize();
        if(Files.exists(target)||manager.modpacks().stream().anyMatch(p->paths.modpackDir(p.name).equals(target)))throw new IOException("error.duplicateName");
        Path root=paths.root().resolve(".staging");Files.createDirectories(root);if(Files.isSymbolicLink(root))throw invalid();Path staging=Files.createTempDirectory(root,"mrpack-");
        try{
            var chosen=current.files().stream().filter(f->!f.client().equals("unsupported")&&(!f.client().equals("optional")||selectedOptional==null||selectedOptional.contains(f.path()))).toList();
            int completed=0;Map<String,String> names=new HashMap<>();for(FileSpec file:chosen){interrupted();names.put(file.path().toLowerCase(Locale.ROOT),file.path());download(file,staging.resolve(file.path()));if(progress!=null)progress.accept(++completed,chosen.size());}
            try(ZipFile zip=new ZipFile(current.archive().toFile())){long[] total={chosen.stream().mapToLong(FileSpec::size).sum()};for(String layer:List.of("overrides/","client-overrides/")){
                for(var entries=zip.entries();entries.hasMoreElements();){interrupted();ZipEntry entry=entries.nextElement();String key=entry.getName().replace('\\','/');if(!key.startsWith(layer)||key.equals(layer))continue;String relative=safePath(entry.isDirectory()?key.substring(layer.length(),key.length()-1):key.substring(layer.length()));Path output=staging.resolve(relative).normalize();if(!output.startsWith(staging))throw invalid();
                    if(entry.isDirectory()){Files.createDirectories(output);continue;}String old=names.putIfAbsent(relative.toLowerCase(Locale.ROOT),relative);if(old!=null&&!old.equals(relative))throw invalid();Files.createDirectories(output.getParent());try(var in=zip.getInputStream(entry);var out=Files.newOutputStream(output)){byte[] buffer=new byte[65536];int n;long written=0;CRC32 crc=new CRC32();while((n=in.read(buffer))!=-1){interrupted();written+=n;crc.update(buffer,0,n);total[0]+=n;if(total[0]>MAX_BYTES)throw invalid();out.write(buffer,0,n);}if(written!=entry.getSize()||crc.getValue()!=entry.getCrc())throw invalid();}
                }
            }}
            Files.createDirectories(staging.resolve("mods"));Modpack pack=new Modpack(clean,current.minecraft(),current.fabric());pack.loader=current.loader();
            try(var mods=Files.list(staging.resolve("mods"))){pack.mods=new ArrayList<>(mods.filter(Files::isRegularFile).map(p->p.getFileName().toString()).filter(n->n.toLowerCase(Locale.ROOT).endsWith(".jar")).sorted().toList());}long now=System.currentTimeMillis();for(String mod:pack.mods)pack.modInstalledAt.put(mod.toLowerCase(Locale.ROOT),now);
            interrupted();Files.createDirectories(target.getParent());Files.move(staging,target);return pack;
        }finally{removeStaging(staging,root);}
    }
    private void download(FileSpec file,Path output)throws IOException{
        Files.createDirectories(output.getParent());String error="mrpack.downloadFailed";
        for(URI url:file.downloads()){interrupted();Path temporary=Files.createTempFile(output.getParent(),".mrpack-download-",".tmp");try{
            MessageDigest one=digest("SHA-1"),five=digest("SHA-512");long bytes=0;
            try(var in=fetcher.open(url);var out=Files.newOutputStream(temporary)){byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1){interrupted();bytes+=n;if(bytes>file.size())throw new IOException("mrpack.integrity");one.update(buffer,0,n);five.update(buffer,0,n);out.write(buffer,0,n);}}
            if(bytes!=file.size()||!HexFormat.of().formatHex(one.digest()).equalsIgnoreCase(file.sha1())||!HexFormat.of().formatHex(five.digest()).equalsIgnoreCase(file.sha512()))throw new IOException("mrpack.integrity");
            Files.move(temporary,output);return;
        }catch(IOException failure){if(Thread.currentThread().isInterrupted()||"mrpack.cancelled".equals(failure.getMessage()))throw failure;if("mrpack.integrity".equals(failure.getMessage()))error="mrpack.integrity";}finally{Files.deleteIfExists(temporary);}}
        throw new IOException(error);
    }
    static void validateUrl(URI uri,boolean redirect)throws IOException{
        String host=uri.getHost();if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getRawUserInfo()!=null||uri.getFragment()!=null||(uri.getPort()!=-1&&uri.getPort()!=443)||host==null||!(redirect?REDIRECT_HOSTS:HOSTS).contains(host.toLowerCase(Locale.ROOT)))throw new IOException("mrpack.url");
    }
    private static InputStream openHttps(URI initial)throws IOException{
        URI current=initial;
        for(int redirects=0;redirects<=5;redirects++){
            validateUrl(current,redirects>0);HttpsURLConnection connection=(HttpsURLConnection)current.toURL().openConnection();connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(15000);connection.setReadTimeout(30000);connection.setRequestProperty("User-Agent",Http.USER_AGENT);
            try{int code=connection.getResponseCode();if(code/100==3){String location=connection.getHeaderField("Location");connection.disconnect();if(location==null||redirects==5)throw new IOException("mrpack.downloadFailed");try{current=current.resolve(URI.create(location));}catch(IllegalArgumentException bad){throw new IOException("mrpack.url");}continue;}
                if(code/100!=2)throw new IOException("mrpack.downloadFailed");InputStream body=connection.getInputStream();return new FilterInputStream(body){public void close()throws IOException{try{super.close();}finally{connection.disconnect();}}};
            }catch(IOException failure){connection.disconnect();throw new IOException("mrpack.downloadFailed");}
        }throw new IOException("mrpack.downloadFailed");
    }
    private static void validateArchive(ZipFile zip)throws IOException{Set<String> seen=new HashSet<>();int count=0;long total=0;for(var it=zip.entries();it.hasMoreElements();){ZipEntry entry=it.nextElement();String name=entry.getName().replace('\\','/');if(entry.isDirectory()&&name.endsWith("/"))name=name.substring(0,name.length()-1);String key=safePath(name);if(++count>MAX_ENTRIES||!seen.add(key.toLowerCase(Locale.ROOT))||entry.getSize()<0||(total=Math.addExact(total,entry.getSize()))>MAX_BYTES)throw invalid();}}
    static String safePath(String path)throws IOException{
        String value=path.replace('\\','/');if(value.isEmpty()||value.length()>4096||value.startsWith("/")||value.contains(":"))throw invalid();for(String part:value.split("/",-1)){if(part.isEmpty()||part.equals(".")||part.equals("..")||part.endsWith(".")||part.endsWith(" ")||part.chars().anyMatch(c->c<32||c==127||"<>\"|?*".indexOf(c)>=0)||part.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\..*)?"))throw invalid();}return value;
    }
    private static boolean environment(String value){return Set.of("required","optional","unsupported").contains(value);}
    private static boolean version(String value){return value.matches("[A-Za-z0-9][A-Za-z0-9._+\\-]{0,119}");}
    private static String text(JsonObject value,String key)throws IOException{if(value==null||!value.has(key)||!value.get(key).isJsonPrimitive()||!value.getAsJsonPrimitive(key).isString())throw invalid();return value.get(key).getAsString();}
    private static MessageDigest digest(String algorithm)throws IOException{try{return MessageDigest.getInstance(algorithm);}catch(NoSuchAlgorithmException impossible){throw new IOException("mrpack.integrity");}}
    private static String hex(String algorithm,byte[] bytes)throws IOException{return HexFormat.of().formatHex(digest(algorithm).digest(bytes));}
    private static IOException invalid(){return new IOException("mrpack.invalid");}
    private static void interrupted()throws InterruptedIOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("mrpack.cancelled");}
    private static void removeStaging(Path staging,Path root)throws IOException{if(!Files.exists(staging,LinkOption.NOFOLLOW_LINKS))return;if(!staging.toRealPath().startsWith(root.toRealPath())||Files.isSymbolicLink(staging))throw invalid();try(var files=Files.walk(staging)){for(Path path:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}}
}
