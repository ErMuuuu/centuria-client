package dev.freebuff.runtime;

import com.google.gson.*;
import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** Centuria Workshop: native input/narration, charcoal surfaces and restrained gold accents. */
public final class RuntimeWorkbench {
    private static final Map<Object,State> states=new WeakHashMap<Object,State>();
    private static final String[] CATEGORIES={"all","favorites","gameplay","hud","visual"};
    private static final String[] CATEGORY_EN={"All features","Favorites","Gameplay","HUD widgets","Visuals","Crosshair","HUD editor","Profiles"};
    private static final String[] CATEGORY_TR={"Tüm özellikler","Favoriler","Oynanış","HUD öğeleri","Görsel","Nişangâh","HUD düzenle","Profiller"};
    private static final String[] FLAG_NAMES={"Freelook","Zoom","Toggle Sprint","Toggle Sneak","Fullbright","Night Vision","No Hurt Cam"};
    private static final class Control {
        final WeakReference<Object> widget;final String label;final int x,baseY,w,h;int y;final boolean selected;String role="button",id="";double hover;
        Control(Object widget,String label,int x,int y,int w,int h,boolean selected){this.widget=new WeakReference<Object>(widget);this.label=label;this.x=x;this.y=y;this.baseY=y;this.w=w;this.h=h;this.selected=selected;}
    }
    private static final class State {
        WeakReference<Object> owner;String option="fps";String mode="features",category="all",query="",name="",waiting,selected,confirmDelete,message="",serverLabel="";
        final WorkshopScroll scroll=new WorkshopScroll();String scrollFilter="";long scrollFrame;
        int page,totalPages=1;boolean bindings,busy,focusInput,sliderDirty;Object input;WorkbenchLayout layout;
        final List<Control> controls=new ArrayList<Control>();final List<String> visible=new ArrayList<String>();final List<JsonObject> profiles=new ArrayList<JsonObject>();
    }
    private static State state(Object screen){State s=states.get(screen);if(s==null){s=new State();s.owner=new WeakReference<Object>(screen);states.put(screen,s);}return s;}
    static boolean open(Object screen){return states.containsKey(screen);}
    static void configure(Object screen,String mode){state(screen).mode=mode;}
    private static String t(String en,String tr){return RuntimeUi.tr()?tr:en;}
    private static void refresh(State s){Object screen=s.owner.get();if(screen!=null)RuntimeUi.rebuild(screen);}
    static void populate(Object screen)throws Exception{
        final State s=state(screen);int w=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),h=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
        final WorkbenchLayout l=new WorkbenchLayout(w,h);s.layout=l;s.controls.clear();s.visible.clear();s.input=null;
        try{
            if(!Files.exists(RuntimeProfiles.directory().resolve("centuria-profiles.json")))try{presets(s);s.message="";}catch(Exception unavailable){error(s,unavailable);}
            populateChrome(s);
            if(s.mode.equals("features"))populateFeatures(s);else if(s.mode.equals("crosshair"))populateCrosshair(s);else if(s.mode.equals("options"))populateOptions(s);else if(s.mode.equals("servers"))populateServers(s);else populateProfiles(s);
        }catch(Exception unavailable){error(s,unavailable);}
        button(s,l.left+l.width-27,l.top+10,18,18,"X",false,new Runnable(){public void run(){RuntimeUi.back(s.owner.get());}}).role="close";
        button(s,l.x+l.content-60,l.footer,60,18,t("Done","Tamam"),true,new Runnable(){public void run(){flushSliders(s);RuntimeUi.back(s.owner.get());}}).role="primary";
    }
    private static void populateChrome(final State s)throws Exception{
        final WorkbenchLayout l=s.layout;int tabW=l.width<410?43:62,tabX=l.left+Math.max(l.side+12, l.width/2-tabW*3/2);
        for(int i=0;i<3;i++){final int tab=i;String label=i==0?t("Features","Özellikler"):i==1?t("Keys","Tuşlar"):t("Profiles","Profiller");
            button(s,tabX+i*(tabW+4),l.top+10,tabW,18,label,i==2?(s.mode.equals("profiles")||s.mode.equals("servers")):i==1?(!s.mode.equals("profiles")&&!s.mode.equals("servers")&&s.bindings):!s.mode.equals("profiles")&&!s.mode.equals("servers")&&!s.bindings,new Runnable(){public void run(){if(!flushSliders(s))return;s.page=0;s.waiting=null;s.message="";s.mode=tab==2?"profiles":"features";s.bindings=tab==1;s.category="all";refresh(s);}}).role="tab";
        }
        int y=l.top+61,count=Math.max(1,(l.footer-y-68)/25);List<JsonObject> saved=new ArrayList<JsonObject>();try{saved=RuntimeProfiles.store().list();}catch(Exception invalid){error(s,invalid);}
        for(int i=0;i<Math.min(count,saved.size());i++){
            final JsonObject profile=saved.get(i);final String id=profile.get("id").getAsString();
            Control c=button(s,l.left+8,y+i*25,l.side-5,22,profile.get("name").getAsString(),id.equals(s.selected),new Runnable(){public void run(){try{if(!flushSliders(s))return;RuntimeProfiles.apply(profile);s.selected=id;s.name=profile.get("name").getAsString();s.message=t("Profile applied","Profil uygulandı");refresh(s);}catch(Exception e){error(s,e);}}});c.role="profile";
        }
        button(s,l.left+8,l.footer-46,l.side-5,19,t("Server profiles","Sunucu profilleri"),s.mode.equals("servers"),new Runnable(){public void run(){if(!flushSliders(s))return;s.mode="servers";s.page=0;refresh(s);}}).role="subtle";
        button(s,l.left+8,l.footer-23,l.side-5,19,t("Save profile","Profil kaydet"),false,new Runnable(){public void run(){if(!flushSliders(s))return;s.mode="profiles";s.page=0;s.name="";s.focusInput=true;refresh(s);}}).role="subtle";
        button(s,l.left+8,l.footer,l.side-5,18,t("HUD editor","HUD düzenle"),false,new Runnable(){public void run(){try{if(!flushSliders(s))return;RuntimeUi.openHudEditor(s.owner.get());}catch(Exception e){error(s,e);}}}).role="primary";
    }
    private static Control button(final State s,int x,int y,int w,int h,String label,boolean selected,final Runnable action)throws Exception{
        Object screen=s.owner.get();Object widget=RuntimeUi.button(screen,33000+s.controls.size(),x,y,w,h,label,new Runnable(){public void run(){if(s.busy)return;try{action.run();}catch(Exception failure){error(s,failure);}}});
        Control control=new Control(widget,label,x,y,w,h,selected);s.controls.add(control);return control;
    }
    private static String title(String id){int i=Arrays.asList(ProfileStore.FLAGS).indexOf(id);return i>=0?FLAG_NAMES[i]:id.equals("crosshair")?t("Custom crosshair","Özel nişangâh"):RuntimeHudEditor.title(id);}
    private static boolean flag(String id){return Arrays.asList(ProfileStore.FLAGS).contains(id);}
    private static boolean enabled(String id)throws Exception{return flag(id)?RuntimeHooks.State.class.getField(id).getBoolean(RuntimeHooks.state):id.equals("crosshair")?RuntimeProfiles.crosshair().enabled:RuntimeHud.layout().elements.get(id).enabled;}
    private static String normalized(String text){return java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replace('ı','i');}
    private static List<String> entries(State s){
        LinkedHashSet<String> ordered=new LinkedHashSet<String>(Arrays.asList("fps","cps","zoom","freelook","armor","keys"));ordered.addAll(Arrays.asList(ProfileStore.FLAGS));ordered.add("crosshair");ordered.addAll(Arrays.asList(HudLayout.IDS));List<String> ids=new ArrayList<String>(ordered);
        List<String> filtered=new ArrayList<String>();String q=normalized(s.query).trim();
        for(String id:ids){
            if(s.bindings&&!flag(id))continue;
            String category=flag(id)?(Arrays.asList("fullbright","nightvision","nohurtcam").contains(id)?"visual":"gameplay"):id.equals("crosshair")?"visual":"hud";
            if(s.category.equals("favorites")&&!RuntimeProfiles.favorite(id))continue;
            if(!s.category.equals("all")&&!s.category.equals("favorites")&&!s.category.equals(category))continue;
            if(!q.isEmpty()&&!normalized(title(id)+" "+id).contains(q))continue;filtered.add(id);
        }return filtered;
    }
    private static void populateFeatures(final State s)throws Exception{
        final WorkbenchLayout l=s.layout;int filterW=l.compact?l.content:(l.content*58/100),gap=3,bw=(filterW-4*gap)/5;
        for(int i=0;i<5;i++){final int category=i;Control c=button(s,l.x+i*(bw+gap),l.categoryY,bw,18,(RuntimeUi.tr()?CATEGORY_TR:CATEGORY_EN)[i],s.category.equals(CATEGORIES[i]),new Runnable(){public void run(){s.category=CATEGORIES[category];s.page=0;s.waiting=null;refresh(s);}});c.role="category";c.id=Integer.toString(i);}
        int sx=l.compact?l.x:l.x+filterW+6,sw=l.compact?l.content:l.content-filterW-6;
        input(s,sx,l.searchY,sw,18,s.query,t("Search...","Ara..."),new Consumer<String>(){public void accept(String value){s.query=value;s.page=0;s.focusInput=true;refresh(s);}});
        List<String> ids=entries(s);String filter=s.bindings+"|"+s.category+"|"+s.query;
        if(!filter.equals(s.scrollFilter)){s.scroll.reset();s.scrollFilter=filter;}
        int contentHeight=((ids.size()+l.columns-1)/l.columns)*(l.cardHeight+8)-8;
        s.scroll.bounds(contentHeight-(l.gridBottom-l.gridTop));s.totalPages=1;
        for(int i=0;i<ids.size();i++){
            final String id=ids.get(i);s.visible.add(id);int x=l.x(i),y=l.y(i),ch=l.cardHeight;
            Control body=button(s,x+2,y+2,l.cardWidth-27,ch-43,title(id),false,new Runnable(){public void run(){options(s,id);}});body.role="card-body";body.id=id;
            Control favorite=button(s,x+l.cardWidth-23,y+4,19,18,RuntimeProfiles.favorite(id)?"*":"+",RuntimeProfiles.favorite(id),new Runnable(){public void run(){try{RuntimeProfiles.favoriteToggle(id);refresh(s);}catch(Exception e){error(s,e);}}});favorite.role="favorite";favorite.id=id;
            Control options=button(s,x+2,y+ch-39,l.cardWidth-4,18,title(id)+" options",false,new Runnable(){public void run(){options(s,id);}});options.role="card-options";options.id=id;
            Control toggle=button(s,x+2,y+ch-20,l.cardWidth-4,18,title(id)+": "+(enabled(id)?"On":"Off"),enabled(id),new Runnable(){public void run(){if(s.bindings){s.waiting=id;s.message=t("Press a key · Esc cancels","Tuşa bas · Esc iptal");return;}toggle(s,id);}});toggle.role="card-toggle";toggle.id=id;
        }
        button(s,l.x,l.footer,28,20,"<",false,new Runnable(){public void run(){s.scroll.by(-(l.gridBottom-l.gridTop)*.9);}});
        button(s,l.x+33,l.footer,28,20,">",false,new Runnable(){public void run(){s.scroll.by((l.gridBottom-l.gridTop)*.9);}});
        positionCards(s);
    }
    private static boolean card(Control c){return c.role.startsWith("card-")||c.role.equals("favorite");}
    private static void positionCards(State s)throws Exception{
        int offset=(int)Math.round(s.scroll.offset());
        for(Control c:s.controls)if(card(c)){
            c.y=c.baseY-offset;Object widget=c.widget.get();if(widget==null)continue;
            int h=WorkshopScroll.height(c.y,c.h,s.layout.gridTop,s.layout.gridBottom),y=WorkshopScroll.top(c.y,s.layout.gridTop);
            RuntimeHooks.call(widget,new String[]{"setY","method_46419"},y);
            RuntimeHooks.call(widget,new String[]{"setHeight","method_53533"},h);
            RuntimeHooks.field(widget,"visible","field_22764").setBoolean(widget,h>0);
            RuntimeHooks.field(widget,"active","field_22763").setBoolean(widget,h>0);
        }
    }
    private static void options(State s,String id){if(!flushSliders(s))return;s.mode=id.equals("crosshair")?"crosshair":"options";s.option=id;s.page=0;s.waiting=null;refresh(s);}
    private static void toggle(State s,String id){try{
        if(flag(id))RuntimeHooks.toggle(id);
        else if(id.equals("crosshair")){CrosshairSettings c=RuntimeProfiles.crosshair();boolean old=c.enabled;c.enabled=!old;try{RuntimeProfiles.saveCrosshair();}catch(Exception e){c.enabled=old;throw e;}RuntimeNotices.feature(id,c.enabled);}
        else{HudLayout.Element e=RuntimeHud.layout().elements.get(id);boolean old=e.enabled;e.enabled=!old;if(!RuntimeHud.save()){e.enabled=old;throw new java.io.IOException("HUD save failed");}RuntimeNotices.feature(id,e.enabled);}
        refresh(s);
    }catch(Exception e){error(s,e);}}
    private static void pager(final State s,final int pages)throws Exception{
        WorkbenchLayout l=s.layout;s.totalPages=pages;
        button(s,l.x,l.footer,28,20,"<",false,new Runnable(){public void run(){s.page=Math.max(0,s.page-1);refresh(s);}});
        button(s,l.x+33,l.footer,28,20,">",false,new Runnable(){public void run(){s.page=Math.min(pages-1,s.page+1);refresh(s);}});
    }
    private static int formWidth(WorkbenchLayout l){return l.content>=350?(l.content-18)/2:l.content;}
    private static int formStart(WorkbenchLayout l){return l.content>=350?l.gridTop:l.gridTop+Math.min(62,(l.gridBottom-l.gridTop)/3)+9;}
    private static int formRows(WorkbenchLayout l){return Math.max(1,(l.gridBottom-formStart(l))/32);}
    private static void populateCrosshair(final State s)throws Exception{
        final WorkbenchLayout l=s.layout;final CrosshairSettings c=RuntimeProfiles.crosshair();int start=formStart(l),fw=formWidth(l),rows=formRows(l),pages=(13+rows-1)/rows;s.page=Math.min(s.page,pages-1);
        for(int i=0;i<rows&&s.page*rows+i<13;i++){
            final int setting=s.page*rows+i;int y=start+i*32;
            if(setting<6){Control control=button(s,l.x,y,fw,29,settingLabel(setting,c),setting==0?c.enabled:setting==3?c.outline:setting==4?c.dot:setting==5&&c.dynamic,new Runnable(){public void run(){try{
                JsonObject before=c.toJson();switch(setting){case 0:c.enabled=!c.enabled;break;case 1:c.shape=CrosshairSettings.SHAPES[(Arrays.asList(CrosshairSettings.SHAPES).indexOf(c.shape)+1)%4];break;case 2:int index=0;for(int n=0;n<CrosshairSettings.COLORS.length;n++)if(CrosshairSettings.COLORS[n]==c.color)index=n;c.color=CrosshairSettings.COLORS[(index+1)%CrosshairSettings.COLORS.length];break;case 3:c.outline=!c.outline;break;case 4:c.dot=!c.dot;break;case 5:c.dynamic=!c.dynamic;break;}
                try{RuntimeProfiles.saveCrosshair();}catch(Exception failure){restore(c,before);throw failure;}if(setting==0)RuntimeNotices.feature("crosshair",c.enabled);refresh(s);
            }catch(Exception e){error(s,e);}}});control.role=setting==1?"choice":setting==2?"color":"switch";
            }else slider(s,"crosshair."+setting,l.x,y,fw);
        }pager(s,pages);
    }
    private static void populateOptions(final State s)throws Exception{
        WorkbenchLayout l=s.layout;int start=formStart(l),fw=formWidth(l),rows=formRows(l),count=flag(s.option)?2:7,pages=(count+rows-1)/rows;s.page=Math.min(s.page,pages-1);
        for(int i=0;i<rows&&s.page*rows+i<count;i++){
            final int setting=s.page*rows+i;int y=start+i*32;final String id=s.option;
            if(setting==0){button(s,l.x,y,fw,29,t("Enabled: ","Etkin: ")+(enabled(id)?t("On","Açık"):t("Off","Kapalı")),enabled(id),new Runnable(){public void run(){toggle(s,id);}}).role="switch";}
            else if(flag(id)){button(s,l.x,y,fw,29,t("Keybind: ","Tuş: ")+RuntimeBindings.label(id),false,new Runnable(){public void run(){s.waiting=id;s.message=t("Press a key · Backspace clears","Bir tuşa bas · Backspace kaldırır");}}).role="choice";}
            else if(setting==1||setting==2)slider(s,setting==1?"hud.scale":"hud.opacity",l.x,y,fw);
            else if(setting==6)button(s,l.x,y,fw,29,t("Edit position","Konumu düzenle"),false,new Runnable(){public void run(){try{if(!flushSliders(s))return;RuntimeUi.openHudEditorFor(s.owner.get(),id);}catch(Exception e){error(s,e);}}}).role="primary";
            else{final HudLayout.Element e=RuntimeHud.layout().elements.get(id);String label=setting==3?t("Background: ","Arka plan: ")+(e.background?t("On","Açık"):t("Off","Kapalı")):setting==4?t("Text color","Yazı rengi"):t("Text shadow: ","Yazı gölgesi: ")+(e.shadow?t("On","Açık"):t("Off","Kapalı"));
                Control control=button(s,l.x,y,fw,29,label,setting==3?e.background:setting==5&&e.shadow,new Runnable(){public void run(){if(setting==3)e.background=!e.background;else if(setting==5)e.shadow=!e.shadow;else{int index=0;for(int n=0;n<CrosshairSettings.COLORS.length;n++)if(CrosshairSettings.COLORS[n]==e.color)index=n;e.color=CrosshairSettings.COLORS[(index+1)%CrosshairSettings.COLORS.length];}if(!RuntimeHud.save())s.message=t("Could not save HUD","HUD kaydedilemedi");refresh(s);}});control.role=setting==4?"color":"switch";
            }
        }pager(s,pages);
    }
    private static void slider(State s,String key,int x,int y,int width)throws Exception{
        Object widget=WorkshopSlider.create(s.owner.get(),s,key,x,y,width,29,sliderValue(s,key));Control c=new Control(widget,key,x,y,width,29,false);c.role="slider";c.id=key;s.controls.add(c);
    }
    private static double sliderValue(State s,String key){
        if(key.equals("hud.scale"))return (RuntimeHud.layout().elements.get(s.option).scale-.5)/2;
        if(key.equals("hud.opacity"))return RuntimeHud.layout().elements.get(s.option).opacity;
        CrosshairSettings c=RuntimeProfiles.crosshair();int n=Integer.parseInt(key.substring(10));switch(n){case 6:return (c.length-1)/19D;case 7:return c.gap/16D;case 8:return (c.thickness-1)/5D;case 9:return (c.opacity-.1)/.9;case 10:return ((c.color>>16)&255)/255D;case 11:return ((c.color>>8)&255)/255D;default:return (c.color&255)/255D;}
    }
    private static String sliderLabel(State s,String key){if(key.equals("hud.scale"))return t("Size: ","Boyut: ")+Math.round(RuntimeHud.layout().elements.get(s.option).scale*100)+"%";if(key.equals("hud.opacity"))return t("Opacity: ","Opaklık: ")+Math.round(RuntimeHud.layout().elements.get(s.option).opacity*100)+"%";return settingLabel(Integer.parseInt(key.substring(10)),RuntimeProfiles.crosshair());}
    public static void sliderApplied(Object widget){
        Object owner=RuntimeHooks.get(widget,"centuriaOwner");if(!(owner instanceof State))return;State s=(State)owner;String key=(String)RuntimeHooks.get(widget,"centuriaSetting");double v=HudLayout.clamp(WorkshopSlider.value(widget),0,1);
        if(key.startsWith("hud.")){HudLayout.Element e=RuntimeHud.layout().elements.get(s.option);if(key.equals("hud.scale"))e.scale=Math.round((.5+2*v)*100)/100D;else e.opacity=Math.round(v*100)/100D;}
        else{CrosshairSettings c=RuntimeProfiles.crosshair();int n=Integer.parseInt(key.substring(10));switch(n){case 6:c.length=1+(int)Math.round(19*v);break;case 7:c.gap=(int)Math.round(16*v);break;case 8:c.thickness=1+(int)Math.round(5*v);break;case 9:c.opacity=.1+.9*v;break;case 10:c.color=(c.color&0xFFFF)|((int)Math.round(v*255)<<16);break;case 11:c.color=(c.color&0xFF00FF)|((int)Math.round(v*255)<<8);break;case 12:c.color=(c.color&0xFFFF00)|(int)Math.round(v*255);break;}}
        s.sliderDirty=true;sliderMessage(widget);
    }
    public static void sliderMessage(Object widget){Object owner=RuntimeHooks.get(widget,"centuriaOwner");if(!(owner instanceof State))return;State s=(State)owner;String key=(String)RuntimeHooks.get(widget,"centuriaSetting");try{RuntimeUi.message(widget,sliderLabel(s,key));}catch(Exception ignored){}}
    private static boolean flushSliders(State s){if(!s.sliderDirty)return true;try{if(s.mode.equals("crosshair"))RuntimeProfiles.saveCrosshair();else if(!RuntimeHud.save())throw new java.io.IOException("HUD save failed");s.sliderDirty=false;return true;}catch(Exception e){error(s,e);return false;}}
    static boolean finish(Object screen){State s=states.get(screen);return s==null||flushSliders(s);}
    private static void restore(CrosshairSettings c,JsonObject json){CrosshairSettings b=CrosshairSettings.fromJson(json);c.enabled=b.enabled;c.shape=b.shape;c.color=b.color;c.length=b.length;c.thickness=b.thickness;c.gap=b.gap;c.opacity=b.opacity;c.outline=b.outline;c.dot=b.dot;c.dynamic=b.dynamic;}
    private static String shapeName(String shape){int i=Arrays.asList(CrosshairSettings.SHAPES).indexOf(shape);return (RuntimeUi.tr()?new String[]{"Artı","Nokta","Halka","Köşeler"}:new String[]{"Cross","Dot","Ring","Brackets"})[Math.max(0,i)];}
    private static String settingLabel(int i,CrosshairSettings c){String on=t("On","Açık"),off=t("Off","Kapalı");switch(i){case 0:return t("Show in game: ","Oyunda göster: ")+(c.enabled?on:off);case 1:return t("Shape: ","Şekil: ")+shapeName(c.shape);case 2:return t("Color: #","Renk: #")+String.format(Locale.ROOT,"%06X",c.color);case 3:return t("Outline: ","Dış çizgi: ")+(c.outline?on:off);case 4:return t("Center dot: ","Merkez nokta: ")+(c.dot?on:off);case 5:return t("Dynamic: ","Dinamik: ")+(c.dynamic?on:off);case 6:return t("Length: ","Uzunluk: ")+c.length;case 7:return t("Gap: ","Açıklık: ")+c.gap;case 8:return t("Thickness: ","Kalınlık: ")+c.thickness;case 9:return t("Opacity: ","Opaklık: ")+Math.round(c.opacity*100)+"%";case 10:return t("Red: ","Kırmızı: ")+((c.color>>16)&255);case 11:return t("Green: ","Yeşil: ")+((c.color>>8)&255);default:return t("Blue: ","Mavi: ")+(c.color&255);}}
    private static void populateProfiles(final State s)throws Exception{
        final WorkbenchLayout l=s.layout;
        input(s,l.x,l.categoryY,l.content,20,s.name,t("Profile name...","Profil adı..."),new Consumer<String>(){public void accept(String value){s.name=value;}});
        String[] labels={t("Save new","Yeni kaydet"),t("Overwrite","Üzerine yaz"),s.selected!=null&&s.selected.equals(s.confirmDelete)?t("Confirm?","Onayla?"):t("Delete","Sil"),t("Import","İçe aktar"),t("Export","Dışa aktar"),t("Presets","Hazırlar")};
        int bw=(l.content-8)/3;
        for(int i=0;i<6;i++){final int action=i;button(s,l.x+(i%3)*(bw+4),l.gridTop+(i/3)*24,bw,20,labels[i],false,new Runnable(){public void run(){profileAction(s,action);}});}
        s.profiles.clear();s.profiles.addAll(RuntimeProfiles.store().list());int rows=Math.max(1,(l.gridBottom-l.gridTop-52)/34),pages=Math.max(1,(s.profiles.size()+rows-1)/rows);s.page=Math.min(s.page,pages-1);
        for(int i=0;i<rows&&s.page*rows+i<s.profiles.size();i++){
            final JsonObject profile=s.profiles.get(s.page*rows+i);final String id=profile.get("id").getAsString();int y=l.gridTop+52+i*34;
            button(s,l.x,y,l.content-59,29,profile.get("name").getAsString(),id.equals(s.selected),new Runnable(){public void run(){s.selected=id;s.name=profile.get("name").getAsString();s.confirmDelete=null;refresh(s);}});
            button(s,l.x+l.content-55,y,55,29,t("Apply","Uygula"),false,new Runnable(){public void run(){try{if(!flushSliders(s))return;RuntimeProfiles.apply(profile);s.selected=id;s.message=t("Profile applied","Profil uygulandı");refresh(s);}catch(Exception e){error(s,e);}}});
        }
        pager(s,pages);
    }
    private static void populateServers(final State s)throws Exception{
        final WorkbenchLayout l=s.layout;s.serverLabel=RuntimeServerProfiles.linkedName();int half=(l.content-4)/2;
        button(s,l.x,l.gridTop,half,20,t("Link selected here","Seçileni buraya bağla"),false,new Runnable(){public void run(){try{selected(s);RuntimeServerProfiles.bind(s.selected);s.message=RuntimeServerProfiles.status();refresh(s);}catch(Exception e){error(s,e);}}});
        button(s,l.x+half+4,l.gridTop,l.content-half-4,20,t("Unlink server","Sunucu bağını kaldır"),false,new Runnable(){public void run(){try{RuntimeServerProfiles.unbind();s.message=RuntimeServerProfiles.status();refresh(s);}catch(Exception e){error(s,e);}}});
        s.profiles.clear();s.profiles.addAll(RuntimeProfiles.store().list());int rows=Math.max(1,(l.gridBottom-l.gridTop-48)/34),pages=Math.max(1,(s.profiles.size()+rows-1)/rows);s.page=Math.min(s.page,pages-1);
        for(int i=0;i<rows&&s.page*rows+i<s.profiles.size();i++){
            final JsonObject profile=s.profiles.get(s.page*rows+i);final String id=profile.get("id").getAsString();
            button(s,l.x,l.gridTop+48+i*34,l.content,29,profile.get("name").getAsString(),id.equals(s.selected),new Runnable(){public void run(){s.selected=id;refresh(s);}});
        }pager(s,pages);
    }
    private static JsonObject selected(State s)throws Exception{for(JsonObject p:RuntimeProfiles.store().list())if(p.get("id").getAsString().equals(s.selected))return p;throw new IllegalArgumentException(t("Select a profile first","Önce bir profil seç"));}
    private static void profileAction(final State s,int action){try{
        switch(action){
            case 0:s.selected=RuntimeProfiles.store().add(RuntimeProfiles.snapshot(s.name));s.message=t("Profile saved","Profil kaydedildi");break;
            case 1:JsonObject current=selected(s);if(!("replace:"+s.selected).equals(s.confirmDelete)){s.confirmDelete="replace:"+s.selected;s.message=t("Click Overwrite again to confirm","Onay için Üzerine yaz'a tekrar bas");refresh(s);return;}RuntimeProfiles.store().replace(s.selected,RuntimeProfiles.snapshot(s.name));s.confirmDelete=null;s.message=t("Profile updated","Profil güncellendi");break;
            case 2:selected(s);if(!s.selected.equals(s.confirmDelete)){s.confirmDelete=s.selected;s.message=t("Click Delete again to confirm","Onay için Sil'e tekrar bas");refresh(s);return;}RuntimeProfiles.store().remove(s.selected);RuntimeServerProfiles.links().removeProfile(s.selected);s.selected=null;s.confirmDelete=null;s.message=t("Profile deleted","Profil silindi");break;
            case 3:pick(s,false);return;
            case 4:selected(s);pick(s,true);return;
            case 5:presets(s);break;
        }refresh(s);
    }catch(Exception e){error(s,e);}}
    private static void presets(State s)throws Exception{
        ProfileStore store=RuntimeProfiles.store();List<JsonObject> batch=new ArrayList<JsonObject>();
        for(String name:new String[]{"Centuria PvP","Centuria Survival","Centuria Minimal"}){
            boolean exists=false;for(JsonObject p:store.list())if(name.equals(p.get("name").getAsString()))exists=true;if(exists)continue;
            HudLayout hud=new HudLayout();CrosshairSettings c=new CrosshairSettings();c.enabled=true;c.color=0xCDB17D;
            Set<String> show=new HashSet<String>(Arrays.asList(name.endsWith("PvP")?new String[]{"fps","cps","ping","keys","armor","effects"}:name.endsWith("Survival")?new String[]{"fps","coordinates","direction","item","armor","effects","biome"}:new String[]{"fps","ping","clock"}));
            for(String id:HudLayout.IDS)hud.elements.get(id).enabled=show.contains(id);if(name.endsWith("Minimal")){c.shape="DOT";c.thickness=2;}
            JsonObject flags=RuntimeProfiles.snapshot(name).getAsJsonObject("features");batch.add(ProfileStore.snapshot(name,hud,c,flags));
        }
        store.addAll(batch);s.message=t("Presets added; existing profiles kept","Hazırlar eklendi; mevcut profiller korundu");
    }
    private static void pick(final State s,final boolean exporting)throws Exception{
        final JsonObject profile=exporting?selected(s):null;s.busy=true;s.message=t("Choose a JSON file...","Bir JSON dosyası seç...");
        Thread thread=new Thread(new Runnable(){public void run(){String path=null;Exception failure=null;try{
            Class<?> dialogs=Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");
            if(exporting){Method method=dialogs.getMethod("tinyfd_saveFileDialog",CharSequence.class,CharSequence.class,Class.forName("org.lwjgl.PointerBuffer"),CharSequence.class);path=(String)method.invoke(null,"Centuria profile",Paths.get(System.getProperty("user.home"),"centuria-profile.json").toString(),null,"JSON (*.json)");}
            else{Method method=dialogs.getMethod("tinyfd_openFileDialog",CharSequence.class,CharSequence.class,Class.forName("org.lwjgl.PointerBuffer"),CharSequence.class,boolean.class);path=(String)method.invoke(null,"Centuria profile",System.getProperty("user.home"),null,"JSON (*.json)",false);}
            final String result=path;dispatch(new Runnable(){public void run(){s.busy=false;try{if(result!=null&&!result.isEmpty()){if(exporting)ProfileStore.exportFile(Paths.get(result),profile);else s.selected=RuntimeProfiles.store().add(ProfileStore.importFile(Paths.get(result)));s.message=t("Profile file saved/imported","Profil dosyası kaydedildi/içe aktarıldı");}else s.message=t("Cancelled","İptal edildi");refresh(s);}catch(Exception e){error(s,e);}}});return;
        }catch(Exception e){failure=e;}
        final Exception problem=failure;dispatch(new Runnable(){public void run(){s.busy=false;error(s,problem);}});
        }},"centuria-profile-file");thread.setDaemon(true);thread.start();
    }
    private static void dispatch(Runnable action){try{RuntimeHooks.call(RuntimeHooks.client,new String[]{"execute","method_18859"},action);}catch(Exception failure){RuntimeHooks.warn("workshop-dispatch",failure);}}
    private static void error(State s,Exception e){s.message=t("Could not save/apply: ","Kaydedilemedi/uygulanamadı: ")+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());RuntimeHooks.warn("workshop-action",e);}
    static boolean key(Object screen,int raw){
        State s=states.get(screen);if(s==null)return false;
        if(s.busy)return true;
        if(s.waiting==null)return false;String key=RuntimeBindings.fromRaw(raw);
        if("KEY_ESCAPE".equals(key)){s.waiting=null;s.message="";return true;}
        if("KEY_BACKSPACE".equals(key)||"KEY_DELETE".equals(key))key="UNBOUND";
        try{if(key!=null&&RuntimeBindings.bind(s.waiting,key)){s.waiting=null;s.message=t("Key saved","Tuş kaydedildi");refresh(s);}else s.message=t("Key reserved or already in use","Tuş ayrılmış veya kullanımda");}catch(Exception e){error(s,e);}return true;
    }
    private static void input(final State s,int x,int y,int w,int h,String value,String placeholder,Consumer<String> changed)throws Exception{
        Object screen=s.owner.get(),font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");Class<?> type=RuntimeHooks.type("net.minecraft.class_342","net.minecraft.client.gui.widget.TextFieldWidget","net.minecraft.client.gui.components.EditBox");
        Object edit=null,caption=RuntimeUi.text(placeholder);
        for(Constructor<?> constructor:type.getConstructors()){Class<?>[] a=constructor.getParameterTypes();if(a.length==6&&a[0].isInstance(font)&&a[1]==int.class&&a[2]==int.class&&a[3]==int.class&&a[4]==int.class&&a[5].isInstance(caption)){edit=constructor.newInstance(font,x+5,y+4,w-10,h-4,caption);break;}}
        if(edit==null)throw new NoSuchMethodException("Native search field");
        RuntimeHooks.call(edit,new String[]{"setText","setValue","method_1852"},value);RuntimeHooks.callQuiet(edit,new String[]{"setMaxLength","method_1880"},40);
        RuntimeHooks.callQuiet(edit,new String[]{"setDrawsBackground","setBordered","method_1858"},false);
        RuntimeHooks.call(edit,new String[]{"setChangedListener","setResponder","method_1863"},changed);
        RuntimeHooks.call(screen,new String[]{"addDrawableChild","addRenderableWidget","method_37063"},edit);s.input=edit;
        if(s.focusInput){s.focusInput=false;RuntimeHooks.callQuiet(screen,new String[]{"setInitialFocus","method_48265"},edit);RuntimeHooks.callQuiet(screen,new String[]{"setFocused","method_25395"},edit);RuntimeHooks.callQuiet(edit,new String[]{"setFocused","method_25365"},true);}
    }
    static boolean paint(Object screen,Object graphics,int mx,int my,float delta)throws Exception{
        State s=state(screen);WorkbenchLayout l=s.layout;if(l==null)return false;RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");if(!p.valid()||font==null)return false;
        int w=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),h=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
        if(s.sliderDirty&&!RuntimeHud.leftDown)flushSliders(s);
        p.fill(graphics,0,0,w,h,0x67080C10);WorkshopPaint.panel(p,graphics,l.left,l.top,l.width,l.height,0xB512191D,0x805C666B);
        WorkshopPaint.round(p,graphics,l.left+1,l.top+1,l.width-2,34,5,0xC5080D11);WorkshopPaint.line(p,graphics,l.left+1,l.top+35,l.width-2,0x49445153);
        p.fill(graphics,l.left+1,l.top+36,l.left+l.side+7,l.top+l.height-1,0x70070D12);WorkshopPaint.line(p,graphics,l.left+10,l.top+2,l.side-6,0xB2C5AA7B);
        PauseArtwork.logo(p,graphics,l.left+11,l.top+10,18);p.text(graphics,font,"CENTURIA",l.left+34,l.top+11,WorkshopPaint.TEXT);p.text(graphics,font,"CLIENT",l.left+34,l.top+23,0xFF8A999F);
        p.text(graphics,font,t("PROFILES","PROFİLLER"),l.left+10,l.top+45,0xFF8F9DA4);
        if(s.mode.equals("features")){
            int fw=l.compact?l.content:l.content*58/100,sx=l.compact?l.x:l.x+fw+6,sw=l.compact?l.content:l.content-fw-6;
            WorkshopPaint.panel(p,graphics,sx,l.searchY,sw,18,0x6B080F15,0x455B6C76);if(s.query.isEmpty())p.text(graphics,font,t("Search...","Ara..."),sx+7,l.searchY+5,0xFF82939E);
            if(s.input!=null)RuntimeHooks.callQuiet(s.input,new String[]{"render","method_25394","extractRenderState"},graphics,mx,my,delta);
            long now=System.nanoTime();s.scroll.advance(s.scrollFrame==0?0:(now-s.scrollFrame)/1_000_000_000D);s.scrollFrame=now;positionCards(s);
            RuntimeHooks.call(graphics,new String[]{"enableScissor","method_44379"},l.x,l.gridTop,l.x+l.content,l.gridBottom);
            try{paintCards(s,p,graphics,font,mx,my);for(Control c:s.controls)if(card(c)&&c.y+c.h>l.gridTop&&c.y<l.gridBottom)paintControl(s,c,p,graphics,font,mx,my);}
            finally{RuntimeHooks.call(graphics,new String[]{"disableScissor","method_44380"});}
        }else if(s.mode.equals("profiles")){
            WorkshopPaint.panel(p,graphics,l.x,l.categoryY,l.content,20,0x70080F15,0x455B6C76);if(s.name.isEmpty())p.text(graphics,font,t("Name your profile...","Profiline isim ver..."),l.x+7,l.categoryY+6,0xFF82939E);
            if(s.input!=null)RuntimeHooks.callQuiet(s.input,new String[]{"render","method_25394","extractRenderState"},graphics,mx,my,delta);

        }else if(s.mode.equals("servers")){
            p.text(graphics,font,p.fit(font,t("Server profiles","Sunucu profilleri"),l.content),l.x,l.categoryY+5,WorkshopPaint.TEXT);
            p.text(graphics,font,p.fit(font,s.serverLabel,l.content),l.x,l.gridTop+28,0xFF93A0AE);
        }else{
            p.text(graphics,font,p.fit(font,(s.mode.equals("crosshair")?t("Crosshair Studio","Nişangâh Stüdyosu"):title(s.option)),l.content-6),l.x,l.categoryY+5,WorkshopPaint.TEXT);
            preview(s,p,graphics,font);
        }
        for(Control c:s.controls)if(!s.mode.equals("features")||!card(c))paintControl(s,c,p,graphics,font,mx,my);
        p.text(graphics,font,s.mode.equals("features")?(l.content<240?Integer.toString(s.visible.size()):s.visible.size()+t(" features"," özellik")):(s.page+1)+" / "+s.totalPages,l.x+68,l.footer+5,0xFF93A0AE);
        if(s.mode.equals("features")&&s.scroll.maximum()>0){int track=l.gridBottom-l.gridTop,thumb=Math.max(10,(int)Math.round(track*track/(track+s.scroll.maximum()))),ty=l.gridTop+(int)Math.round((track-thumb)*s.scroll.offset()/s.scroll.maximum());WorkshopPaint.round(p,graphics,l.x+l.content+4,l.gridTop,2,track,1,0x304D5D68);WorkshopPaint.round(p,graphics,l.x+l.content+4,ty,2,thumb,1,0xA9B5C6C8);}
        if(s.totalPages>1){int track=l.gridBottom-l.gridTop,thumb=Math.max(10,track/s.totalPages),ty=l.gridTop+(track-thumb)*s.page/Math.max(1,s.totalPages-1);WorkshopPaint.round(p,graphics,l.x+l.content+4,l.gridTop,2,track,1,0x304D5D68);WorkshopPaint.round(p,graphics,l.x+l.content+4,ty,2,thumb,1,0xA9B5C6C8);}
        if(!s.message.isEmpty()){
            WorkshopPaint.round(p,graphics,l.left+7,l.top+l.height+3,l.width-14,13,4,0xE0101519);
            p.text(graphics,font,p.fit(font,s.message,l.width-26),l.left+13,Math.min(h-9,l.top+l.height+6),0xFFFFD89D);
        }
        return true;
    }
    private static void paintCards(State s,RuntimeUi.Painter p,Object g,Object font,int mx,int my)throws Exception{
        WorkbenchLayout l=s.layout;if(s.visible.isEmpty()){WorkshopIcons.draw(p,g,"zoom",l.x+l.content/2-15,l.gridTop+14,30,0xFF8E9CA5);WorkshopPaint.center(p,g,font,t("No matching features","Eşleşen özellik yok"),l.x,l.gridTop+53,l.content,WorkshopPaint.MUTED);return;}
        for(int i=0;i<s.visible.size();i++){
            String id=s.visible.get(i);int x=l.x(i),y=l.y(i)-(int)Math.round(s.scroll.offset()),cw=l.cardWidth,ch=l.cardHeight;if(y+ch<=l.gridTop||y>=l.gridBottom)continue;boolean hover=mx>=x&&mx<x+cw&&my>=y&&my<y+ch&&my>=l.gridTop&&my<l.gridBottom;
            for(Control control:s.controls)if(control.id.equals(id)&&Boolean.TRUE.equals(RuntimeHooks.callQuiet(control.widget.get(),new String[]{"isFocused","method_25370"})))hover=true;
            WorkshopPaint.panel(p,g,x,y,cw,ch,hover?0xA5232D32:0x381A2329,hover?0xBAA8AEAA:0x6854646B);
            int icon=Math.min(34,Math.max(19,ch-68));WorkshopIcons.draw(p,g,id,x+(cw-icon)/2,y+Math.max(8,(ch-43-icon-12)/2-6),icon,0xFFE9ECE9);
            WorkshopPaint.center(p,g,font,title(id),x,y+ch-53,cw,0xFFD7DDD9);
        }
    }
    private static void paintControl(State s,Control c,RuntimeUi.Painter p,Object g,Object font,int mx,int my)throws Exception{
        if(c.role.equals("card-body"))return;
        boolean hover=mx>=c.x&&mx<c.x+c.w&&my>=c.y&&my<c.y+c.h&&(!card(c)||my>=s.layout.gridTop&&my<s.layout.gridBottom),focus=Boolean.TRUE.equals(RuntimeHooks.callQuiet(c.widget.get(),new String[]{"isFocused","method_25370"}));c.hover+=((hover?1D:0D)-c.hover)*.22;
        if(c.role.equals("favorite")){if(hover||focus)WorkshopPaint.round(p,g,c.x,c.y,c.w,c.h,4,0x663F4F58);WorkshopIcons.draw(p,g,"star",c.x+3,c.y+2,13,c.selected?WorkshopPaint.GOLD:0x818F9FA6);return;}
        if(c.role.equals("card-toggle")){
            WorkshopPaint.round(p,g,c.x,c.y,c.w,c.h,4,c.selected?(hover?0xFF369C79:0xE52B8163):(hover?0xFFA24B5D:0xDC753E4D));
            String text=s.bindings?RuntimeBindings.label(c.id):c.selected?t("ENABLED","AÇIK"):t("DISABLED","KAPALI");WorkshopPaint.center(p,g,font,text,c.x,c.y+5,c.w,0xFFF3F5F1);return;
        }
        if(c.role.equals("card-options")){
            p.fill(g,c.x,c.y,c.x+c.w,c.y+c.h,hover?0xBD4C5D62:0x8B354149);WorkshopPaint.line(p,g,c.x,c.y,c.w,0x425F737D);WorkshopPaint.center(p,g,font,t("OPTIONS","AYARLAR"),c.x,c.y+5,c.w,0xFFE6EAE5);return;
        }
        if(c.role.equals("slider")){
            WorkshopPaint.panel(p,g,c.x,c.y,c.w,c.h,0x64101A20,focus?0xFFCCB17D:0x354C5B63);p.text(g,font,p.fit(font,sliderLabel(s,c.id),c.w-14),c.x+7,c.y+5,WorkshopPaint.TEXT);
            double v=sliderValue(s,c.id);int track=c.w-18,fill=(int)Math.round(track*v);WorkshopPaint.round(p,g,c.x+9,c.y+21,track,3,1,0xFF43515A);WorkshopPaint.round(p,g,c.x+9,c.y+21,Math.max(1,fill),3,1,WorkshopPaint.GOLD);WorkshopPaint.round(p,g,c.x+6+fill,c.y+18,6,9,2,0xFFE7EADD);return;
        }
        if(c.role.equals("color")){
            int color=s.mode.equals("crosshair")?RuntimeProfiles.crosshair().color:RuntimeHud.layout().elements.get(s.option).color;
            WorkshopPaint.panel(p,g,c.x,c.y,c.w,c.h,hover?0xA42B383E:0x65121C23,focus?WorkshopPaint.GOLD:0x354C5B63);
            String label=t("Color: #","Renk: #")+String.format(Locale.ROOT,"%06X",color);p.text(g,font,p.fit(font,label,c.w-39),c.x+8,c.y+10,WorkshopPaint.TEXT);
            WorkshopPaint.round(p,g,c.x+c.w-28,c.y+7,19,16,3,0x8865757A);WorkshopPaint.round(p,g,c.x+c.w-27,c.y+8,17,14,2,0xFF000000|color);return;
        }
        if(c.role.equals("switch")){
            WorkshopPaint.panel(p,g,c.x,c.y,c.w,c.h,hover?0xA42B383E:0x65121C23,focus?WorkshopPaint.GOLD:0x354C5B63);String text=c.label;int split=text.indexOf(":");if(split>=0)text=text.substring(0,split);p.text(g,font,p.fit(font,text,c.w-43),c.x+8,c.y+10,WorkshopPaint.TEXT);
            WorkshopPaint.round(p,g,c.x+c.w-33,c.y+9,25,12,6,c.selected?0xFF408E75:0xFF4B5660);WorkshopPaint.round(p,g,c.x+c.w-(c.selected?19:30),c.y+11,8,8,4,0xFFE8EAE4);return;
        }
        if(c.role.equals("profile")){
            WorkshopPaint.round(p,g,c.x,c.y,c.w,c.h,3,c.selected?0x875D5845:hover?0x99313D45:0x421A252D);if(c.selected)p.fill(g,c.x,c.y+3,c.x+2,c.y+c.h-3,WorkshopPaint.GOLD);
            WorkshopIcons.draw(p,g,"profiles",c.x+5,c.y+6,11,c.selected?WorkshopPaint.GOLD:0xFF94A4AD);String name=c.label.startsWith("Centuria ")?c.label.substring(9):c.label;p.text(g,font,p.fit(font,name,c.w-23),c.x+20,c.y+7,WorkshopPaint.TEXT);return;
        }
        int bg=c.selected?0x9C6C6146:hover||focus?0xAD3E4D55:0x71303C44;
        if(c.role.equals("tab"))bg=c.selected?0x93565F5E:hover?0x803B474D:0x341E2B34;
        if(c.role.equals("primary"))bg=hover?0xD85A796F:0xB23D655A;
        if(c.role.equals("close"))bg=hover?0xCD965261:0x75435056;
        WorkshopPaint.panel(p,g,c.x,c.y,c.w,c.h,bg,focus?WorkshopPaint.GOLD:c.selected?0x877B8B83:0x34596B72);
        String label=c.label;
        if(c.role.equals("category")){int i=Integer.parseInt(c.id);label=(RuntimeUi.tr()?new String[]{"Tümü","Favori","Oyun","HUD","Görsel"}:new String[]{"All","Favs","Play","HUD","Visual"})[i];}
        if(c.role.equals("tab"))label=label.toUpperCase(Locale.ROOT);
        WorkshopPaint.center(p,g,font,label,c.x,c.y+Math.max(2,(c.h-8)/2),c.w,s.busy?0xFF89939E:WorkshopPaint.TEXT);
    }
    private static void preview(State s,RuntimeUi.Painter p,Object g,Object font)throws Exception{
        WorkbenchLayout l=s.layout;boolean wide=l.content>=350;int fw=formWidth(l),px=wide?l.x+fw+16:l.x,py=l.gridTop,pw=wide?l.content-fw-16:l.content,ph=wide?l.gridBottom-l.gridTop:Math.min(62,(l.gridBottom-l.gridTop)/3);
        WorkshopPaint.panel(p,g,px,py,pw,ph,0x68090F14,0x354F6069);WorkshopPaint.center(p,g,font,t("LIVE PREVIEW","CANLI ÖNİZLEME"),px,py+7,pw,0xFF81929C);
        if(s.mode.equals("crosshair")){
            CrosshairSettings c=RuntimeProfiles.crosshair();int extent=2;for(int[] rect:c.rectangles(true))extent=Math.max(extent,Math.max(Math.abs(rect[0])+rect[2],Math.abs(rect[1])+rect[3])+2);int zoom=Math.max(1,Math.min(4,Math.min(pw-16,Math.max(12,ph-30))/(extent*2))),cx=px+pw/2,cy=py+ph/2+5;
            p.fill(g,cx,py+21,cx+1,py+ph-7,0x264B6471);p.fill(g,px+8,cy,px+pw-8,cy+1,0x264B6471);RuntimeCrosshair.draw(p,g,c,cx,cy,c.dynamic&&(System.nanoTime()/1_000_000_000L)%2==0,zoom);
            if(wide){String status=c.enabled?zoom+"x · "+shapeName(c.shape):t("Preview only - enable Show in game","Yalnızca önizleme - Oyunda göster kapalı");WorkshopPaint.center(p,g,font,p.fit(font,status,pw-12),px,py+ph-20,pw,c.enabled?0xFF8E9FA6:WorkshopPaint.GOLD);}
        }else if(flag(s.option)){
            int icon=Math.min(38,Math.max(15,ph-32));WorkshopIcons.draw(p,g,s.option,px+(pw-icon)/2,py+Math.max(22,(ph-icon)/2-15),icon,0xFFE4EAE4);if(wide){WorkshopPaint.center(p,g,font,title(s.option),px,py+ph/2+30,pw,WorkshopPaint.TEXT);String hint=RuntimeBindings.label(s.option);WorkshopPaint.center(p,g,font,hint,px,py+ph/2+45,pw,WorkshopPaint.GOLD);}
        }else RuntimeHud.preview(g,s.option,px+7,py+22,pw-14,Math.max(12,ph-32));
    }
    public static boolean scroll(Object screen,double x,double y,double amount){
        State s=states.get(screen);if(s==null||s.layout==null||Double.isNaN(amount)||Double.isInfinite(amount)||amount==0||x<s.layout.x||x>s.layout.x+s.layout.content+8||y<s.layout.gridTop||y>s.layout.gridBottom)return false;
        if(s.mode.equals("features")){s.scroll.wheel(amount);return true;}
        if(s.totalPages<=1)return false;if(!flushSliders(s))return true;int before=s.page;s.page=Math.max(0,Math.min(s.totalPages-1,s.page+(amount>0?-1:1)));if(s.page!=before)refresh(s);return true;
    }
}
