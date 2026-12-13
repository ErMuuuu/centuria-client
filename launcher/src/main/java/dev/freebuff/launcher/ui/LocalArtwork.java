package dev.freebuff.launcher.ui;
import dev.freebuff.launcher.LauncherApp;
import javafx.scene.image.Image;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Local artwork only: metadata/decode run off FX, with small consumer-sized, bounded variants. */
final class LocalArtwork {
    private record Key(Path path,long size,FileTime modified,int width,int height){}
    private static final Map<Key,CompletableFuture<Image>> cache=new LinkedHashMap<>(8,0.75f,true){
        protected boolean removeEldestEntry(Map.Entry<Key,CompletableFuture<Image>> e){return size()>8;}
    };
    private LocalArtwork(){}
    static CompletableFuture<Image> load(Path path){return load(path,4096,2048);}
    static CompletableFuture<Image> load(Path path,int width,int height){
        CompletableFuture<Image> result=new CompletableFuture<>();
        LauncherApp.invokeAsync(()->{
            try{
                Path file=path.toAbsolutePath().normalize();var attributes=Files.readAttributes(file,BasicFileAttributes.class);
                if(!attributes.isRegularFile()){result.complete(null);return;}
                Key key=new Key(file,attributes.size(),attributes.lastModifiedTime(),width,height);
                CompletableFuture<Image> shared;boolean owner=false;
                synchronized(cache){shared=cache.get(key);if(shared==null){shared=new CompletableFuture<>();cache.put(key,shared);owner=true;}}
                shared.whenComplete((image,error)->result.complete(error==null?image:null));
                if(owner){
                    try{
                        int[] dimensions=dimensions(file,width,height);
                        Image image=new Image(file.toUri().toString(),dimensions[0],dimensions[1],true,true,false);
                        shared.complete(image.isError()||image.getWidth()<=0?null:image);
                    }catch(Exception unavailable){shared.complete(null);}
                }
            }catch(Exception unavailable){result.complete(null);}
        });
        return result;
    }
    private static int[] dimensions(Path file,int width,int height)throws java.io.IOException{
        try(var input=javax.imageio.ImageIO.createImageInputStream(file.toFile())){
            if(input==null)return new int[]{width,height};
            var readers=javax.imageio.ImageIO.getImageReaders(input);
            if(!readers.hasNext())return new int[]{width,height};
            var reader=readers.next();
            try{reader.setInput(input,true,true);return new int[]{Math.min(width,reader.getWidth(0)),Math.min(height,reader.getHeight(0))};}
            finally{reader.dispose();}
        }
    }
}