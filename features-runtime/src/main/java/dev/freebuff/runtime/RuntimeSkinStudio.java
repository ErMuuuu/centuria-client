package dev.freebuff.runtime;

import java.lang.reflect.*;

/** Native in-game skin selection/upload plus the live pause-menu character preview. */
final class RuntimeSkinStudio {
    private static Method renderer;
    private static Class<?> graphicsType;
    private static final java.util.Map<Object,State> states=new java.util.WeakHashMap<Object,State>();
    private static final class Control {
        final java.lang.ref.WeakReference<Object> widget;final int x,y,w,h;final String label;final boolean enabled,primary;
        Control(Object widget,int x,int y,int w,int h,String label,boolean enabled,boolean primary){this.widget=new java.lang.ref.WeakReference<Object>(widget);this.x=x;this.y=y;this.w=w;this.h=h;this.label=label;this.enabled=enabled;this.primary=primary;}
    }
    private static final class State {
        final java.lang.ref.WeakReference<Object> owner;final java.util.List<Control> controls=new java.util.ArrayList<Control>();
        SkinImage image;boolean slim,busy,closed,sessionAvailable;double yaw=25;String message="",file="";SkinStudioLayout layout;SkinPreview rendered;
        State(Object screen){owner=new java.lang.ref.WeakReference<Object>(screen);}
    }
    private static String t(String en,String tr){return RuntimeUi.tr()?tr:en;}
    static void open(){try{RuntimeUi.openSkinStudio(RuntimeHud.screen());}catch(Exception unavailable){RuntimeHooks.warn("skin-screen-open",unavailable);}}
    static void configure(Object screen){states.put(screen,new State(screen));}
    static String notice(){return "";}
    static boolean finish(Object screen){State s=states.get(screen);if(s==null)return true;if(s.busy)return false;s.closed=true;s.image=null;s.rendered=null;states.remove(screen);return true;}
    static boolean key(Object screen){State s=states.get(screen);return s!=null&&s.busy;}
    private static void refresh(State s){Object screen=s.owner.get();if(screen!=null&&!s.closed&&RuntimeHud.screen()==screen)RuntimeUi.rebuild(screen);}
    static void populate(final Object screen)throws Exception{
        final State s=states.get(screen);if(s==null)return;
        int width=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),height=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();s.layout=new SkinStudioLayout(width,height);final SkinStudioLayout l=s.layout;s.controls.clear();s.rendered=null;
        if(width<260||height<190)return;
        button(s,l.x,l.y,l.contentW,22,t("Choose PNG","PNG seç"),!s.busy,false,new Runnable(){public void run(){pick(screen);}});
        int half=(l.contentW-6)/2;
        button(s,l.x,l.y+32,half,21,"Classic",!s.busy,!s.slim,new Runnable(){public void run(){s.slim=false;s.rendered=null;refresh(s);}});
        button(s,l.x+half+6,l.y+32,l.contentW-half-6,21,"Slim",!s.busy&&(s.image==null||!s.image.legacy),s.slim,new Runnable(){public void run(){s.slim=true;s.rendered=null;refresh(s);}});
        button(s,l.previewX+5,l.previewY+l.previewH-23,27,18,"<",!s.busy,false,new Runnable(){public void run(){s.yaw-=45;s.rendered=null;}});
        button(s,l.previewX+l.previewW-32,l.previewY+l.previewH-23,27,18,">",!s.busy,false,new Runnable(){public void run(){s.yaw+=45;s.rendered=null;}});
        button(s,l.left+12,l.footer,70,20,t("Back","Geri"),!s.busy,false,new Runnable(){public void run(){RuntimeUi.back(screen);}});
        boolean session=true;try{RuntimeSkinService.GAME.current();}catch(RuntimeSkinService.Failure missing){session=false;}
        s.sessionAvailable=session;
        if(!session&&s.message.isEmpty())s.message=t("Sign in again to upload. Preview still works.","Yüklemek için yeniden giriş yap. Önizleme kullanılabilir.");
        button(s,l.left+l.width-112,l.footer,100,20,t("Apply to account","Hesaba uygula"),!s.busy&&s.image!=null&&session,true,new Runnable(){public void run(){apply(screen,RuntimeSkinService.GAME,RuntimeSkinService.OFFICIAL);}});
    }
    private static void button(State s,int x,int y,int w,int h,String label,boolean enabled,boolean primary,Runnable action)throws Exception{
        Object screen=s.owner.get();Object widget=RuntimeUi.button(screen,32600+s.controls.size(),x,y,w,h,label,action);
        java.lang.reflect.Field field=RuntimeHooks.field(widget,"active","field_22763");if(field!=null)field.setBoolean(widget,enabled);s.controls.add(new Control(widget,x,y,w,h,label,enabled,primary));
    }
    static void load(Object screen,java.nio.file.Path file){
        final State s=states.get(screen);if(s==null||s.busy||s.closed)return;s.busy=true;s.message=t("Reading PNG...","PNG okunuyor...");refresh(s);
        Thread thread=new Thread(new Runnable(){public void run(){try{final SkinImage image=SkinImage.read(file);final String name=file.getFileName().toString().replaceAll("[\\p{Cntrl}]","");dispatch(new Runnable(){public void run(){if(s.closed)return;s.busy=false;s.image=image;s.file=name.substring(0,Math.min(100,name.length()));if(image.legacy)s.slim=false;s.rendered=null;s.message=t("Ready. Apply changes your Minecraft account skin.","Hazır. Uygula, Minecraft hesabındaki skini değiştirir.");refresh(s);}});}catch(Exception invalid){dispatch(new Runnable(){public void run(){s.busy=false;s.message=t("Choose a valid 64×64 or 64×32 PNG, up to 1 MB.","En fazla 1 MB, geçerli 64×64 veya 64×32 PNG seç.");refresh(s);}});}}},"centuria-skin-read");thread.setDaemon(true);thread.start();
    }
    private static void pick(final Object screen){
        final State s=states.get(screen);if(s==null||s.busy)return;s.busy=true;s.message=t("Choose a PNG file...","PNG dosyası seç...");refresh(s);
        Thread thread=new Thread(new Runnable(){public void run(){try{
            Class<?> dialogs=Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");Method method=dialogs.getMethod("tinyfd_openFileDialog",CharSequence.class,CharSequence.class,Class.forName("org.lwjgl.PointerBuffer"),CharSequence.class,boolean.class);
            final String path=(String)method.invoke(null,"Centuria Skin Studio",System.getProperty("user.home"),null,"Minecraft skin PNG (*.png)",false);
            dispatch(new Runnable(){public void run(){if(s.closed)return;s.busy=false;if(path==null||path.isEmpty()){s.message=t("Selection cancelled.","Seçim iptal edildi.");refresh(s);}else load(screen,java.nio.file.Paths.get(path));}});
        }catch(Exception unavailable){dispatch(new Runnable(){public void run(){s.busy=false;s.message=t("File picker unavailable. Check desktop dialog support.","Dosya seçici açılamadı. Masaüstü iletişim kutusu desteğini kontrol et.");refresh(s);}});}}},"centuria-skin-file");thread.setDaemon(true);thread.start();
    }
    static void apply(Object screen,final RuntimeSkinService.Source source,final RuntimeSkinService.Transport transport){
        final State s=states.get(screen);if(s==null||s.busy||s.image==null||s.closed)return;final SkinImage image=s.image;final boolean slim=s.slim;s.busy=true;s.message=t("Uploading to Minecraft...","Minecraft'a yükleniyor...");refresh(s);
        Thread thread=new Thread(new Runnable(){public void run(){RuntimeSkinService.Code failure=null;try{RuntimeSkinService.apply(source,image,slim,transport);}catch(RuntimeSkinService.Failure known){failure=known.code;}catch(Exception unknown){failure=RuntimeSkinService.Code.CONFIRMATION;}final RuntimeSkinService.Code code=failure;
            dispatch(new Runnable(){public void run(){if(s.closed)return;s.busy=false;s.message=code==null?t("Skin updated. Rejoin the server to refresh cached skins.","Skin güncellendi. Önbellekteki görünüm için sunucuya yeniden gir."):error(code);if(code==null)RuntimeNotices.show("skin-updated",t("Minecraft skin updated","Minecraft skini güncellendi"));refresh(s);}});
        }},"centuria-skin-upload");thread.setDaemon(true);thread.start();
    }
    private static String error(RuntimeSkinService.Code code){switch(code){
        case SESSION:return t("Session expired. Sign in again, then restart the game.","Oturum geçersiz. Yeniden giriş yapıp oyunu yeniden başlat.");
        case OWNERSHIP:return t("Could not verify this account's Minecraft profile.","Bu hesabın Minecraft profili doğrulanamadı.");
        case RATE_LIMIT:return t("Too many skin changes. Wait a little before retrying.","Çok sık skin değiştirildi. Tekrar denemeden önce bekle.");
        case REJECTED:return t("Skin rejected. Legacy 64×32 skins require Classic.","Skin reddedildi. Eski 64×32 skinler Classic gerektirir.");
        case CANCELLED:return t("Game session changed. Try applying again.","Oyun oturumu değişti. Yeniden uygulamayı dene.");
        case NETWORK:return t("Minecraft could not be reached. Check your connection.","Minecraft'a ulaşılamadı. Bağlantını kontrol et.");
        default:return t("Update unconfirmed. Check your profile before retrying.","Güncelleme doğrulanamadı. Tekrarlamadan önce profilini kontrol et.");
    }}
    private static void dispatch(Runnable action){try{RuntimeHooks.call(RuntimeHooks.client,new String[]{"execute","method_18859"},action);}catch(Exception unavailable){/* Game is shutting down; never open another window. */}}
    static boolean paint(Object screen,Object graphics,int mx,int my)throws Exception{
        State s=states.get(screen);if(s==null)return false;SkinStudioLayout l=s.layout;
        int width=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),height=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(font==null||!p.valid())return false;
        p.fill(graphics,0,0,width,height,0xBA070C0D);
        if(width<260||height<190){p.text(graphics,font,p.fit(font,t("Reduce GUI scale to open Skin Studio.","Skin Studio için arayüz ölçeğini küçült."),width-16),8,12,WorkshopPaint.TEXT);return true;}
        WorkshopPaint.panel(p,graphics,l.left,l.top,l.width,l.height,0xEE101917,0x807C8B83);p.fill(graphics,l.left+7,l.top,l.left+l.width-7,l.top+2,WorkshopPaint.GOLD);
        p.text(graphics,font,"CENTURIA",l.left+13,l.top+12,WorkshopPaint.GOLD);p.text(graphics,font,"Skin Studio",l.left+13,l.top+27,WorkshopPaint.TEXT);
        WorkshopPaint.panel(p,graphics,l.previewX,l.previewY,l.previewW,l.previewH,0xA8081110,0x403B5148);
        if(s.image!=null){int pw=Math.min(128,l.previewW-12),ph=Math.max(32,Math.min(208,l.previewH-29));if(s.rendered==null||s.rendered.width!=pw||s.rendered.height!=ph)s.rendered=SkinPreview.render(s.image,s.slim,pw,ph,s.yaw);s.rendered.paint(p,graphics,l.previewX+(l.previewW-s.rendered.width)/2,l.previewY+3);}else preview(graphics,l.previewX+3,l.previewY+3,l.previewW-6,l.previewH-27,mx,my);
        p.text(graphics,font,p.fit(font,s.file.isEmpty()?t("64×64 / 64×32 PNG · max 1 MB","64×64 / 64×32 PNG · en çok 1 MB"):s.file,l.contentW),l.x,l.y+62,WorkshopPaint.MUTED);
        lines(p,graphics,font,s.message,l.x,l.y+80,l.contentW,Math.max(1,(l.previewH-80)/11),WorkshopPaint.TEXT);
        p.text(graphics,font,p.fit(font,s.sessionAvailable?t("Changes may need a server rejoin to appear.","Görünüm için sunucuya yeniden girmen gerekebilir."):t("Sign in again and restart the game to upload.","Yüklemek için yeniden giriş yapıp oyunu yeniden başlat."),l.width-24),l.left+12,l.footer-15,WorkshopPaint.MUTED);
        for(Control c:s.controls){boolean focused=Boolean.TRUE.equals(RuntimeHooks.callQuiet(c.widget.get(),new String[]{"isFocused","method_25370"}));boolean hover=c.enabled&&(focused||mx>=c.x&&mx<c.x+c.w&&my>=c.y&&my<c.y+c.h);int bg=!c.enabled?0x80313C37:c.primary?0xC041654F:hover?0xDF354D40:0xC01B2C24;WorkshopPaint.panel(p,graphics,c.x,c.y,c.w,c.h,bg,c.primary?0xA0C7B082:0x60486150);WorkshopPaint.center(p,graphics,font,c.label,c.x,c.y+(c.h-8)/2,c.w,c.enabled?WorkshopPaint.TEXT:0xFF79847E);}
        return true;
    }
    private static void lines(RuntimeUi.Painter p,Object g,Object font,String text,int x,int y,int width,int rows,int color)throws Exception{
        for(int row=0;row<rows&&!text.isEmpty();row++){String line=text;if(p.width(font,line)>width){int cut=line.lastIndexOf(' ');while(cut>0&&p.width(font,line.substring(0,cut))>width)cut=line.lastIndexOf(' ' ,cut-1);if(cut<=0){line=p.fit(font,line,width);text="";}else{line=line.substring(0,cut);text=text.substring(cut+1);}}else text="";if(row==rows-1&&!text.isEmpty())line=p.fit(font,line+" ...",width);p.text(g,font,line,x,y+row*11,color);}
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
