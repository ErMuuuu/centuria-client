package dev.freebuff.launcher.update;

import dev.freebuff.launcher.config.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.LongConsumer;
import java.util.zip.*;

/** Synthetic metadata/files only. Exercises updates, rollback and user-data preservation on Windows/Linux. */
public final class UpdaterCheck {
    static int checks;
    public static void main(String[] args)throws Exception{
        require(UpdateService.compare("1.10.0","1.9.9")>0,"Numeric version ordering");require(UpdateService.compare("1.1.0","1.1.0")==0,"Equal version");
        reject(()->UpdateService.compare("1.2.0-rc","1.1.0"),"Stable versions only");
        Path root=Files.createTempDirectory("centuria-update check ");
        try{
            metadata();archive(root);install(root);proxy(root);
            System.out.println("PASS: "+checks+" updater/version/provenance/archive/rollback/data-preservation/proxy-setting checks");
        }finally{UpdateInstaller.deleteTree(root);}
    }
    static void metadata()throws Exception{
        String name="Centuria-Client-1.2.0-windows-x86_64.zip",hash="a".repeat(64),commit="b".repeat(40),base=UpdateService.RELEASES+"/download/v1.2.0/";
        String json="{\"draft\":false,\"prerelease\":false,\"tag_name\":\"v1.2.0\",\"target_commitish\":\""+commit+"\",\"assets\":[{\"name\":\""+name+"\",\"browser_download_url\":\""+base+name+"\",\"size\":10,\"digest\":\"sha256:"+hash+"\"},{\"name\":\"SHA256SUMS.txt\",\"browser_download_url\":\""+base+"SHA256SUMS.txt\",\"size\":200}]}";
        UpdateService valid=service(json,hash+"  "+name+"\n");
        require(valid.check("1.1.0","windows-x86_64").orElseThrow().checksum().equals(hash),"Matching fixed-repo asset and both digests");
        require(valid.check("1.2.0","windows-x86_64").isEmpty(),"No repeated update");require(valid.check("2.0.0","windows-x86_64").isEmpty(),"No downgrade");
        require(service(json.replace("\"draft\":false","\"draft\":true"),"").check("1.1.0","windows-x86_64").isEmpty(),"Draft is never installed");
        require(service(json.replace("\"prerelease\":false","\"prerelease\":true"),"").check("1.1.0","windows-x86_64").isEmpty(),"Prerelease is never installed");
        reject(()->service(json,"c".repeat(64)+"  "+name).check("1.1.0","windows-x86_64"),"Mismatched checksum rejected");
        reject(()->service(json.replace(base+name,"https://example.invalid/evil.zip"),hash+"  "+name).check("1.1.0","windows-x86_64"),"External asset source rejected");
        reject(()->valid.check("1.1.0","linux-x86_64"),"Missing platform rejected");
    }
    static UpdateService service(String json,String sums){return new UpdateService(new UpdateService.Source(){
        public String text(String url){return url.endsWith("/latest")?json:sums;}
        public void download(String url,Path file,LongConsumer progress,long limit){throw new AssertionError("Metadata check must not download payload");}
    });}
    static void archive(Path root)throws Exception{
        Path good=root.resolve("good.zip");zip(good,Map.of("bundle/app/data.txt","payload"));UpdateArchive.extract(good,root.resolve("good"),true);
        Path bundle=root.resolve("good/bundle"),file=bundle.resolve("app/data.txt");Files.writeString(bundle.resolve("FILES.sha256"),UpdateArchive.sha256(file)+"  app/data.txt\n");UpdateArchive.verifyFiles(bundle);checks++;
        Files.writeString(file,"tampered");reject(()->UpdateArchive.verifyFiles(bundle),"Modified extracted file rejected");
        for(String path:List.of("../outside","/absolute","C:/escape","bundle/../../outside","bundle\\escape")){
            Path zip=root.resolve("bad-"+checks+".zip"),out=root.resolve("bad-"+checks);zip(zip,Map.of(path,"bad"));reject(()->UpdateArchive.extract(zip,out,true),"Archive path escape rejected");
        }
        require(!Files.exists(root.resolve("outside")),"No path traversal output");
    }
    static void zip(Path file,Map<String,String> entries)throws Exception{try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(file))){for(var e:entries.entrySet()){zip.putNextEntry(new ZipEntry(e.getKey()));zip.write(e.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();}}}
    static void install(Path root)throws Exception{
        Path data=root.resolve("user data"),app=root.resolve("app"),candidate=root.resolve("candidate"),backup=root.resolve("previous");Files.createDirectories(data.resolve("modpacks/test/saves/world"));Files.writeString(data.resolve("accounts.json"),"synthetic-account-marker");Files.writeString(data.resolve("modpacks/test/saves/world/level.dat"),"synthetic-world-marker");Files.writeString(data.resolve("modpacks.json"),"synthetic-pack-marker");
        Map<Path,String> snapshot=new HashMap<>();try(var files=Files.walk(data)){for(Path p:files.filter(Files::isRegularFile).toList())snapshot.put(p,UpdateArchive.sha256(p));}
        Files.createDirectory(app);Files.writeString(app.resolve("version"),"old");Files.createDirectory(candidate);Files.writeString(candidate.resolve("version"),"new");
        UpdateInstaller.apply(app,candidate,backup,()->Files.readString(app.resolve("version")).equals("new"),()->{throw new AssertionError("Successful update rolled back");});require(Files.readString(app.resolve("version")).equals("new")&&Files.readString(backup.resolve("version")).equals("old"),"Application image replaced, previous image retained");
        Path next=root.resolve("next"),previous=root.resolve("rollback");Files.createDirectory(next);Files.writeString(next.resolve("version"),"broken");boolean[] restored={false};
        reject(()->UpdateInstaller.apply(app,next,previous,()->false,()->restored[0]=Files.readString(app.resolve("version")).equals("new")),"Failed readiness triggers rollback");require(restored[0],"Previous image restarted after rollback");
        for(var e:snapshot.entrySet())require(e.getValue().equals(UpdateArchive.sha256(e.getKey())),"Account, pack and world bytes unchanged");
        Path nested=app.resolve("user-data"),alias=root.resolve("data-alias");Files.createDirectories(nested);
        try{
            Files.createSymbolicLink(alias,nested);
            UpdateService.Release release=new UpdateService.Release("1.2.0","linux-x86_64","fixture.tar.gz","a".repeat(64),"unused","b".repeat(40),1);
            reject(()->service("","").prepare(release,new UpdateService.Installation(app,app.resolve("bin/Centuria Launcher"),false,false),alias,n->{}),"Linked data inside the app is refused before any download");
        }catch(UnsupportedOperationException|java.nio.file.FileSystemException unavailable){System.out.println("SKIP: symbolic-link fixture is unavailable on this filesystem");}
        UpdateGate.beginLaunch();require(!UpdateGate.beginUpdate(),"Preparing game blocks updates");UpdateGate.endLaunch();require(UpdateGate.beginUpdate(),"Idle update reservation");reject(UpdateGate::beginLaunch,"Installing update blocks game launch");UpdateGate.cancelUpdate();
    }
    static void proxy(Path root)throws Exception{
        LauncherPaths paths=new LauncherPaths(root.resolve("settings"));new GameProxy(GameProxy.Type.SOCKS5,"example.com",1080).save(paths);require(GameProxy.load(paths).equals(new GameProxy(GameProxy.Type.SOCKS5,"example.com",1080)),"Proxy persistence round trip");
        reject(()->new GameProxy(GameProxy.Type.HTTP,"http://example.com",80),"Proxy expects host only");reject(()->new GameProxy(GameProxy.Type.SOCKS5,"example.com",65536),"Invalid proxy port");
        require(dev.freebuff.launcher.ui.LaunchService.failureKey(new IOException("proxy.fabricRequired")).equals("proxy.fabricRequired"),"Unsupported pack shows the actionable proxy error");
        require(dev.freebuff.launcher.ui.LaunchService.failureKey(new IOException("proxy.invalid")).equals("proxy.invalid"),"Corrupt settings show the actionable proxy error");
        Files.writeString(paths.root().resolve("game-proxy.json"),"broken");reject(()->GameProxy.load(paths),"Corrupt proxy setting must not silently connect directly");
    }
    interface Task {void run()throws Exception;}
    static void reject(Task task,String message)throws Exception{try{task.run();}catch(Exception expected){checks++;return;}throw new AssertionError(message);}
    static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);checks++;}
}
