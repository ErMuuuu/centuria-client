package dev.freebuff.runtime;

import java.util.*;
import java.lang.ref.WeakReference;

/** Native accessible controls plus direct manipulation of real HUD bounds. */
public final class RuntimeHudEditor {
    private static final Map<Object,State> states=new WeakHashMap<Object,State>();
    private static final class Control {WeakReference<Object> widget;String label;int x,y,w,h;Control(Object widget,String label,int x,int y,int w,int h){this.widget=new WeakReference<Object>(widget);this.label=label;this.x=x;this.y=y;this.w=w;this.h=h;}}
    private static final class State {String selected="fps",drag,message="";boolean collapsed,wasDown,allowUnsaved,snap,dragMoved,align=true;double dx,dy;final HudEditSession edit=new HudEditSession(RuntimeHud.layout());int width,height;final List<Control> controls=new ArrayList<Control>();}
    private static State state(Object screen){State s=states.get(screen);if(s==null){s=new State();states.put(screen,s);}return s;}
    private static int number(Object n){return n instanceof Number?((Number)n).intValue():0;}
    static void populate(final Object screen)throws Exception{
        final State s=state(screen);s.width=number(RuntimeHooks.get(screen,"width","field_22789"));s.height=number(RuntimeHooks.get(screen,"height","field_22790"));s.controls.clear();s.wasDown=RuntimeHud.leftDown;if(s.drag!=null){s.edit.commit();s.drag=null;}
        int x=s.width-164,y=40;final WeakReference<Object> owner=new WeakReference<Object>(screen);
        button(screen,s,8,7,42,20,RuntimeUi.tr()?"Geri al":"Undo",new Runnable(){public void run(){history(s,false);refresh(owner);}});
        button(screen,s,54,7,42,20,RuntimeUi.tr()?"Yinele":"Redo",new Runnable(){public void run(){history(s,true);refresh(owner);}});
        button(screen,s,100,7,75,20,(RuntimeUi.tr()?"Hizala: ":"Align: ")+(s.align?"On":"Off"),new Runnable(){public void run(){s.align=!s.align;refresh(owner);}});
        button(screen,s,179,7,49,20,RuntimeUi.tr()?"Tümünü seç":"Select all",new Runnable(){public void run(){s.edit.selectVisible();s.selected=s.edit.primary;refresh(owner);}});
        if(!s.collapsed){
            button(screen,s,x,y,68,21,RuntimeUi.tr()?"< Önceki":"< Previous",new Runnable(){public void run(){select(s,-1);refresh(owner);}});
            button(screen,s,x+73,y,68,21,RuntimeUi.tr()?"Sonraki >":"Next >",new Runnable(){public void run(){select(s,1);refresh(owner);}});
            y=controlY(s);
            button(screen,s,x,y,32,21,"-",new Runnable(){public void run(){change(s,-.1,0);refresh(owner);}});
            button(screen,s,x+110,y,31,21,"+",new Runnable(){public void run(){change(s,.1,0);refresh(owner);}});
            button(screen,s,x,y+42,32,21,"-",new Runnable(){public void run(){change(s,0,-.05);refresh(owner);}});
            button(screen,s,x+110,y+42,31,21,"+",new Runnable(){public void run(){change(s,0,.05);refresh(owner);}});
            final HudLayout.Element e=RuntimeHud.layout().elements.get(s.selected);
            button(screen,s,x,y+76,141,21,e.enabled?(RuntimeUi.tr()?"Görünür: Açık":"Visible: On"):(RuntimeUi.tr()?"Görünür: Kapalı":"Visible: Off"),new Runnable(){public void run(){s.edit.visible();persist(s);refresh(owner);}});
            button(screen,s,x,y+104,141,21,s.snap?(RuntimeUi.tr()?"Izgara: Açık":"Grid: On"):(RuntimeUi.tr()?"Izgara: Kapalı":"Grid: Off"),new Runnable(){public void run(){s.snap=!s.snap;refresh(owner);}});
            button(screen,s,(s.width-74)/2,s.height-29,74,21,RuntimeUi.tr()?"Sıfırla":"Reset",new Runnable(){public void run(){s.edit.reset();persist(s);refresh(owner);}});
        }
        button(screen,s,12,s.height-29,100,21,s.collapsed?(RuntimeUi.tr()?"Kontrolleri göster":"Show controls"):(RuntimeUi.tr()?"Kontrolleri gizle":"Hide controls"),new Runnable(){public void run(){s.collapsed=!s.collapsed;refresh(owner);}});
        button(screen,s,s.width-106,s.height-29,94,21,!s.message.isEmpty()?(RuntimeUi.tr()?"Kaydetmeden dön":"Back (unsaved)"):(RuntimeUi.tr()?"Kaydet ve dön":"Save and back"),new Runnable(){public void run(){Object value=owner.get();if(value!=null){s.allowUnsaved=!s.message.isEmpty();RuntimeUi.back(value);if(!s.message.isEmpty()&&!s.allowUnsaved)refresh(owner);}}});
    }
    static void selectInitial(Object screen,String id){if(Arrays.asList(HudLayout.IDS).contains(id)){State s=state(screen);s.edit.select(id,false);s.selected=id;}}
    private static int controlY(State s){return Math.min(100,Math.max(70,s.height-164));}
    private static void select(State s,int direction){int index=Arrays.asList(HudLayout.IDS).indexOf(s.selected);s.selected=HudLayout.IDS[(index+direction+HudLayout.IDS.length)%HudLayout.IDS.length];s.edit.select(s.selected,false);}
    private static void button(Object screen,State s,int x,int y,int w,int h,String label,Runnable action)throws Exception{
        Object widget=RuntimeUi.button(screen,32600+s.controls.size(),x,y,w,h,label,action);s.controls.add(new Control(widget,label,x,y,w,h));
    }
    private static void refresh(WeakReference<Object> owner){Object screen=owner.get();if(screen!=null)RuntimeUi.rebuild(screen);}
    private static void persist(State s){s.message=RuntimeHud.save()?"":RuntimeUi.tr()?"HUD kaydedilemedi; klasör izinlerini kontrol et.":"Could not save HUD; check folder permissions.";}
    private static void change(State s,double scale,double opacity){s.edit.change(scale,opacity);persist(s);}
    private static void history(State s,boolean redo){if(redo?s.edit.redo():s.edit.undo()){RuntimeHud.replace(s.edit.layout);s.drag=null;persist(s);}}
    private static boolean ctrl(){return RuntimeHooks.physicalKey(341,29,"KEY_LCONTROL")||RuntimeHooks.physicalKey(345,157,"KEY_RCONTROL");}
    private static boolean shift(){return RuntimeHooks.physicalKey(340,42,"KEY_LSHIFT")||RuntimeHooks.physicalKey(344,54,"KEY_RSHIFT");}
    static String title(String id){
        String[] en={"FPS","CPS","Ping","Keystrokes","Coordinates","Direction","Armor durability","Held item","Potion effects","Clock","Session time","Memory","Movement speed","Biome","Item counter"};
        String[] tr={"FPS","CPS","Ping","Tuşlar","Koordinatlar","Yön","Zırh dayanıklılığı","Eldeki eşya","İksir etkileri","Saat","Oturum süresi","Bellek","Hareket hızı","Biyom","Eşya sayacı"};
        int index=Arrays.asList(HudLayout.IDS).indexOf(id);return index<0?id:(RuntimeUi.tr()?tr:en)[index];
    }
    public static boolean finish(Object screen){State s=states.get(screen);if(s==null)return true;if(s.drag!=null){s.edit.commit();s.drag=null;}if(!s.allowUnsaved){persist(s);if(!s.message.isEmpty())return false;}states.remove(screen);return true;}
    public static boolean key(Object screen,int raw){return keyModified(screen,raw,ctrl(),shift());}
    /** Modifier-aware entry also permits deterministic native client regression tests. */
    public static boolean keyModified(Object screen,int raw,boolean control,boolean shifted){
        State s=states.get(screen);if(s==null)return false;String key=RuntimeBindings.fromRaw(raw);
        if(control&&("KEY_Z".equals(key)||"KEY_Y".equals(key))){history(s,"KEY_Y".equals(key)||shifted);RuntimeUi.rebuild(screen);return true;}
        if(control&&"KEY_A".equals(key)){s.edit.selectVisible();s.selected=s.edit.primary;RuntimeUi.rebuild(screen);return true;}
        int dx="KEY_LEFT".equals(key)?-1:"KEY_RIGHT".equals(key)?1:0,dy="KEY_UP".equals(key)?-1:"KEY_DOWN".equals(key)?1:0;
        if(dx==0&&dy==0)return false;int step=shifted?10:1;s.edit.nudge(dx*step,dy*step,s.width,s.height);persist(s);return true;
    }
    /** Shared direct-manipulation input used by render callbacks and regression checks. */
    public static void pointer(Object screen,int mx,int my,boolean down){pointerModified(screen,mx,my,down,shift());}
    public static void pointerModified(Object screen,int mx,int my,boolean down,boolean additive){
        State s=state(screen);
        boolean blocked=(!s.collapsed&&mx>=s.width-174&&my>=30&&my<Math.min(s.height-34,controlY(s)+132))||my>=s.height-34||my<30;
        if(down&&!s.wasDown&&!blocked){
            List<String> ids=new ArrayList<String>(Arrays.asList(HudLayout.IDS));Collections.reverse(ids);
            for(String id:ids){HudLayout.Element e=RuntimeHud.layout().elements.get(id);int x=e.left(id,s.width),y=e.top(id,s.height);if(mx>=x&&mx<x+e.width(id)&&my>=y&&my<y+e.height(id)){
                boolean removing=additive&&s.edit.selection.contains(id)&&s.edit.selection.size()>1;
                if(additive||!s.edit.selection.contains(id))s.edit.select(id,additive);s.selected=s.edit.primary;
                if(!removing){s.drag=id;s.dragMoved=false;s.dx=mx;s.dy=my;s.edit.beginMove(s.width,s.height);}break;
            }}
        }
        if(down&&s.drag!=null&&(s.dragMoved||Math.abs(mx-s.dx)+Math.abs(my-s.dy)>=2)){s.dragMoved=true;s.edit.move(mx-s.dx,my-s.dy,s.width,s.height,s.align,s.snap);}
        if(!down&&s.wasDown){if(s.drag!=null){s.edit.commit();s.drag=null;persist(s);}RuntimeUi.rebuild(screen);s=state(screen);}
        s.wasDown=down;
    }
    static boolean covered(int x,int y,int w,int h){
        State s=states.get(RuntimeHud.screen());return s!=null&&!s.collapsed&&x<s.width-12&&x+w>s.width-174&&y<Math.min(s.height-37,controlY(s)+132)&&y+h>30;
    }
    static boolean paint(Object screen,Object graphics,int mx,int my)throws Exception{
        State s=state(screen);RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");if(!p.valid()||font==null)return false;
        pointer(screen,mx,my,RuntimeHud.leftDown);s=state(screen);
        p.fill(graphics,0,0,s.width,s.height,0x50000000);
        if(s.snap)for(int gx=0;gx<s.width;gx+=16)for(int gy=0;gy<s.height;gy+=16)p.fill(graphics,gx,gy,gx+1,gy+1,0x606F7B88);
        RuntimeHud.draw(graphics,s.width,s.height,true,s.selected);
        for(String id:s.edit.selection){HudLayout.Element e=RuntimeHud.layout().elements.get(id);RuntimeHud.outline(p,graphics,e.left(id,s.width)-1,e.top(id,s.height)-1,e.width(id)+2,e.height(id)+2,WorkshopPaint.GOLD);}
        if(s.edit.guideX>=0)p.fill(graphics,s.edit.guideX,30,s.edit.guideX+1,s.height-34,0xCF79E8CC);
        if(s.edit.guideY>=0)p.fill(graphics,0,s.edit.guideY,s.width,s.edit.guideY+1,0xCF79E8CC);
        if(s.width>=640)p.text(graphics,font,"HUD EDITOR",s.width/2-30,10,0xFFF5F6F8);
        if(s.width>=640)p.text(graphics,font,RuntimeUi.tr()?"Shift+tık: çoklu seçim · Ctrl+Z / Y: geri al / yinele":"Shift-click: multi-select · Ctrl+Z / Y: undo / redo",12,s.height-42,0xFFA9B3C0);
        if(!s.collapsed){
            int x=s.width-174,y=30;WorkshopPaint.panel(p,graphics,x,y,162,Math.min(s.height-37,controlY(s)+132)-y,0xD010181E,0x80667C80);
            HudLayout.Element e=RuntimeHud.layout().elements.get(s.selected);
            p.text(graphics,font,p.fit(font,s.edit.selection.size()>1?s.edit.selection.size()+(RuntimeUi.tr()?" öğe seçili":" widgets selected"):title(s.selected),140),x+10,controlY(s)-8,0xFFFFFFFF);
            String scale=(RuntimeUi.tr()?"Boyut ":"Size ")+Math.round(e.scale*100)+"%",opacity=(RuntimeUi.tr()?"Opaklık ":"Opacity ")+Math.round(e.opacity*100)+"%";
            p.text(graphics,font,scale,x+47,controlY(s)+7,0xFFD3DBE5);p.text(graphics,font,opacity,x+47,controlY(s)+49,0xFFD3DBE5);
        }
        for(Control c:s.controls){boolean over=mx>=c.x&&mx<c.x+c.w&&my>=c.y&&my<c.y+c.h,focus=Boolean.TRUE.equals(RuntimeHooks.callQuiet(c.widget.get(),new String[]{"isFocused","method_25370"}));WorkshopPaint.panel(p,graphics,c.x,c.y,c.w,c.h,over||focus?0xC843585D:0xA51A2931,focus?WorkshopPaint.GOLD:0x405F7279);if(focus)RuntimeHud.outline(p,graphics,c.x,c.y,c.w,c.h,0xFFFFFFFF);String label=p.fit(font,c.label,c.w-6);p.text(graphics,font,label,c.x+(c.w-p.width(font,label))/2,c.y+(c.h-8)/2,0xFFF1F4F7);}
        if(!s.message.isEmpty())p.text(graphics,font,p.fit(font,s.message,s.width-24),12,s.height-42,0xFFFFA3A3);
        return true;
    }
}
