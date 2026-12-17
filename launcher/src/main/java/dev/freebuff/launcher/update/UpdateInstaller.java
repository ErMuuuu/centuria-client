package dev.freebuff.launcher.update;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

/** Standalone JDK-only helper. Never edits the user's data tree or kills a running game. */
public final class UpdateInstaller {
    private UpdateInstaller() { }
    public static void main(String[] args)throws Exception{
        if(args.length!=1)throw new IOException("Missing update plan");
        Path file=Path.of(args[0]).toAbsolutePath().normalize(),stage=file.getParent();
        Properties p=new Properties();try(InputStream in=Files.newInputStream(file)){p.load(in);}
        Path app=Path.of(p.getProperty("app")).toAbsolutePath().normalize(),candidate=Path.of(p.getProperty("candidate")).toAbsolutePath().normalize(),data=Path.of(p.getProperty("data")).toAbsolutePath().normalize();
        if(!stage.getFileName().toString().startsWith(".centuria-update-")||!stage.getParent().equals(app.getParent())||!candidate.startsWith(stage)||candidate.equals(stage)||data.startsWith(app)||app.startsWith(data))throw new IOException("Unsafe update plan");
        rejectLinks(app);rejectLinks(candidate);rejectLinks(stage);
        Path physicalApp=app.toRealPath(),physicalData=data.toRealPath();
        if(physicalData.startsWith(physicalApp)||physicalApp.startsWith(physicalData))throw new IOException("Application and data paths overlap");
        Files.writeString(stage.resolve("helper-ready"),"ready",StandardOpenOption.CREATE_NEW);
        long parent=Long.parseLong(p.getProperty("parent"));
        try{ProcessHandle.of(parent).ifPresent(handle->{try{handle.onExit().get(90,java.util.concurrent.TimeUnit.SECONDS);}catch(Exception e){throw new IllegalStateException("Launcher did not exit",e);}});}catch(RuntimeException e){result(data,"failed",stage);throw e;}
        try(FileChannel channel=FileChannel.open(app.getParent().resolve(".centuria-update.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);var lock=channel.tryLock()){
            if(lock==null)throw new IOException("Another update is running");
            String cfg=p.getProperty("cfg");if(cfg!=null&&!UpdateArchive.sha256(app.resolve(cfg)).equals(p.getProperty("baseDigest")))throw new IOException("Application changed while updating");
            Path backup=stage.resolve("previous-app");
            apply(app,candidate,backup,()->healthyRestart(p,stage,data),()->restart(p,data,null));
            result(data,"updated",stage);
            // The previous image remains in this owned directory for recovery. User data is elsewhere.
            System.out.println("Update installed and new launcher reported ready; previous image retained at "+backup);
        }catch(Exception e){result(data,"failed",stage);throw e;}
    }
    @FunctionalInterface public interface Health { boolean start()throws Exception; }
    @FunctionalInterface public interface Recovery { void start()throws Exception; }
    /** Same-volume directory moves; restore the complete previous image on any failed launch. */
    public static void apply(Path app,Path candidate,Path backup,Health launch,Recovery recover)throws Exception{
        move(app,backup);boolean installed=false;
        try{
            move(candidate,app);installed=true;
            if(!launch.start())throw new IOException("Updated launcher did not become ready");
        }catch(Exception failure){
            try{
                if(installed)move(app,candidate);
                move(backup,app);recover.start();
            }catch(Exception recovery){failure.addSuppressed(recovery);}
            throw failure;
        }
    }
    private static void move(Path from,Path to)throws IOException,InterruptedException{
        IOException last=null;for(int n=0;n<30;n++)try{Files.move(from,to);return;}catch(IOException e){last=e;Thread.sleep(200);}throw last;
    }
    private static boolean healthyRestart(Properties p,Path stage,Path data)throws Exception{
        Path ready=stage.resolve("ready-"+UUID.randomUUID());Process child=restart(p,data,ready);boolean healthy=false;
        try{
            Files.writeString(stage.resolve("new-pid"),Long.toString(child.pid()));
            long deadline=System.nanoTime()+Duration.ofSeconds(45).toNanos();
            while(child.isAlive()&&System.nanoTime()<deadline){
                if(Files.isRegularFile(ready,LinkOption.NOFOLLOW_LINKS)){healthy=true;return true;}
                Thread.sleep(200);
            }
            return false;
        }finally{
            if(!healthy){child.destroy();if(!child.waitFor(10,java.util.concurrent.TimeUnit.SECONDS)){child.destroyForcibly();child.waitFor(10,java.util.concurrent.TimeUnit.SECONDS);}}
        }
    }
    private static Process restart(Properties p,Path data,Path ready)throws IOException{
        String executable=p.getProperty("restart");ProcessBuilder builder=Boolean.parseBoolean(p.getProperty("nixos"))?new ProcessBuilder("bash",executable):new ProcessBuilder(executable);
        builder.directory(Path.of(p.getProperty("app")).getParent().toFile());
        var env=builder.environment();env.remove("_JPACKAGE_LAUNCHER");env.remove("JAVA_TOOL_OPTIONS");env.remove("JDK_JAVA_OPTIONS");env.remove("_JAVA_OPTIONS");env.remove("LD_LIBRARY_PATH");
        env.put("CENTURIA_DATA_ROOT",data.toString());env.remove("CENTURIA_UPDATE_READY");if(ready!=null)env.put("CENTURIA_UPDATE_READY",ready.toString());
        builder.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(data.resolve("logs/update-restart.log").toFile()));return builder.start();
    }
    private static void result(Path data,String state,Path stage){
        try{Properties p=new Properties();p.setProperty("state",state);p.setProperty("recovery",stage.toString());try(OutputStream out=Files.newOutputStream(data.resolve("update-result.properties"))){p.store(out,"Centuria update result");}}catch(IOException ignored){}
    }
    private static void rejectLinks(Path path)throws IOException{
        for(Path p=path;p!=null;p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("Symlink application path is unsupported");
    }
    public static void copyTree(Path source,Path destination)throws IOException{
        Files.createDirectory(destination);
        try(var files=Files.walk(source)){
            for(Path from:files.toList()){
                if(from.equals(source))continue;if(Files.isSymbolicLink(from))throw new IOException("Linked runtime entry is unsupported");
                Path to=destination.resolve(source.relativize(from));if(Files.isDirectory(from))Files.createDirectory(to);else Files.copy(from,to,StandardCopyOption.COPY_ATTRIBUTES);
            }
        }
    }
    public static void deleteTree(Path root)throws IOException{
        if(!Files.exists(root,LinkOption.NOFOLLOW_LINKS))return;
        try(var files=Files.walk(root)){for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}
    }
}
