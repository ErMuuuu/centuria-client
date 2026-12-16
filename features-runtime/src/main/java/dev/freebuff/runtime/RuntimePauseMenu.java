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
    private static final class State {List<Action> actions;PauseMenuLayout layout;boolean fallback;}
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
        Object resume=null,settings=null,exit=RuntimeHooks.get(screen,"disconnectButton","field_19315"),mods=null;
        List<Object> extras=new ArrayList<Object>();
        Class<?> buttonType=RuntimeHooks.type("net.minecraft.class_4185","net.minecraft.client.gui.widget.ButtonWidget","net.minecraft.client.gui.components.Button");
        for(Object widget:children(screen)){
            if(buttonType==null||!buttonType.isInstance(widget))continue;
            String title=caption(widget);if(title.isEmpty())continue;
            // Verify coordinates before changing any of the existing widgets.
            RuntimeHooks.field(widget,"x","field_22760");RuntimeHooks.field(widget,"y","field_22761");
            RuntimeHooks.field(widget,"width","field_22758");RuntimeHooks.field(widget,"height","field_22759");
            String k=key(widget),plain=title.toLowerCase(Locale.ROOT);
            if(k.equals("menu.returnToGame")||contains(plain,"back to game","oyuna dön"))resume=widget;
            else if(k.equals("menu.options")||plain.equals("options...")||plain.equals("ayarlar..."))settings=widget;
            else if(widget==exit||contains(k,"menu.disconnect","menu.returnToMenu","menu.quit")||contains(plain,"disconnect","save and quit","bağlantıyı kes","kaydet ve"))exit=widget;
            else if(contains(k,"modmenu.title","modmenu.menuTitle")||plain.equals("mods")||plain.equals("modlar"))mods=widget;
            else extras.add(widget);
        }
        // Loading overlays (PauseScreen(false)) have no actionable menu.
        if(resume==null||settings==null||exit==null)return;
        final WeakReference<Object> owner=new WeakReference<Object>(screen);
        if(mods==null)mods=RuntimeUi.button(screen,32300,0,0,100,20,RuntimeUi.tr()?"Modlar":"Mods",new Runnable(){public void run(){Object s=owner.get();if(s!=null)RuntimeUi.openMods(s);}});
        Object features=RuntimeUi.button(screen,32301,0,0,100,20,RuntimeUi.tr()?"Centuria özellikleri":"Centuria features",new Runnable(){public void run(){try{Object s=owner.get();if(s!=null)RuntimeUi.openFeatures(s);}catch(Exception e){RuntimeHooks.warn("pause-features",e);}}});
        List<Action> actions=new ArrayList<Action>();actions.add(new Action(resume,"resume"));actions.add(new Action(settings,"settings"));actions.add(new Action(mods,"mods"));actions.add(new Action(features,"features"));
        for(Object widget:extras)actions.add(new Action(widget,"extra"));actions.add(new Action(exit,"exit"));
        PauseMenuLayout layout=new PauseMenuLayout(width,height,actions.size());
        for(int i=0;i<actions.size();i++){
            Object widget=actions.get(i).widget();
            RuntimeHooks.field(widget,"x","field_22760").setInt(widget,layout.x(i));RuntimeHooks.field(widget,"y","field_22761").setInt(widget,layout.y(i));
            RuntimeHooks.field(widget,"width","field_22758").setInt(widget,layout.buttonWidth(i));RuntimeHooks.field(widget,"height","field_22759").setInt(widget,layout.buttonHeight);
        }
        state.actions=actions;state.layout=layout;
    }
    public static boolean paint(Object screen,Object graphics,int mx,int my){
        State state=screens.get(screen);if(state==null||state.fallback||graphics==null)return false;
        try{
            RuntimeUi.Painter painter=RuntimeUi.PAINTERS.get(graphics.getClass());
            if(!painter.valid()){state.fallback=true;RuntimeUi.fallbackPauseButton(screen);return false;}
            int width=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),height=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
            if(state.actions==null)configure(screen,state,width,height);
            if(state.actions==null)return false;
            Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");if(font==null)return false;
            PauseMenuLayout l=state.layout;boolean tr=RuntimeUi.tr();
            painter.fill(graphics,0,0,width,height,0x3810141A);
            painter.fill(graphics,l.left+3,l.top+4,l.left+l.width+3,l.top+l.height+4,0x18000000);
            painter.fill(graphics,l.left,l.top,l.left+l.width,l.top+l.height,0x50191F27);
            painter.fill(graphics,l.left,l.top,l.left+l.width,l.top+2,0xB3C3A878);
            painter.text(graphics,font,"CENTURIA",l.left+15,l.top+13,0xFFC3A878);
            if(l.header>=60){painter.text(graphics,font,tr?"Oyun menüsü":"Game menu",l.left+15,l.top+29,0xFFF4F5F7);painter.text(graphics,font,painter.fit(font,tr?"Bir nefes al. Macerana kaldığın yerden devam et.":"Take a moment. Your adventure is waiting.",l.width-30),l.left+15,l.top+43,0xFF9AA8B9);}
            else painter.text(graphics,font,tr?"Oyun menüsü":"Game menu",l.left+15,l.top+27,0xFFF4F5F7);
            for(int i=0;i<state.actions.size();i++){
                Action action=state.actions.get(i);int x=l.x(i),y=l.y(i),w=l.buttonWidth(i),h=l.buttonHeight;
                boolean enabled=!Boolean.FALSE.equals(RuntimeHooks.get(action.widget(),"active","field_22763"));
                boolean focused=Boolean.TRUE.equals(RuntimeHooks.callQuiet(action.widget(),new String[]{"isFocused","method_25370"}));
                boolean over=mx>=x&&mx<x+w&&my>=y&&my<y+h;
                boolean gold=action.role.equals("resume"),danger=action.role.equals("exit");
                int bg=!enabled?0x50202731:gold?(over||focused?0xB36E5C3D:0x8050422E):danger?(over||focused?0xB3563438:0x7036282F):(over||focused?0xB3394655:0x80212B36);
                painter.fill(graphics,x,y,x+w,y+h,bg);
                int edge=focused?0xFFF6E7C9:over?0xC3C3A878:0x405D6C7E;
                painter.fill(graphics,x,y,x+w,y+1,edge);
                painter.fill(graphics,x,y+h-1,x+w,y+h,edge);
                painter.fill(graphics,x,y,x+1,y+h,edge);
                painter.fill(graphics,x+w-1,y,x+w,y+h,edge);
                if(focused){painter.fill(graphics,x,y,x+w,y+1,0xFFF6E7C9);painter.fill(graphics,x,y+h-1,x+w,y+h,0xFFF6E7C9);}
                String label=action.role.equals("features")?(tr?"Centuria özellikleri":"Centuria features"):action.role.equals("mods")?(tr?"Modlar":"Mods"):caption(action.widget());
                label=painter.fit(font,label,w-16);int color=!enabled?0xFF718093:gold?0xFFFFE2AB:danger?0xFFF1B8B8:0xFFE5EBF2;
                painter.text(graphics,font,label,x+(w-painter.width(font,label))/2,y+(h-8)/2,color);
            }
            String hint=tr?"Esc · Oyuna dön":"Esc · Back to game";painter.text(graphics,font,hint,l.left+15,l.top+l.height-l.footer+10,0xFF96A3B3);
            return true;
        }catch(Throwable failure){RuntimeHooks.warn("pause-design",failure);state.fallback=true;return false;}
    }
}
