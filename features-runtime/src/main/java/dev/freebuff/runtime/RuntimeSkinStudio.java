package dev.freebuff.runtime;

import java.lang.reflect.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** Native live player preview; skin editing stays in the launcher's authenticated Skin Studio. */
final class RuntimeSkinStudio {
    private static Method renderer;
    private static Class<?> graphicsType;
    private static volatile boolean opening;
    private static volatile long noticeUntil;
    private static volatile boolean opened;
    static void open(){
        if(opening)return;opening=true;
        Thread worker=new Thread(new Runnable(){public void run(){
            boolean ok=false;
            try{
                String port=System.getenv("CENTURIA_UI_PORT"),token=System.getenv("CENTURIA_UI_TOKEN");
                if(port==null||token==null||!token.matches("[0-9a-f]{64}"))return;
                try(Socket socket=new Socket()){
                    socket.connect(new InetSocketAddress("127.0.0.1",Integer.parseInt(port)),1000);socket.setSoTimeout(2000);
                    socket.getOutputStream().write((token+" skin-studio\n").getBytes(StandardCharsets.UTF_8));
                    ok=socket.getInputStream().read()==1;
                }
            }catch(Exception unavailable){RuntimeHooks.warn("skin-studio-connection",unavailable);}
            finally{opened=ok;noticeUntil=System.currentTimeMillis()+6000;opening=false;}
        }},"centuria-open-skin-studio");worker.setDaemon(true);worker.start();
    }
    static String notice(){
        if(opening)return RuntimeUi.tr()?"Skin Studio açılıyor...":"Opening Skin Studio...";
        if(System.currentTimeMillis()>noticeUntil)return "";
        return opened?(RuntimeUi.tr()?"Launcher'da PNG seç ve onayla.":"Choose a PNG in the launcher."):(RuntimeUi.tr()?"Skin Studio için launcher'ı açık tut.":"Keep the launcher open for Skin Studio.");
    }
    static boolean preview(Object graphics,int x,int y,int width,int height,int mx,int my){
        Object player=RuntimeHooks.player;if(player==null)return false;
        try{
            if(graphicsType!=graphics.getClass()){
                graphicsType=graphics.getClass();renderer=null;
                Class<?> inventory=RuntimeHooks.type("net.minecraft.class_490","net.minecraft.client.gui.screen.ingame.InventoryScreen","net.minecraft.client.gui.screens.inventory.InventoryScreen");
                if(inventory!=null)for(Method method:inventory.getDeclaredMethods()){
                    Class<?>[] a=method.getParameterTypes();
                    if(!Modifier.isStatic(method.getModifiers())||!java.util.Arrays.asList("drawEntity","renderEntityInInventoryFollowsMouse","extractEntityInInventoryFollowsMouse","method_2486").contains(method.getName()))continue;
                    if(a.length==10&&a[0].isInstance(graphics)&&a[9].isInstance(player)&&a[1]==int.class&&a[5]==int.class&&a[6]==float.class){method.setAccessible(true);renderer=method;break;}
                    if(a.length==7&&a[0].isInstance(graphics)&&a[6].isInstance(player)&&a[1]==int.class&&a[4]==float.class){method.setAccessible(true);renderer=method;}
                }
            }
            if(renderer==null)return false;
            int scale=Math.max(16,Math.min(58,(height-8)/2));
            if(renderer.getParameterTypes().length==10)renderer.invoke(null,graphics,x,y,x+width,y+height,scale,0.0625F,(float)mx,(float)my,player);
            else renderer.invoke(null,graphics,x+width/2,y+height-4,scale,(float)(x+width/2-mx),(float)(y+height/2-my),player);
            return true;
        }catch(Throwable unavailable){RuntimeHooks.warn("pause-player-preview",unavailable);return false;}
    }
}
