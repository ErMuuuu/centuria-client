package dev.freebuff.launcher.modpack;

import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.util.Json;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Complete pack snapshots. Restores always create a new pack, preserving worlds. */
public final class PackArchives {
    private static final long MAX_BYTES = 32L * 1024 * 1024 * 1024;
    private static final int MAX_COVER_BYTES = 16 * 1024 * 1024;
    private final ModpackManager manager;
    private final LauncherPaths paths;
    public PackArchives(ModpackManager manager) { this.manager=manager; this.paths=manager.paths(); }

    public Path backup(Modpack pack) throws IOException {
        Path directory=paths.root().resolve("backups").resolve(pack.storageId());
        Files.createDirectories(directory);
        Path archive=directory.resolve(LauncherPaths.sanitize(pack.name)+"-"+java.time.LocalDateTime.now().format(
                java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))+"-"+UUID.randomUUID()+".zip");
        writePack(pack,archive,true); return archive;
    }

    public void exportPack(Modpack pack, Path target) throws IOException { writePack(pack,target,false); }

    /** Sharing is deliberately mods-only; private backups preserve the full game directory. */
    private void writePack(Modpack pack, Path target, boolean privateBackup) throws IOException {
        if(!pack.operation.compareAndSet(false,true))throw new IOException("ux.working");
        try {
            if(pack.busy||pack.sessionStart>0) throw new IOException("ux.closeGame");
            Path source=paths.modpackDir(pack.name).toAbsolutePath().normalize();
            target=target.toAbsolutePath().normalize();
            if(target.startsWith(source)) throw new IOException("ux.archiveOutside");
            Files.createDirectories(target.getParent());
            Path temporary=Files.createTempFile(target.getParent(),"centuria-export-",".tmp");
            try {
                try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(temporary))) {
                    // Import restores cover.png to its own directory; never share an absolute user path.
                    Modpack snapshot=Json.gson().fromJson(Json.gson().toJson(pack),Modpack.class);
                    snapshot.bannerPath="";
                    if(!privateBackup){
                        snapshot=new Modpack(pack.name,pack.mcVersion,pack.loaderVersion);snapshot.loader=pack.loader;snapshot.createdAt=0;
                        snapshot.modInstalledAt=new HashMap<>();
                        snapshot.mods=shareFiles(source,"mods");
                        Set<String> jars=new HashSet<>(snapshot.mods);jars.addAll(shareFiles(source,"disabled_mods"));
                        if(pack.featureJars!=null)for(var entry:pack.featureJars.entrySet())if(entry.getKey().matches("[A-Za-z0-9_-]{1,80}")&&jars.contains(entry.getValue()))snapshot.featureJars.put(entry.getKey(),entry.getValue());
                    }
                    put(zip,"centuria-pack.json",Json.gson().toJson(snapshot).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    if(!privateBackup){
                        for(String folder:List.of("mods","disabled_mods"))for(String name:shareFiles(source,folder)){
                            zip.putNextEntry(new ZipEntry("game/"+folder+"/"+name));Files.copy(source.resolve(folder).resolve(name),zip);zip.closeEntry();
                        }
                    }
                    if(privateBackup&&Files.isDirectory(source)) try(var files=Files.walk(source)) {
                        for(var iterator=files.iterator();iterator.hasNext();) {
                            Path file=iterator.next();
                            if(Files.isSymbolicLink(file)) throw new IOException("ux.archiveInvalid");
                            if(!Files.isRegularFile(file)) continue;
                            String relative=source.relativize(file).toString().replace('\\','/');
                            if(relative.equals(".centuria-cover.png")||relative.startsWith("logs/")||relative.startsWith("crash-reports/")||relative.endsWith("/session.lock")) continue;
                            zip.putNextEntry(new ZipEntry("game/"+relative)); Files.copy(file,zip); zip.closeEntry();
                        }
                    }
                    if(privateBackup&&pack.bannerPath!=null&&!pack.bannerPath.isBlank()) {
                        Path banner=Path.of(pack.bannerPath);
                        if(Files.isRegularFile(banner)&&!Files.isSymbolicLink(banner)) {
                            try(var input=Files.newInputStream(banner)){
                                byte[] bytes=input.readNBytes(MAX_COVER_BYTES+1);
                                if(bytes.length>MAX_COVER_BYTES)throw new IOException("ux.archiveInvalid");
                                put(zip,"cover.png",bytes);
                            }
                        }
                    }
                }
                Files.move(temporary,target,StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
        } finally {pack.operation.set(false);}
    }

    /** Extract without touching any existing pack. Caller registers the result on FX. */
    public Modpack importPack(Path archive, String name) throws IOException {
        if(MrpackImporter.isMrpack(archive)){var importer=new MrpackImporter(manager);return importer.importPack(importer.inspect(archive),name,null,null);}
        if(archive.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mrpack"))throw new IOException("mrpack.invalid");
        if(name==null||name.isBlank()) throw new IOException("error.emptyName");
        String clean=name.trim(); Path target=paths.modpackDir(clean);
        if(Files.exists(target)||manager.modpacks().stream().anyMatch(p->paths.modpackDir(p.name).equals(target)))
            throw new IOException("error.duplicateName");
        Path stagingRoot=paths.root().resolve(".staging"); Files.createDirectories(stagingRoot);
        Path staging=Files.createTempDirectory(stagingRoot,"pack-");
        try {
            Modpack metadata=null; long total=0; int count=0; Set<String> seen=new HashSet<>();
            try(ZipInputStream zip=new ZipInputStream(Files.newInputStream(archive))) {
                ZipEntry entry; byte[] buffer=new byte[64*1024];
                while((entry=zip.getNextEntry())!=null) {
                    String key=entry.getName().replace('\\','/');
                    if(++count>100000||key.startsWith("/")||key.contains(":")||Arrays.asList(key.split("/")).contains("..")||!seen.add(key.toLowerCase(Locale.ROOT)))
                        throw new IOException("ux.archiveInvalid");
                    if(key.equals("centuria-pack.json")) {
                        byte[] json=zip.readNBytes(1024*1024+1); if(json.length>1024*1024)throw new IOException("ux.archiveInvalid");
                        try { metadata=Json.gson().fromJson(new String(json,java.nio.charset.StandardCharsets.UTF_8),Modpack.class); }
                        catch(RuntimeException invalid){throw new IOException("ux.archiveInvalid",invalid);}
                    } else if(key.startsWith("game/")||key.equals("cover.png")) {
                        String relative=key.equals("cover.png")?".centuria-cover.png":key.substring(5);
                        Path output=staging.resolve(relative).normalize();
                        if(!output.startsWith(staging)) throw new IOException("ux.archiveInvalid");
                        if(entry.isDirectory()){Files.createDirectories(output);continue;}
                        Files.createDirectories(output.getParent());
                        try(OutputStream out=Files.newOutputStream(output,StandardOpenOption.CREATE_NEW)) {
                            long entryBytes=0;
                            int bytes; while((bytes=zip.read(buffer))!=-1){total+=bytes;entryBytes+=bytes;
                                if(total>MAX_BYTES||(key.equals("cover.png")&&entryBytes>MAX_COVER_BYTES))throw new IOException("ux.archiveInvalid");
                                out.write(buffer,0,bytes);}
                        }
                    } else throw new IOException("ux.archiveInvalid");
                }
            }
            if(metadata==null||!validVersion(metadata.mcVersion)||metadata.loader==null)
                throw new IOException("ux.archiveInvalid");
            try{dev.freebuff.launcher.game.ModLoaderResolver.validatePack(metadata);paths.versionDir(metadata.mcVersion);}
            catch(IOException|RuntimeException invalid){throw new IOException("ux.archiveInvalid");}
            if(!"vanilla".equals(metadata.loader)&&!validVersion(metadata.loaderVersion))throw new IOException("ux.archiveInvalid");
            if(metadata.featureJars!=null){
                if(metadata.featureJars.size()>128)throw new IOException("ux.archiveInvalid");
                for(var mapping:metadata.featureJars.entrySet())
                    if(mapping.getKey()==null||!mapping.getKey().matches("[A-Za-z0-9_-]{1,80}")
                            ||!dev.freebuff.launcher.modrinth.PackMods.safeJarName(mapping.getValue()))
                        throw new IOException("ux.archiveInvalid");
            }
            metadata.importSourceId="";metadata.importSourceLauncher="";
            metadata.presetId="";metadata.presetVisited=false;metadata.presetReady=false;metadata.presetRevision=0;metadata.id=UUID.randomUUID().toString();metadata.name=clean;metadata.sessionStart=0;metadata.preferred=false;metadata.pinned=false;
            metadata.lastPlayed=0;metadata.playtimeMs=0;
            metadata.bannerPath=Files.isRegularFile(staging.resolve(".centuria-cover.png"))?target.resolve(".centuria-cover.png").toString():"";
            metadata.mods=new ArrayList<>(shareFiles(staging,"mods"));
            if(metadata.modInstalledAt==null)metadata.modInstalledAt=new HashMap<>();
            else metadata.modInstalledAt.entrySet().removeIf(e->!dev.freebuff.launcher.modrinth.PackMods.safeJarName(e.getKey())||e.getValue()==null);
            if(metadata.featureJars==null)metadata.featureJars=new HashMap<>();
            Files.createDirectories(staging.resolve("mods"));Files.createDirectories(target.getParent());
            Files.move(staging,target); return metadata;
        } finally { removeStaging(staging,stagingRoot); }
    }

    public Modpack duplicate(Modpack pack,String name) throws IOException { return importPack(backup(pack),name); }
    private static List<String> shareFiles(Path root,String folder)throws IOException{
        Path directory=root.resolve(folder);
        if(Files.isSymbolicLink(root)||Files.isSymbolicLink(directory))throw new IOException("ux.archiveInvalid");
        if(!Files.isDirectory(directory,LinkOption.NOFOLLOW_LINKS))return List.of();
        try(var files=Files.list(directory)){return files.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p)&&p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")).map(p->p.getFileName().toString()).sorted().toList();}
    }
    private static boolean validVersion(String value){return value!=null&&!value.equals(".")&&!value.equals("..")&&value.matches("[A-Za-z0-9._+\\-]{1,100}");}
    private static void put(ZipOutputStream zip,String name,byte[] bytes)throws IOException{zip.putNextEntry(new ZipEntry(name));zip.write(bytes);zip.closeEntry();}
    private static void removeStaging(Path staging,Path root)throws IOException {
        if(!staging.normalize().startsWith(root.normalize())||!Files.exists(staging))return;
        try(var files=Files.walk(staging)){for(Path file:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(file);}
    }
}
