package dev.freebuff.runtime;

import java.lang.ref.WeakReference;
import java.util.*;

/** Styles the real pause screen. Vanilla widgets keep their callbacks, focus and narration. */
public final class RuntimePauseMenu {
    private static final Map<Object,State> screens=new WeakHashMap<Object,State>();
    private static final class Action {
        final WeakReference<Object> widget;final String role;
        Action(Object widget,String role){this.widget=new WeakReference<Object>(widget);this.role=role;}
        Object widget(){return widget.get();}
    }
    private static final class State {List<Action> actions;PauseMenuLayout layout;boolean fallback;int width,height;final Map<Object,int[]> original=new WeakHashMap<Object,int[]>();}
    private RuntimePauseMenu(){}
    public static void prepare(Object screen){screens.put(screen,new State());}
    private static List<?> children(Object screen)throws Exception{
        Object value=RuntimeHooks.callQuiet(screen,new String[]{"children","method_25396"});
        if(!(value instanceof List))value=RuntimeHooks.get(screen,"children","field_22786");
        if(!(value instanceof List))throw new IllegalStateException("Pause widget list unavailable");
        return new ArrayList<Object>((List<?>)value);
    }
    private static String caption(Object widget){
        Object message=RuntimeHooks.callQuiet(widget,new String[]{"getMessage","method_25369"});
        if(message==null)message=RuntimeHooks.get(widget,"message","field_22754");
        Object value=RuntimeHooks.callQuiet(message,new String[]{"getString","asString","method_10851"});
        return value instanceof String?(String)value:"";
    }
    private static String key(Object widget){
        Object message=RuntimeHooks.callQuiet(widget,new String[]{"getMessage","method_25369"});
        Object content=RuntimeHooks.callQuiet(message,new String[]{"getContents","getContent","method_43496"});
        Object key=RuntimeHooks.callQuiet(content,new String[]{"getKey","method_11022"});return key instanceof String?(String)key:"";
    }
    private static boolean contains(String value,String... parts){for(String p:parts)if(value.contains(p))return true;return false;}
    private static void configure(final Object screen,State state,int width,int height)throws Exception{
        Object resume=null,settings=null,exit=RuntimeHooks.get(screen,"disconnectButton","field_19315");
        List<Object> original=new ArrayList<Object>();
        Class<?> buttonType=RuntimeHooks.type("net.minecraft.class_4185","net.minecraft.client.gui.widget.ButtonWidget","net.minecraft.client.gui.components.Button");
        for(Object widget:children(screen)){
            if(buttonType==null||!buttonType.isInstance(widget))continue;
            String title=caption(widget),k=key(widget),plain=title.toLowerCase(Locale.ROOT);
            original.add(widget);
            if(k.equals("menu.returnToGame")||contains(plain,"back to game","oyuna dön","devam et"))resume=widget;
            else if(k.equals("menu.options")||plain.equals("options...")||plain.equals("ayarlar..."))settings=widget;
            else if(widget==exit||contains(k,"menu.disconnect","menu.returnToMenu","menu.quit")||contains(plain,"disconnect","save and quit","bağlantıyı kes","kaydet ve"))exit=widget;
        }
        if(resume==null||settings==null||exit==null)return;
        // Resolve geometry/visibility before making the native menu inaccessible.
        for(Object widget:original)for(String[] names:new String[][]{{"x","field_22760"},{"y","field_22761"},{"width","field_22758"},{"height","field_22759"},{"visible","field_22764"}})RuntimeHooks.field(widget,names);
        if(state.original.isEmpty())for(Object widget:original)state.original.put(widget,new int[]{
            RuntimeHooks.field(widget,"x","field_22760").getInt(widget),RuntimeHooks.field(widget,"y","field_22761").getInt(widget),
            RuntimeHooks.field(widget,"width","field_22758").getInt(widget),RuntimeHooks.field(widget,"height","field_22759").getInt(widget),
            RuntimeHooks.field(widget,"visible","field_22764").getBoolean(widget)?1:0});
        final WeakReference<Object> owner=new WeakReference<Object>(screen);
        List<Action> actions=new ArrayList<Action>();
        actions.add(new Action(resume,"resume"));actions.add(new Action(settings,"settings"));actions.add(new Action(exit,"exit"));
        if(state.actions==null){
            actions.add(new Action(RuntimeUi.button(screen,32310,0,0,24,24,"GitHub · ErMuuuu",new Runnable(){public void run(){openGithub();}}),"github"));
            actions.add(new Action(RuntimeUi.button(screen,32311,0,0,24,24,RuntimeUi.tr()?"Güncelleme günlüğü":"Update log",new Runnable(){public void run(){Object s=owner.get();if(s!=null)RuntimeUi.openUpdates(s);}}),"updates"));
            actions.add(new Action(RuntimeUi.button(screen,32312,0,0,80,20,RuntimeUi.tr()?"Skin değiştir · Skin Studio":"Change skin · Skin Studio",new Runnable(){public void run(){RuntimeSkinStudio.open();}}),"skin"));
            actions.add(new Action(RuntimeUi.button(screen,32313,0,0,80,20,RuntimeUi.tr()?"Etkin özellikler ve tuşlar":"Enabled features and keybinds",new Runnable(){public void run(){try{Object s=owner.get();if(s!=null)RuntimeUi.openFeatures(s);}catch(Exception e){RuntimeHooks.warn("pause-features",e);}}}),"features"));
            actions.add(new Action(RuntimeUi.button(screen,32314,0,0,112,24,"Client Features",new Runnable(){public void run(){try{Object s=owner.get();if(s!=null)RuntimeUi.openFeatures(s);}catch(Exception e){RuntimeHooks.warn("pause-client-features",e);}}}),"clientFeatures"));
        }else for(int i=3;i<state.actions.size();i++)actions.add(state.actions.get(i));
        for(Object widget:original)if(widget!=resume&&widget!=settings&&widget!=exit&&!isOwned(state,widget)){
            RuntimeHooks.field(widget,"visible","field_22764").setBoolean(widget,false);
        }
        state.actions=actions;state.layout=new PauseMenuLayout(width,height,3);state.width=width;state.height=height;
        PauseMenuLayout l=state.layout;
        for(int i=0;i<actions.size();i++){
            Action a=actions.get(i);int x,y,w,h;
            if(i<3){x=l.x(i);y=l.y(i);w=l.width;h=l.buttonHeight;}
            else if(a.role.equals("github")||a.role.equals("updates")){x=l.margin+(a.role.equals("updates")?l.iconSize+6:0);y=l.iconY;w=h=l.iconSize;}
            else if(a.role.equals("clientFeatures")){x=l.margin+2*(l.iconSize+6);y=l.iconY;w=112;h=l.iconSize;}
            else if(a.role.equals("skin")){x=l.skinX;y=l.skinY;w=l.sideWidth;h=l.skinHeight+26;}
            else{x=l.margin;y=l.margin;w=l.sideWidth;h=Math.min(l.iconY-l.margin-8,18+enabledFeatures().size()*23);}
            Object widget=a.widget();
            RuntimeHooks.field(widget,"x","field_22760").setInt(widget,x);RuntimeHooks.field(widget,"y","field_22761").setInt(widget,y);
            RuntimeHooks.field(widget,"width","field_22758").setInt(widget,w);RuntimeHooks.field(widget,"height","field_22759").setInt(widget,h);
        }
    }
    private static boolean isOwned(State state,Object widget){if(state.actions!=null)for(int i=3;i<state.actions.size();i++)if(state.actions.get(i).widget()==widget)return true;return false;}
    private static void restore(State state){
        for(Map.Entry<Object,int[]> entry:state.original.entrySet())try{
            Object w=entry.getKey();int[] values=entry.getValue();
            String[][] fields={{"x","field_22760"},{"y","field_22761"},{"width","field_22758"},{"height","field_22759"}};
            for(int i=0;i<4;i++)RuntimeHooks.field(w,fields[i]).setInt(w,values[i]);
            RuntimeHooks.field(w,"visible","field_22764").setBoolean(w,values[4]!=0);
        }catch(Exception ignored){}
        if(state.actions!=null)for(int i=3;i<state.actions.size();i++)try{Object w=state.actions.get(i).widget();if(w!=null)RuntimeHooks.field(w,"visible","field_22764").setBoolean(w,false);}catch(Exception ignored){}
    }
    /** Called before the vanilla background/blur, including the newer Screen extraction path. */
    public static boolean suppressBackground(Object screen){
        State state=screens.get(screen);if(state==null||state.fallback)return false;
        if(state.actions==null)try{
            configure(screen,state,((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue());
        }catch(Exception unavailable){state.fallback=true;restore(state);RuntimeHooks.warn("pause-background",unavailable);}
        return !state.fallback&&state.actions!=null;
    }
    public static boolean suppressCurrentBlur(){
        Object screen=RuntimeHooks.get(RuntimeHooks.client,"currentScreen","screen","field_1755");
        if(screen==null)screen=RuntimeHooks.callQuiet(RuntimeHooks.get(RuntimeHooks.client,"gui"),new String[]{"screen"});
        return suppressBackground(screen);
    }
    private static final String VERSION=version();
    private static String version(){try{Properties p=new Properties();try(java.io.InputStream in=RuntimePauseMenu.class.getResourceAsStream("/centuria-build.properties")){p.load(in);}return "v"+p.getProperty("clientVersion");}catch(Exception missing){return "Centuria";}}
    private static List<String[]> enabledFeatures(){
        String[] names={"Freelook","Zoom","Toggle Sprint","Toggle Sneak","Fullbright","Night Vision","No Hurt Cam"};List<String[]> result=new ArrayList<String[]>();
        for(int i=0;i<RuntimeBindings.FLAGS.length;i++)try{String flag=RuntimeBindings.FLAGS[i];if(RuntimeHooks.State.class.getField(flag).getBoolean(RuntimeHooks.state))result.add(new String[]{names[i],RuntimeBindings.label(flag)});}catch(Exception ignored){}
        return result;
    }
    private static void openGithub(){
        Thread worker=new Thread(new Runnable(){public void run(){try{
            Object util=RuntimeHooks.type("net.minecraft.class_156","net.minecraft.util.Util","net.minecraft.Util");
            Object os=RuntimeHooks.call(util,new String[]{"getOperatingSystem","getPlatform","method_668"});
            RuntimeHooks.call(os,new String[]{"open","openUri","method_670"},java.net.URI.create("https://github.com/ErMuuuu"));
        }catch(Exception unavailable){RuntimeHooks.warn("pause-github",unavailable);}}},"centuria-github");worker.setDaemon(true);worker.start();
    }
    private static boolean focused(Action action){return Boolean.TRUE.equals(RuntimeHooks.callQuiet(action.widget(),new String[]{"isFocused","method_25370"}));}
    private static void rounded(RuntimeUi.Painter p,Object g,int x,int y,int w,int h,int color)throws Exception{
        p.fill(g,x+2,y,x+w-2,y+h,color);p.fill(g,x,y+2,x+2,y+h-2,color);p.fill(g,x+w-2,y+2,x+w,y+h-2,color);
    }
    public static boolean paint(Object screen,Object graphics,int mx,int my){
        State state=screens.get(screen);if(state==null||state.fallback||graphics==null)return false;
        try{
            RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());
            if(!p.valid()){state.fallback=true;restore(state);RuntimeUi.fallbackPauseButton(screen);return false;}
            int width=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),height=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
            Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");if(font==null)return false;
            if(state.actions==null||state.width!=width||state.height!=height)configure(screen,state,width,height);
            if(state.actions==null)return false;
            PauseMenuLayout l=state.layout;boolean tr=RuntimeUi.tr();
            // The world remains crisp: one neutral translucent shade, no blur or central card.
            p.fill(graphics,0,0,width,height,0x80040609);
            for(int i=0;i<12;i++){int a=12-i;p.fill(graphics,0,i*height/36,width,(i+1)*height/36,a<<24);p.fill(graphics,0,height-(i+1)*height/36,width,height-i*height/36,a<<24);}
            PauseArtwork.logo(p,graphics,l.logoX,l.logoY,l.logoSize);
            String brand="CENTURIA";p.text(graphics,font,brand,(width-p.width(font,brand))/2,l.logoY+l.logoSize+4,0xFFFFFFFF);
            String[] labels=tr?new String[]{"Devam et","Ayarlar","Kaydet ve çık"}:new String[]{"Resume","Settings","Save and quit"};
            if(contains(key(state.actions.get(2).widget()),"disconnect"))labels[2]=tr?"Bağlantıyı kes":"Disconnect";
            for(int i=0;i<3;i++){
                Action a=state.actions.get(i);int x=l.x(i),y=l.y(i),w=l.width,h=l.buttonHeight;
                boolean enabled=!Boolean.FALSE.equals(RuntimeHooks.get(a.widget(),"active","field_22763"));
                boolean over=mx>=x&&mx<x+w&&my>=y&&my<y+h,focus=focused(a);
                rounded(p,graphics,x,y,w,h,!enabled?0x40202020:over||focus?0xB04B5057:0x7030353B);
                p.fill(graphics,x+2,y,x+w-2,y+1,over||focus?0xDEFFFFFF:0x30FFFFFF);
                if(focus){p.fill(graphics,x,y+2,x+1,y+h-2,0xFFFFFFFF);p.fill(graphics,x+w-1,y+2,x+w,y+h-2,0xFFFFFFFF);p.fill(graphics,x+2,y+h-1,x+w-2,y+h,0xFFFFFFFF);}
                String label=p.fit(font,labels[i],w-16);p.text(graphics,font,label,x+(w-p.width(font,label))/2,y+(h-8)/2,enabled?0xFFF6F6F6:0xFF888888);
            }
            int fy=l.margin;
            Action featureControl=state.actions.get(6);
            int featureHeight=((Number)RuntimeHooks.get(featureControl.widget(),"height","field_22759")).intValue();
            if(focused(featureControl)||mx>=l.margin&&mx<l.margin+l.sideWidth&&my>=l.margin&&my<l.margin+featureHeight)
                rounded(p,graphics,l.margin-4,l.margin-5,l.sideWidth+8,featureHeight+10,0x243E444C);
            p.text(graphics,font,p.fit(font,tr?"ETKİN ÖZELLİKLER":"ENABLED FEATURES",l.sideWidth),l.margin,fy,0xFFB3B7BC);
            List<String[]> features=enabledFeatures();fy+=18;
            if(features.isEmpty())p.text(graphics,font,tr?"Özellik yok":"None enabled",l.margin,fy,0xFF7D848D);
            for(String[] feature:features){
                // Two lines on narrow GUI scales keep the key readable rather than clipping it away.
                String text=feature[0]+"  ["+feature[1]+"]";
                if(p.width(font,text)<=l.sideWidth){p.text(graphics,font,text,l.margin,fy,0xFFE4E7EB);fy+=15;}
                else{p.text(graphics,font,p.fit(font,feature[0],l.sideWidth),l.margin,fy,0xFFE4E7EB);p.text(graphics,font,p.fit(font,"["+feature[1]+"]",l.sideWidth),l.margin,fy+10,0xFF9BA3AD);fy+=23;}
            }
            boolean skinOver=mx>=l.skinX&&mx<l.skinX+l.sideWidth&&my>=l.skinY&&my<l.skinY+l.skinHeight+26;
            if(skinOver||focused(state.actions.get(5)))rounded(p,graphics,l.skinX,l.skinY,l.sideWidth,l.skinHeight+26,0x243E444C);
            Object rawName=RuntimeHooks.callQuiet(RuntimeHooks.player,new String[]{"getName","method_5477"});Object name=RuntimeHooks.callQuiet(rawName,new String[]{"getString","method_10851"});
            String playerName=p.fit(font,name instanceof String?(String)name:"Skin Studio",l.sideWidth-4);
            p.text(graphics,font,playerName,l.skinX+(l.sideWidth-p.width(font,playerName))/2,l.skinY,0xFFDFE3E8);
            if(!RuntimeSkinStudio.preview(graphics,l.skinX,l.skinY+12,l.sideWidth,l.skinHeight-12,mx,my))p.text(graphics,font,"Skin Studio",l.skinX+4,l.skinY+l.skinHeight/2,0xFFB4BDC8);
            String skinLabel=p.fit(font,tr?"Skin değiştir":"Change skin",l.sideWidth-4);
            p.text(graphics,font,skinLabel,l.skinX+(l.sideWidth-p.width(font,skinLabel))/2,l.skinY+l.skinHeight+9,0xFFD6DCE3);
            RuntimeHooks.field(state.actions.get(6).widget(),"height","field_22759").setInt(state.actions.get(6).widget(),Math.min(l.iconY-l.margin-8,fy-l.margin));
            String notice=RuntimeSkinStudio.notice();if(!notice.isEmpty())p.text(graphics,font,p.fit(font,notice,width-2*l.margin),l.margin,height-l.margin-38,0xFFE0E5EC);
            for(int i=3;i<=4;i++){
                Action a=state.actions.get(i);int x=l.margin+(i-3)*(l.iconSize+6),y=l.iconY;
                boolean over=mx>=x&&mx<x+l.iconSize&&my>=y&&my<y+l.iconSize;
                rounded(p,graphics,x,y,l.iconSize,l.iconSize,over||focused(a)?0xA04E5660:0x6030353B);
                PauseArtwork.icon(p,graphics,a.role,x+4,y+4);
                if(over||focused(a))p.text(graphics,font,i==3?"GitHub":tr?"Güncellemeler":"Update log",x,y-12,0xFFE8EBEF);
            }
            int fx=l.margin+2*(l.iconSize+6),fw=112;boolean featureHover=mx>=fx&&mx<fx+fw&&my>=l.iconY&&my<l.iconY+l.iconSize;
            boolean featureFocus=focused(state.actions.get(7));rounded(p,graphics,fx,l.iconY,fw,l.iconSize,featureHover||featureFocus?0xB0434A54:0x80000000);
            if(featureFocus)RuntimeHud.outline(p,graphics,fx,l.iconY,fw,l.iconSize,0xFFFFFFFF);
            String featuresLabel="Client Features";p.text(graphics,font,featuresLabel,fx+(fw-p.width(font,featuresLabel))/2,l.iconY+8,0xFFF4F6F8);
            p.text(graphics,font,VERSION,width-l.margin-p.width(font,VERSION),height-l.margin-8,0xFFC8CED6);
            return true;
        }catch(Throwable failure){RuntimeHooks.warn("pause-design",failure);state.fallback=true;restore(state);return false;}
    }
}
