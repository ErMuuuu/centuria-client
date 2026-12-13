package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.util.Http;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.scene.image.Image;
import java.io.ByteArrayInputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Mod artwork only. Skin/account caches and authentication are intentionally separate. */
final class ModImages {
    private static final int CAPACITY=192,MAX_BYTES=3*1024*1024;
    private record Entry(CompletableFuture<Image> image,long created){}
    private static final Map<String,Entry> CACHE=new LinkedHashMap<>(32,.75f,true);
    private static final java.util.concurrent.ThreadPoolExecutor WORKERS=createWorkers();
    private ModImages(){}

    private static java.util.concurrent.ThreadPoolExecutor createWorkers(){
        var workers=new java.util.concurrent.ThreadPoolExecutor(3,3,30,java.util.concurrent.TimeUnit.SECONDS,
                new java.util.concurrent.ArrayBlockingQueue<>(192),r->{Thread t=new Thread(r,"centuria-mod-artwork");t.setDaemon(true);return t;},
                (task,pool)->{
                    Runnable old=pool.getQueue().poll();if(old instanceof ImageTask image)image.cancel();
                    if(pool.isShutdown()||!pool.getQueue().offer(task))((ImageTask)task).cancel();
                });
        workers.allowCoreThreadTimeOut(true);return workers;
    }
    private record ImageTask(String key,CompletableFuture<Image> future,Supplier<Image> loader) implements Runnable{
        public void run(){Image loaded=null;try{loaded=loader.get();}catch(RuntimeException unavailable){}finally{future.complete(loaded);}}
        void cancel(){
            synchronized(CACHE){Entry entry=CACHE.get(key);if(entry!=null&&entry.image()==future)CACHE.remove(key);}
            future.complete(null);
        }
    }

    static ObservableValue<Image> cached(String key,Supplier<Image> loader,Image fallback){
        CompletableFuture<Image> future;boolean owner=false;
        synchronized(CACHE){
            Entry entry=CACHE.get(key);
            if(entry!=null&&entry.image().isDone()&&entry.image().getNow(null)==null
                    &&System.nanoTime()-entry.created()>java.util.concurrent.TimeUnit.SECONDS.toNanos(30)){
                CACHE.remove(key);entry=null;
            }
            if(entry==null){entry=new Entry(new CompletableFuture<>(),System.nanoTime());CACHE.put(key,entry);owner=true;}
            future=entry.image();
            while(CACHE.size()>CAPACITY)CACHE.remove(CACHE.keySet().iterator().next());
        }
        if(owner)WORKERS.execute(new ImageTask(key,future,loader));
        var value=new SimpleObjectProperty<Image>(fallback);
        if(future.isDone()){Image ready=future.getNow(null);if(ready!=null)value.set(ready);}
        else future.thenAccept(image->{if(image!=null)Platform.runLater(()->value.set(image));});
        return value;
    }

    static ObservableValue<Image> icon(String url,String title,int size){
        Image fallback=Skins.letterAvatarImage(title,size);
        if(url==null||url.isBlank())return new SimpleObjectProperty<>(fallback);
        int pixels=Math.min(128,Math.max(16,size*2));
        return cached("remote:"+url+":"+pixels,()->{
            try{
                // PNG/JPEG can be loaded directly; retain the existing converter for WebP.
                String suffix=java.net.URI.create(url).getPath().toLowerCase(java.util.Locale.ROOT);
                boolean directTried=suffix.endsWith(".png")||suffix.endsWith(".jpg")||suffix.endsWith(".jpeg");
                if(directTried){
                    try{Image direct=decode(Http.getBytes(url,MAX_BYTES),pixels);if(direct!=null)return direct;}
                    catch(java.io.IOException ignored){}
                }
                String proxy="https://wsrv.nl/?url="+java.net.URLEncoder.encode(url,java.nio.charset.StandardCharsets.UTF_8)
                        +"&w="+pixels+"&h="+pixels+"&fit=cover&output=png";
                try{Image converted=decode(Http.getBytes(proxy,MAX_BYTES),pixels);if(converted!=null)return converted;}
                catch(java.io.IOException ignored){}
                if(directTried)return null;
                return decode(Http.getBytes(url,MAX_BYTES),pixels);
            }catch(InterruptedException interrupted){Thread.currentThread().interrupt();return null;}
            catch(java.io.IOException|RuntimeException unavailable){return null;}
        },fallback);
    }

    static Image decode(byte[] bytes,int pixels){
        if(bytes==null||bytes.length==0||bytes.length>MAX_BYTES)return null;
        Image image=new Image(new ByteArrayInputStream(bytes),pixels,pixels,true,true);
        return image.isError()||image.getWidth()<=0?null:image;
    }
}
