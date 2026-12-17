package dev.freebuff.launcher.update;

import dev.freebuff.launcher.config.*;
import dev.freebuff.launcher.modpack.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Child JVM deliberately runs from the old image; a separate copied JVM must replace it after exit. */
public final class PackagedUpdateCheck {
    public static void main(String[] args)throws Exception{
        Path root=Path.of(args[1]).toAbsolutePath();
        if(args[0].equals("finish")){finish(root);return;}
        Path app=root.resolve("installed/app"),data=root.resolve("user data"),archive=Path.of(args[2]);String version=args[3],platform=args[4];boolean win=platform.startsWith("windows");
        LauncherPaths paths=new LauncherPaths(data);paths.createDefaults();
        Files.writeString(data.resolve("accounts.json"),"{\"accounts\":[],\"marker\":\"retained legacy metadata\"}");
        Files.writeString(data.resolve("microsoft-accounts.json"),"{\"version\":1,\"accounts\":[],\"activeUuid\":null,\"marker\":\"retained official metadata\"}");
        Files.writeString(data.resolve("settings.json"),"{\"theme\":\"dark\",\"themeModeVersion\":1,\"discordPresence\":false}");
        ModpackManager packs=new ModpackManager(paths);packs.modpacks().add(new Modpack("Retained Test Pack","1.21.1","0.16.10"));packs.save();BundledPacks.ensure(packs);
        Path world=data.resolve("modpacks/Retained Test Pack/saves/test-world/level.dat");Files.createDirectories(world.getParent());Files.writeString(world,"synthetic world bytes");
        Path vault=data.resolve("vault/synthetic.bin");Files.createDirectories(vault.getParent());Files.writeString(vault,"synthetic opaque vault bytes; not a credential");
        new GameProxy(GameProxy.Type.SOCKS5,"127.0.0.1",1080).save(paths);
        Properties snapshot=new Properties();for(String name:List.of("accounts.json","microsoft-accounts.json","modpacks.json","game-proxy.json","modpacks/Retained Test Pack/saves/test-world/level.dat","vault/synthetic.bin"))snapshot.setProperty(name,UpdateArchive.sha256(data.resolve(name)));
        try(OutputStream out=Files.newOutputStream(root.resolve("snapshot.properties"))){snapshot.store(out,"Synthetic data baseline");}
        UpdateService service=new UpdateService(new UpdateService.Source(){
            public String text(String url){throw new AssertionError("Offline fixture");}
            public void download(String url,Path to,java.util.function.LongConsumer progress,long limit)throws IOException{if(Files.size(archive)>limit)throw new IOException("Fixture too large");Files.copy(archive,to);progress.accept(Files.size(to));}
        });
        UpdateService.Release release=new UpdateService.Release(version,platform,archive.getFileName().toString(),UpdateArchive.sha256(archive),UpdateService.RELEASES+"/download/v"+version+"/"+archive.getFileName(),"b".repeat(40),Files.size(archive));
        Path exe=app.resolve(win?"Centuria Launcher.exe":"bin/Centuria Launcher");
        Path plan=service.prepare(release,new UpdateService.Installation(app,exe,win,false),data,n->{});
        Files.writeString(root.resolve("plan-path.txt"),plan.toString());UpdateService.launchHelper(plan);
        System.out.println("PASS: staged/verified complete native image; copied helper JVM ready. Exiting old image JVM.");
    }
    static void finish(Path root)throws Exception{
        Path plan=Path.of(Files.readString(root.resolve("plan-path.txt"))),stage=plan.getParent(),data=root.resolve("user data");
        long deadline=System.nanoTime()+java.time.Duration.ofSeconds(100).toNanos();Properties result=new Properties();
        try{
            while(System.nanoTime()<deadline){Path file=data.resolve("update-result.properties");if(Files.isRegularFile(file)){try(InputStream in=Files.newInputStream(file)){result.load(in);}if(result.getProperty("state")!=null)break;}Thread.sleep(200);}
            if(!"updated".equals(result.getProperty("state")))throw new AssertionError("Native updater failed; see "+stage.resolve("update.log"));
            Properties snapshot=new Properties();try(InputStream in=Files.newInputStream(root.resolve("snapshot.properties"))){snapshot.load(in);}
            for(String name:snapshot.stringPropertyNames())if(!snapshot.getProperty(name).equals(UpdateArchive.sha256(data.resolve(name))))throw new AssertionError("User file changed: "+name);
            if(!Files.isRegularFile(stage.resolve("previous-app/old-marker"))||Files.exists(root.resolve("installed/app/old-marker")))throw new AssertionError("Whole app image was not replaced with recoverable previous image");
            long pid=Long.parseLong(Files.readString(stage.resolve("new-pid")).trim());if(ProcessHandle.of(pid).filter(ProcessHandle::isAlive).isEmpty())throw new AssertionError("Restarted native launcher is not running");
            System.out.println("PASS: native launcher replaced and restarted; ready acknowledgement received; account metadata, opaque vault, proxy, modpack registry and world bytes unchanged");
        }finally{
            if(Files.exists(stage.resolve("new-pid"))){long pid=Long.parseLong(Files.readString(stage.resolve("new-pid")).trim());ProcessHandle.of(pid).ifPresent(process->{process.descendants().forEach(ProcessHandle::destroy);process.destroy();try{process.onExit().get(10,java.util.concurrent.TimeUnit.SECONDS);}catch(Exception ignored){process.destroyForcibly();}});}
        }
    }
}
