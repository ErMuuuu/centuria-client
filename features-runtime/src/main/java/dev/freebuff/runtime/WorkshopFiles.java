package dev.freebuff.runtime;

import com.google.gson.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Bounded, atomic local configuration IO. Never follows profile-selected paths. */
public final class WorkshopFiles {
    private WorkshopFiles() {}
    public static JsonObject read(Path file,int limit)throws IOException {
        if(!Files.exists(file,LinkOption.NOFOLLOW_LINKS))return new JsonObject();
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>limit)throw new IOException("Invalid configuration file");
        try{return new JsonParser().parse(new String(Files.readAllBytes(file),StandardCharsets.UTF_8)).getAsJsonObject();}
        catch(RuntimeException malformed){throw new IOException("Invalid JSON configuration",malformed);}
    }
    public static void write(Path file,JsonObject json)throws IOException {
        Path parent=file.toAbsolutePath().getParent();Files.createDirectories(parent);
        if(Files.isSymbolicLink(file))throw new IOException("Configuration is a symbolic link");
        if(dev.freebuff.centuria.config.SettingsBackups.eligible(file))dev.freebuff.centuria.config.SettingsBackups.snapshot(file);
        Path temp=Files.createTempFile(parent,"centuria-",".tmp");
        try{Files.write(temp,new GsonBuilder().setPrettyPrinting().create().toJson(json).getBytes(StandardCharsets.UTF_8));
            try{Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException unsupported){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
}
