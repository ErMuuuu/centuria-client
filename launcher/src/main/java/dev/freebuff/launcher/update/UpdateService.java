package dev.freebuff.launcher.update;

import com.google.gson.*;
import dev.freebuff.launcher.util.Http;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.LongConsumer;

/** Public, fixed-repository stable releases only. No GitHub account/token is used. */
public final class UpdateService {
    public static final String REPO="ErMuuuu/centuria-client";
    public static final String RELEASES="https://github.com/"+REPO+"/releases";
    interface Source {
        String text(String url)throws IOException,InterruptedException;
        void download(String url,Path file,LongConsumer progress,long limit)throws IOException,InterruptedException;
    }
    private final Source source;
    public UpdateService(){this(new Source(){
        public String text(String url)throws IOException,InterruptedException{return Http.getString(url);}
        public void download(String url,Path file,LongConsumer progress,long limit)throws IOException,InterruptedException{Http.downloadToFile(url,file,progress,limit);}
    });}
    UpdateService(Source source){this.source=source;}
    public record Release(String version,String platform,String archive,String checksum,String url,String commit,long size) { }
    public record Installation(Path app,Path executable,boolean windows,boolean nixos) {
        public static Optional<Installation> current(){
            String path=System.getProperty("jpackage.app-path");if(path==null||path.isBlank())return Optional.empty();
            boolean win=System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows");
            boolean linux=System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("linux");
            String arch=System.getProperty("os.arch","");if((!win&&!linux)||!(arch.equals("amd64")||arch.equals("x86_64")))return Optional.empty();
            Path exe=Path.of(path).toAbsolutePath().normalize(),app=win?exe.getParent():exe.getParent().getParent();
            Path cfg=app.resolve(win?"app/Centuria Launcher.cfg":"lib/app/Centuria Launcher.cfg");
            if("1".equals(System.getenv("CENTURIA_NIXOS_RUNTIME"))||!Files.isWritable(app.getParent())||!Files.isRegularFile(exe)||!Files.isRegularFile(cfg)||!Files.isDirectory(app.resolve(win?"runtime":"lib/runtime")))return Optional.empty();
            return Optional.of(new Installation(app,exe,win,"1".equals(System.getenv("CENTURIA_NIXOS_RUNTIME"))));
        }
        public String platform(){return windows?"windows-x86_64":nixos?"nixos-x86_64":"linux-x86_64";}
    }
    public static String currentVersion(){
        String v=System.getProperty("jpackage.app-version");if(v!=null&&v.matches("[0-9]+\\.[0-9]+\\.[0-9]+"))return v;
        Properties p=new Properties();try(InputStream in=UpdateService.class.getResourceAsStream("/centuria-version.properties")){if(in!=null)p.load(in);}catch(IOException ignored){}
        return p.getProperty("version","1.1.0");
    }
    public static int compare(String a,String b){
        if(!a.matches("[0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8}")||!b.matches("[0-9]{1,8}\\.[0-9]{1,8}\\.[0-9]{1,8}"))throw new IllegalArgumentException("Invalid release version");
        String[] x=a.split("\\."),y=b.split("\\.");for(int i=0;i<3;i++){int c=Integer.compare(Integer.parseInt(x[i]),Integer.parseInt(y[i]));if(c!=0)return c;}return 0;
    }
    public Optional<Release> check(String current,String platform)throws IOException,InterruptedException{
        JsonObject json=JsonParser.parseString(source.text("https://api.github.com/repos/"+REPO+"/releases/latest")).getAsJsonObject();
        if(json.get("draft").getAsBoolean()||json.get("prerelease").getAsBoolean())return Optional.empty();
        String tag=json.get("tag_name").getAsString();if(!tag.startsWith("v"))throw new IOException("Invalid release tag");String version=tag.substring(1);
        if(compare(version,current)<=0)return Optional.empty();
        String name="Centuria-Client-"+version+"-"+platform+(platform.startsWith("windows")?".zip":".tar.gz");
        JsonObject archive=null,checksums=null;
        for(JsonElement e:json.getAsJsonArray("assets")){JsonObject a=e.getAsJsonObject();if(a.get("name").getAsString().equals(name))archive=a;if(a.get("name").getAsString().equals("SHA256SUMS.txt"))checksums=a;}
        if(archive==null||checksums==null)throw new IOException("Release has no matching platform package");
        String base=RELEASES+"/download/"+tag+"/";
        if(!archive.get("browser_download_url").getAsString().equals(base+name)||!checksums.get("browser_download_url").getAsString().equals(base+"SHA256SUMS.txt"))throw new IOException("Unexpected update source");
        long size=archive.get("size").getAsLong();if(size<1||size>512L*1024*1024||checksums.get("size").getAsLong()>65536)throw new IOException("Update package too large");
        String checksum=null;for(String line:source.text(base+"SHA256SUMS.txt").split("\\R"))if(line.matches("[0-9a-fA-F]{64}  "+java.util.regex.Pattern.quote(name))){if(checksum!=null)throw new IOException("Duplicate checksum");checksum=line.substring(0,64).toLowerCase(Locale.ROOT);}
        if(checksum==null||!archive.has("digest")||!archive.get("digest").getAsString().equals("sha256:"+checksum))throw new IOException("Release digest mismatch");
        String commit=json.get("target_commitish").getAsString();if(!commit.matches("[0-9a-f]{40}"))throw new IOException("Release commit is not pinned");
        return Optional.of(new Release(version,platform,name,checksum,base+name,commit,size));
    }
    /** The helper and its JVM live outside both app trees, so Windows can rename either image. */
    public Path prepare(Release release,Installation install,Path dataRoot,LongConsumer progress)throws Exception{
        Path app=install.app().toRealPath(),data=dataRoot.toAbsolutePath().normalize();
        Path physicalData=data.toRealPath();
        if(physicalData.startsWith(app)||app.startsWith(physicalData)||Files.isSymbolicLink(install.app()))throw new IOException("Application and user data must be separate");
        if(!Files.isWritable(app.getParent()))throw new IOException("Application folder is not writable");
        Path stage=Files.createTempDirectory(app.getParent(),".centuria-update-");
        try{
            Path archive=stage.resolve(release.archive());source.download(release.url(),archive,progress,Math.min(512L*1024*1024,release.size()));
            if(Files.size(archive)!=release.size()||!UpdateArchive.sha256(archive).equals(release.checksum()))throw new IOException("Downloaded update checksum mismatch");
            Path extracted=stage.resolve("package");UpdateArchive.extract(archive,extracted,install.windows());
            Path bundle=extracted.resolve("Centuria-Client-"+release.version()+"-"+release.platform());
            UpdateArchive.verifyFiles(bundle);
            JsonObject info=JsonParser.parseString(Files.readString(bundle.resolve("release-info.json"))).getAsJsonObject();
            if(!info.get("version").getAsString().equals(release.version())||!info.get("commit").getAsString().equals(release.commit())||!info.get("platform").getAsString().equals(release.platform())||info.get("personal_data_included").getAsBoolean())throw new IOException("Update provenance mismatch");
            Path candidate=bundle.resolve("app"),runtime=candidate.resolve(install.windows()?"runtime":"lib/runtime"),jars=candidate.resolve(install.windows()?"app":"lib/app");
            Path jar=jars.resolve("launcher-"+release.version()+".jar");
            String cfg=Files.readString(candidate.resolve(install.windows()?"app/Centuria Launcher.cfg":"lib/app/Centuria Launcher.cfg"));
            if(!cfg.lines().anyMatch(line->line.equals("java-options=-Djpackage.app-version="+release.version())))throw new IOException("Packaged version mismatch");
            if(!Files.isRegularFile(jar)||!Files.isRegularFile(runtime.resolve(install.windows()?"bin/java.exe":"bin/java")))throw new IOException("Incomplete update image");
            UpdateInstaller.copyTree(runtime,stage.resolve("helper-runtime"));Files.copy(jar,stage.resolve("helper.jar"));
            Properties plan=new Properties();plan.setProperty("parent",Long.toString(ProcessHandle.current().pid()));plan.setProperty("app",app.toString());plan.setProperty("candidate",candidate.toString());plan.setProperty("data",data.toString());plan.setProperty("windows",Boolean.toString(install.windows()));plan.setProperty("nixos",Boolean.toString(install.nixos()));
            // In NixOS retain the outer FHS entrypoint; other installations restart the native image.
            plan.setProperty("restart",install.nixos()?app.getParent().resolve("Centuria-Client.sh").toString():install.executable().toString());
            plan.setProperty("cfg",install.windows()?"app/Centuria Launcher.cfg":"lib/app/Centuria Launcher.cfg");plan.setProperty("baseDigest",UpdateArchive.sha256(app.resolve(plan.getProperty("cfg"))));
            Path file=stage.resolve("update.properties");try(OutputStream out=Files.newOutputStream(file)){plan.store(out,"Centuria update plan");}
            Files.delete(archive);return file;
        }catch(Exception e){UpdateInstaller.deleteTree(stage);throw e;}
    }
    public static void launchHelper(Path plan)throws IOException{
        Path stage=plan.getParent();boolean win=System.getProperty("os.name","").toLowerCase(Locale.ROOT).startsWith("windows");
        ProcessBuilder builder=new ProcessBuilder(stage.resolve("helper-runtime/bin/"+(win?"java.exe":"java")).toString(),"-cp",stage.resolve("helper.jar").toString(),UpdateInstaller.class.getName(),plan.toString());
        builder.environment().remove("JAVA_TOOL_OPTIONS");builder.environment().remove("JDK_JAVA_OPTIONS");builder.environment().remove("_JAVA_OPTIONS");builder.environment().remove("_JPACKAGE_LAUNCHER");
        builder.redirectErrorStream(true).redirectOutput(stage.resolve("update.log").toFile());Process process=builder.start();
        long deadline=System.nanoTime()+java.time.Duration.ofSeconds(15).toNanos();
        while(process.isAlive()&&System.nanoTime()<deadline){
            if(Files.isRegularFile(stage.resolve("helper-ready"),LinkOption.NOFOLLOW_LINKS))return;
            try{Thread.sleep(100);}catch(InterruptedException e){Thread.currentThread().interrupt();process.destroy();throw new IOException("Update cancelled",e);}
        }
        process.destroy();throw new IOException("Update helper did not start");
    }
}
