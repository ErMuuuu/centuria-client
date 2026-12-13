package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.auth.MinecraftSkinService;
import javafx.scene.image.*;
import java.io.ByteArrayInputStream;
import java.util.*;import java.util.concurrent.*;

/** Small public-image cache. No account credentials, no scene nodes, no background animation. */
final class PreparedSkinAssets {
    static final int WIDTH=320,HEIGHT=380;
    record Assets(Image texture,Image head24,Image head48,Image firstFrame,int[] pixels,boolean slim){}
    private static final ConcurrentHashMap<MinecraftSkinService.Skin,CompletableFuture<Assets>> CACHE=new ConcurrentHashMap<>();
    private static final Deque<MinecraftSkinService.Skin> ORDER=new ArrayDeque<>();
    static void forget(MinecraftSkinService.Skin skin){if(skin==null)return;CACHE.remove(skin);synchronized(ORDER){ORDER.remove(skin);}}
    static Assets cached(MinecraftSkinService.Skin skin){if(skin==null)return null;var f=CACHE.get(skin);return f==null||!f.isDone()||f.isCompletedExceptionally()?null:f.getNow(null);}
    static Assets prepare(MinecraftSkinService.Skin skin){
        if(javafx.application.Platform.isFxApplicationThread())throw new IllegalStateException("Prepare skins off the UI thread");
        var created=new CompletableFuture<Assets>();var old=CACHE.putIfAbsent(skin,created);if(old!=null)return old.join();
        try{
            byte[] png=skin.preview();Image texture=new Image(new ByteArrayInputStream(png));int[] pixels=new int[64*64];texture.getPixelReader().getPixels(0,0,64,64,PixelFormat.getIntArgbInstance(),pixels,0,64);
            boolean slim=skin.model()==MinecraftSkinService.Model.SLIM;int[] frame=new SkinRasterizer(pixels,slim,WIDTH,HEIGHT).render();WritableImage image=new WritableImage(WIDTH,HEIGHT);image.getPixelWriter().setPixels(0,0,WIDTH,HEIGHT,PixelFormat.getIntArgbInstance(),frame,0,WIDTH);
            Assets assets=new Assets(texture,Skins.profileHead(png,24),Skins.profileHead(png,48),image,pixels,slim);created.complete(assets);
            synchronized(ORDER){ORDER.addLast(skin);while(ORDER.size()>4)CACHE.remove(ORDER.removeFirst());}return assets;
        }catch(Throwable failure){CACHE.remove(skin,created);created.completeExceptionally(failure);throw failure;}
    }
}
