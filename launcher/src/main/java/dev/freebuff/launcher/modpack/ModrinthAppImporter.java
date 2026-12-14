package dev.freebuff.launcher.modpack;

import com.google.gson.*;
import dev.freebuff.launcher.config.LauncherPaths;
import java.io.*;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.*;
import java.sql.*;
import java.util.*;
import java.util.function.Consumer;

/** One-way snapshots. Never writes to Modrinth, reads account tables or imports launch commands. */
public final class ModrinthAppImporter {
    private static final Set<String> DIRECTORIES=Set.of(".centuria-loader","resources","texturepacks","nilmods","mods","config","defaultconfigs","saves","resourcepacks","shaderpacks","screenshots","datapacks","schematics","kubejs","scripts","patchouli_books","journeymap","xaerominimap","xaeroworldmap","voxelmap");
    private static final Set<String> FILES=Set.of("options.txt","optionsof.txt","optionsshaders.txt","servers.dat","servers.dat_old","hotbar.nbt","icon.png","instance.png");
    private static final long MAX_BYTES=100L*1024*1024*1024;
    public record Instance(Path appRoot,Path directory,String name,String minecraft,String loader,String loaderVersion,String stage,String sourceId) {
        public boolean supported(){return dev.freebuff.launcher.game.LoaderCatalog.compatible(loader,minecraft)&&(dev.freebuff.launcher.game.ModLoaderResolver.supported(loader)&&!"vanilla".equals(loader)&&version(loaderVersion)||"vanilla".equals(loader))&&version(minecraft)&&("installed".equalsIgnoreCase(stage)||"pack_installed".equalsIgnoreCase(stage));}
    }
    public record Scan(List<Instance> instances,int unreadableRoots){}
    private final ModpackManager manager;
    public ModrinthAppImporter(ModpackManager manager){this.manager=manager;}
    public static List<Path> defaultRoots(){
        Path home=Path.of(System.getProperty("user.home"));var roots=new LinkedHashSet<Path>();
        String os=System.getProperty("os.name","").toLowerCase(Locale.ROOT);
        if(os.startsWith("windows")) {String app=System.getenv("APPDATA");if(app!=null)for(String name:List.of("ModrinthApp","com.modrinth.theseus"))roots.add(Path.of(app,name));}
        else if(os.contains("mac"))for(String name:List.of("ModrinthApp","com.modrinth.theseus"))roots.add(home.resolve("Library/Application Support").resolve(name));
        else {
            String xdg=System.getenv("XDG_DATA_HOME");Path data=xdg!=null&&!xdg.isBlank()&&Path.of(xdg).isAbsolute()?Path.of(xdg):home.resolve(".local/share");
            for(String name:List.of("ModrinthApp","com.modrinth.theseus")) {roots.add(data.resolve(name));roots.add(home.resolve(".var/app/com.modrinth.ModrinthApp/data").resolve(name));}
            roots.add(home.resolve(".var/app/com.modrinth.ModrinthApp/data/com.modrinth.theseus"));
        }
        return List.copyOf(roots);
    }
    public Scan scan(List<Path> roots){
        var found=new LinkedHashMap<String,Instance>();int failed=0;
        for(Path root:roots){if(!Files.isDirectory(root))continue;try{for(Instance i:inspect(root))found.putIfAbsent(i.sourceId(),i);}catch(Exception invalid){failed++;}}
        return new Scan(List.copyOf(found.values()),failed);
    }
    public List<Instance> inspect(Path input)throws IOException {
        Path root=input.toRealPath();Path profiles=root.resolve("profiles");var found=new LinkedHashMap<Path,Instance>();
        if(!Files.isDirectory(profiles,LinkOption.NOFOLLOW_LINKS))return List.of();
        Path db=root.resolve("app.db");
        if(Files.isRegularFile(db,LinkOption.NOFOLLOW_LINKS))try(Connection connection=DriverManager.getConnection("jdbc:sqlite:"+db.toUri()+"?mode=ro")){
            try(Statement s=connection.createStatement()){s.execute("PRAGMA query_only=ON");s.execute("PRAGMA busy_timeout=2000");}
            Set<String> tables=new HashSet<>();try(var s=connection.createStatement();var rs=s.executeQuery("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('profiles','instances','instance_content_sets')")){while(rs.next())tables.add(rs.getString(1));}
            // Explicit metadata columns only; no accounts, credentials, environment or JVM arguments.
            if(tables.contains("instances")&&tables.contains("instance_content_sets"))try(var s=connection.createStatement();var rs=s.executeQuery("SELECT i.path,i.name,c.game_version,c.loader,c.loader_version,i.install_stage FROM instances i LEFT JOIN instance_content_sets c ON c.id=i.applied_content_set_id AND c.instance_id=i.id")){
                while(rs.next())add(found,root,rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6));
            }
            if(tables.contains("profiles"))try(var s=connection.createStatement();var rs=s.executeQuery("SELECT path,name,game_version,mod_loader,mod_loader_version,install_stage FROM profiles")){
                while(rs.next())add(found,root,rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6));
            }
        }catch(SQLException failure){throw new IOException("migration.database",failure);}
        try(var dirs=Files.list(profiles)){
            for(Path dir:dirs.filter(p->Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS)).sorted().toList()){
                if(found.containsKey(dir))continue;Path file=dir.resolve("profile.json");
                if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>1024*1024)continue;
                try{
                    JsonObject profile=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                    JsonObject data=profile.has("metadata")&&profile.get("metadata").isJsonObject()?profile.getAsJsonObject("metadata"):profile;
                    String loader=text(data,"loader",text(data,"mod_loader","")).toLowerCase(Locale.ROOT);
                    String lv=text(data,"loader_version",text(data,"mod_loader_version",""));
                    add(found,root,dir.getFileName().toString(),text(data,"name",dir.getFileName().toString()),text(data,"game_version",""),loader,lv,text(profile,"install_stage",text(data,"install_stage","installed")));
                }catch(RuntimeException ignored){/* One corrupt legacy profile must not hide other instances. */}
            }
        }
        return List.copyOf(found.values());
    }
    private static String text(JsonObject o,String key,String fallback){JsonElement e=o.get(key);if(e==null||e.isJsonNull())return fallback;if(e.isJsonObject())return text(e.getAsJsonObject(),"id",fallback);return e.isJsonPrimitive()?e.getAsString():fallback;}
    private static void add(Map<Path,Instance> found,Path root,String relative,String name,String mc,String loader,String lv,String stage)throws IOException{
        if(relative==null||relative.isBlank())return;
        Path profiles=root.resolve("profiles"),dir;
        try{Path rel=Path.of(relative);if(rel.isAbsolute()||rel.getNameCount()!=1||relative.equals(".")||relative.equals("..")||relative.contains("\\"))return;dir=profiles.resolve(rel).normalize();}catch(InvalidPathException bad){return;}
        if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(dir)||!dir.toRealPath().startsWith(profiles.toRealPath()))return;
        String id=hash(dir.toRealPath().toString());
        found.putIfAbsent(dir,new Instance(root,dir,name==null||name.isBlank()?dir.getFileName().toString():name,mc==null?"":mc,loader==null?"":loader.toLowerCase(Locale.ROOT),lv==null?"":lv,stage==null?"":stage,id));
    }
    public boolean alreadyImported(Instance i){synchronized(manager){return manager.modpacks().stream().anyMatch(p->i.sourceId().equals(p.importSourceId));}}
    public String availableName(String name){
        String base=name==null||name.isBlank()?"Modrinth pack":name.strip();
        // Keep suffix inside LauncherPaths' 48-character directory limit.
        String safe=LauncherPaths.sanitize(base);if(safe.length()>36)base=safe.substring(0,36);
        String value=base;int suffix=2;
        while(Files.exists(manager.paths().modpackDir(value),LinkOption.NOFOLLOW_LINKS)||collides(value))value=base+" ("+suffix+++")";
        return value;
    }
    private boolean collides(String name){synchronized(manager){return manager.modpacks().stream().anyMatch(p->manager.paths().modpackDir(p.name).equals(manager.paths().modpackDir(name)));}}
    /** Copies off the FX thread; commit returned pack via manager.registerImported on the FX thread. */
    @FunctionalInterface interface Inspector {List<Instance> inspect(Path root)throws IOException;}
    public Modpack copy(Instance requested,Consumer<String> progress)throws IOException{return copy(requested,this::inspect,progress);}
    @FunctionalInterface interface RuntimePreparer {void prepare(Modpack pack,Path staging)throws IOException;}
    Modpack copy(Instance requested,Inspector inspector,Consumer<String> progress)throws IOException{return copy(requested,inspector,progress,(pack,staging)->{});}
    Modpack copy(Instance requested,Inspector inspector,Consumer<String> progress,RuntimePreparer runtime)throws IOException{
        Instance source=inspector.inspect(requested.appRoot()).stream().filter(i->i.sourceId().equals(requested.sourceId())).findFirst().orElseThrow(()->new IOException("migration.changed"));
        if(!source.equals(requested))throw new IOException("migration.changed");
        if(!source.supported())throw new IOException("migration.unsupported");
        if(alreadyImported(source))throw new IOException("migration.duplicate");
        String name=availableName(source.name());Path target=manager.paths().modpackDir(name),stagingRoot=manager.paths().root().resolve(".staging");
        Files.createDirectories(stagingRoot);if(Files.isSymbolicLink(stagingRoot)||Files.isSymbolicLink(target.getParent()))throw new IOException("migration.link");
        if(target.toAbsolutePath().normalize().startsWith(source.directory()))throw new IOException("migration.link");
        Path staging=Files.createTempDirectory(stagingRoot,"modrinth-");
        List<FileChannel> worldLocks=new ArrayList<>();
        try{
            List<Path> files=contentFiles(source.directory());
            Map<Path,String> snapshot=snapshot(source.directory(),files);
            lockWorlds(files,worldLocks);long total=0;int count=0;
            for(Path file:files){
                interrupted();Path relative=source.directory().relativize(file);Path dest=staging.resolve(relative);Files.createDirectories(dest.getParent());
                Path readable=readableContentFile(source.directory(),file);
                BasicFileAttributes before=Files.readAttributes(readable,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
                total=Math.addExact(total,before.size());if(total>MAX_BYTES)throw new IOException("migration.tooLarge");
                // Do not follow a file replaced with a symlink between discovery and opening.
                MessageDigest copied=digest();long bytes=0;
                try(var channel=Files.newByteChannel(readable,Set.of(StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS));var in=Channels.newInputStream(channel);var out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)){
                    byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1){interrupted();bytes+=n;if(bytes>before.size())throw new IOException("migration.changed");out.write(buffer,0,n);copied.update(buffer,0,n);}
                }
                BasicFileAttributes after=Files.readAttributes(readable,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
                if(bytes!=before.size()||!after.isRegularFile()||before.size()!=after.size()||!before.lastModifiedTime().equals(after.lastModifiedTime())||!Objects.equals(before.fileKey(),after.fileKey()))throw new IOException("migration.changed");
                MessageDigest current=digest();try(var channel=Files.newByteChannel(readable,Set.of(StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS));var in=Channels.newInputStream(channel)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){interrupted();current.update(b,0,n);}}
                if(!MessageDigest.isEqual(copied.digest(),current.digest()))throw new IOException("migration.changed");
                Files.setLastModifiedTime(dest,before.lastModifiedTime());
                if(progress!=null)progress.accept((++count)+" / "+files.size());
            }
            if(!snapshot.equals(snapshot(source.directory(),contentFiles(source.directory()))))throw new IOException("migration.changed");
            Instance after=inspector.inspect(source.appRoot()).stream().filter(i->i.sourceId().equals(source.sourceId())).findFirst().orElseThrow(()->new IOException("migration.changed"));
            if(!source.equals(after))throw new IOException("migration.changed");
            Files.createDirectories(staging.resolve("mods"));Modpack pack=new Modpack(name,source.minecraft(),source.loaderVersion());pack.importSourceId=source.sourceId();pack.loader=source.loader();
            try(var mods=Files.list(staging.resolve("mods"))){pack.mods=new ArrayList<>(mods.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).map(p->p.getFileName().toString()).filter(n->n.toLowerCase(Locale.ROOT).endsWith(".jar")).sorted().toList());}
            for(String mod:pack.mods)pack.modInstalledAt.put(mod.toLowerCase(Locale.ROOT),System.currentTimeMillis());
            for(String image:List.of("icon.png","instance.png"))if(Files.isRegularFile(staging.resolve(image))) {pack.bannerPath=target.resolve(image).toString();break;}
            runtime.prepare(pack,staging);
            interrupted();Files.createDirectories(target.getParent());Files.move(staging,target);return pack;
        }finally{for(FileChannel channel:worldLocks)try{channel.close();}catch(IOException ignored){}removeTree(staging);}
    }
    private static Map<Path,String> snapshot(Path source,List<Path> files)throws IOException{
        Map<Path,String> result=new LinkedHashMap<>();for(Path p:files){Path readable=readableContentFile(source,p);BasicFileAttributes a=Files.readAttributes(readable,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);if(!a.isRegularFile())throw new IOException("migration.link");result.put(p,readable+":"+a.size()+":"+a.lastModifiedTime()+":"+a.fileKey());}return result;
    }
    private static void lockWorlds(List<Path> files,List<FileChannel> locks)throws IOException{
        for(Path file:files)if(file.getFileName().toString().equals("session.lock")){
            FileChannel channel=FileChannel.open(file,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS);locks.add(channel);
            try{if(channel.tryLock(0,Long.MAX_VALUE,true)==null)throw new IOException("migration.running");}
            catch(java.nio.channels.OverlappingFileLockException inUse){throw new IOException("migration.running");}
        }
    }
    /** Modrinth shares selected root options through its own synced-options store. */
    private static Path readableContentFile(Path source,Path file)throws IOException {
        if(!Files.isSymbolicLink(file))return file;
        String name=file.getFileName().toString();
        if(!Objects.equals(file.getParent(),source)||!Set.of("options.txt","optionsof.txt","optionsshaders.txt","servers.dat","servers.dat_old","hotbar.nbt").contains(name))throw new IOException("migration.link");
        Path profiles=source.getParent();
        if(profiles==null||!"profiles".equals(profiles.getFileName().toString())||profiles.getParent()==null)throw new IOException("migration.link");
        Path store=profiles.getParent().resolve("synced-options");
        if(Files.isSymbolicLink(store)||!Files.isDirectory(store,LinkOption.NOFOLLOW_LINKS))throw new IOException("migration.link");
        Path target=file.toRealPath();
        if(!target.startsWith(store.toRealPath())||!Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS))throw new IOException("migration.link");
        return target;
    }
    private static List<Path> contentFiles(Path source)throws IOException{
        var result=new ArrayList<Path>();
        try(var children=Files.list(source)){
            for(Path child:children.sorted().toList()){
                String name=child.getFileName().toString().toLowerCase(Locale.ROOT);
                if(!DIRECTORIES.contains(name)&&!FILES.contains(name))continue;
                if(Files.isSymbolicLink(child)){
                    readableContentFile(source,child);
                    result.add(child);
                    continue;
                }
                if(DIRECTORIES.contains(name)&&Files.isDirectory(child,LinkOption.NOFOLLOW_LINKS))try(var tree=Files.walk(child)){
                    for(var iterator=tree.iterator();iterator.hasNext();){Path p=iterator.next();interrupted();if(Files.isSymbolicLink(p))throw new IOException("migration.link");if(Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))result.add(p);else if(!Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS))throw new IOException("migration.link");if(result.size()>250000)throw new IOException("migration.tooLarge");}
                }
                else if(FILES.contains(name)&&Files.isRegularFile(child,LinkOption.NOFOLLOW_LINKS))result.add(child);
            }
        }
        result.sort(Comparator.naturalOrder());return result;
    }
    public static void removeTree(Path root)throws IOException{if(!Files.exists(root,LinkOption.NOFOLLOW_LINKS))return;try(var files=Files.walk(root)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    private static boolean version(String s){return s!=null&&s.matches("[A-Za-z0-9][A-Za-z0-9._+\\-]{0,99}");}
    private static String hash(String s){return HexFormat.of().formatHex(digest().digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}
    private static MessageDigest digest(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}}
    private static void interrupted()throws InterruptedIOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("migration.cancelled");}
}
