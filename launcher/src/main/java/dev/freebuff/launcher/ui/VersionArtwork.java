package dev.freebuff.launcher.ui;

import com.google.gson.JsonObject;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.game.AssetDownloader;
import dev.freebuff.launcher.game.VersionManifest;
import dev.freebuff.launcher.util.Json;
import javafx.scene.image.Image;
import java.nio.file.Files;
import java.util.zip.ZipFile;

/** Reads verified title artwork on an image worker, decoded to a bounded preview size. */
public final class VersionArtwork {
    private static final String PANORAMA = "minecraft/textures/gui/title/background/panorama_0.png";
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private VersionArtwork() { }
    public static Image load(LauncherPaths paths,String version) {
        try {
            var metadataFile=paths.versionJson(version);
            if(Files.isRegularFile(metadataFile)&&Files.size(metadataFile)>MAX_BYTES)return null;
            JsonObject metadata=Files.isRegularFile(metadataFile)
                    ?Json.parseFile(metadataFile).getAsJsonObject():new VersionManifest(paths).versionJson(version);
            var assets=new AssetDownloader(paths);
            JsonObject index=assets.ensureIndex(metadata);
            if(index!=null){
                JsonObject objects=index.getAsJsonObject("objects");
                if(objects.has(PANORAMA)){
                    var file=assets.ensureObject(objects.getAsJsonObject(PANORAMA),MAX_BYTES);
                    Image image=new Image(file.toUri().toString(),1600,800,true,true,false);
                    if(!image.isError()&&image.getWidth()>1)return image;
                }
            }
            if(Files.isRegularFile(paths.versionJar(version))){
                try(ZipFile jar=new ZipFile(paths.versionJar(version).toFile())){
                    var entry=jar.getEntry("assets/"+PANORAMA);
                    if(entry!=null&&!entry.isDirectory()&&entry.getSize()<=MAX_BYTES){
                        try(var input=jar.getInputStream(entry)){
                            byte[] bytes=input.readNBytes(MAX_BYTES+1);
                            if(bytes.length>MAX_BYTES)return null;
                            Image image=new Image(new java.io.ByteArrayInputStream(bytes),1600,800,true,true);
                            if(!image.isError()&&image.getWidth()>1)return image;
                        }
                    }
                }
            }
        }catch(InterruptedException cancelled){Thread.currentThread().interrupt();}
        catch(Exception unavailable){/* Artwork failure keeps the original local fallback. */}
        return null;
    }
}
