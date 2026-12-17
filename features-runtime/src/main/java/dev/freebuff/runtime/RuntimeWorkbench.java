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
        final WeakReference<Object> widget;final String label;final int x,y,w,h;final boolean selected;
        Control(Object widget,String label,int x,int y,int w,int h,boolean selected){this.widget=new WeakReference<Object>(widget);this.label=label;this.x=x;this.y=y;this.w=w;this.h=h;this.selected=selected;}
    }
    private static final class State {
        WeakReference<Object> owner;String mode="features",category="all",query="",name="",waiting,selected,confirmDelete,message="";
        int page,totalPages=1;boolean bindings,busy,focusInput;Object input;WorkbenchLayout layout;
        final List<Control> controls=new ArrayList<Control>();final List<String> visible=new ArrayList<String>();final List<JsonObject> profiles=new ArrayList<JsonObject>();
    }
    private static State state(Object screen){State s=states.get(screen);if(s==null){s=new State();s.owner=new WeakReference<Object>(screen);states.put(screen,s);}return s;}
    static void configure(Object screen,String mode){state(screen).mode=mode;}
    private static String t(String en,String tr){return RuntimeUi.tr()?tr:en;}
    private static void refresh(State s){Object screen=s.owner.get();if(screen!=null)RuntimeUi.rebuild(screen);}
    static void populate(Object screen)throws Exception{
        final State s=state(screen);int w=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),h=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
        final WorkbenchLayout l=new WorkbenchLayout(w,h);s.layout=l;s.controls.clear();s.visible.clear();s.input=null;
        String[] labels=RuntimeUi.tr()?CATEGORY_TR:CATEGORY_EN;
        for(int i=0;i<8;i++){final int index=i;boolean selected=i<5?s.mode.equals("features")&&s.category.equals(CATEGORIES[i]):i==5?s.mode.equals("crosshair"):i==7&&s.mode.equals("profiles");
            button(s,l.left+8,l.sideY(i),l.side-4,l.sideHeight(),labels[i],selected,new Runnable(){public void run(){
                s.page=0;s.waiting=null;s.message="";s.confirmDelete=null;
                if(index<5){s.mode="features";s.category=CATEGORIES[index];s.bindings=false;refresh(s);}
                else if(index==6){try{RuntimeUi.openHudEditor(s.owner.get());}catch(Exception e){error(s,e);}}
                else{s.mode=index==5?"crosshair":"profiles";refresh(s);}
            }});
        }
        try{if(s.mode.equals("features"))populateFeatures(s);else if(s.mode.equals("crosshair"))populateCrosshair(s);else populateProfiles(s);}catch(Exception unavailable){error(s,unavailable);}
        button(s,l.x+l.content-64,l.footer,64,20,t("Done","Tamam"),true,new Runnable(){public void run(){RuntimeUi.back(s.owner.get());}});
    }
    private static void button(final State s,int x,int y,int w,int h,String label,boolean selected,final Runnable action)throws Exception{
        Object screen=s.owner.get();Object widget=RuntimeUi.button(screen,33000+s.controls.size(),x,y,w,h,label,new Runnable(){public void run(){if(s.busy)return;try{action.run();}catch(Exception failure){error(s,failure);}}});
        s.controls.add(new Control(widget,label,x,y,w,h,selected));
    }
    private static String title(String id){int i=Arrays.asList(ProfileStore.FLAGS).indexOf(id);return i>=0?FLAG_NAMES[i]:id.equals("crosshair")?t("Custom crosshair","Özel nişangâh"):RuntimeHudEditor.title(id);}
    private static boolean flag(String id){return Arrays.asList(ProfileStore.FLAGS).contains(id);}
    private static boolean enabled(String id)throws Exception{return flag(id)?RuntimeHooks.State.class.getField(id).getBoolean(RuntimeHooks.state):id.equals("crosshair")?RuntimeProfiles.crosshair().enabled:RuntimeHud.layout().elements.get(id).enabled;}
    private static String normalized(String text){return java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replace('ı','i');}
    private static List<String> entries(State s){
        List<String> ids=new ArrayList<String>();ids.addAll(Arrays.asList(ProfileStore.FLAGS));ids.add("crosshair");ids.addAll(Arrays.asList(HudLayout.IDS));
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
        final WorkbenchLayout l=s.layout;
        input(s,l.x,l.top+12,l.content-58,20,s.query,t("Search features...","Özellik ara..."),new Consumer<String>(){public void accept(String value){s.query=value;s.page=0;s.focusInput=true;refresh(s);}});
        button(s,l.x+l.content-52,l.top+12,52,20,t("Keys","Tuşlar"),s.bindings,new Runnable(){public void run(){s.bindings=!s.bindings;s.page=0;s.waiting=null;refresh(s);}});
        List<String> ids=entries(s);int pages=Math.max(1,(ids.size()+l.pageSize()-1)/l.pageSize());s.page=Math.min(s.page,pages-1);
        for(int i=0;i<l.pageSize()&&s.page*l.pageSize()+i<ids.size();i++){
            final String id=ids.get(s.page*l.pageSize()+i);s.visible.add(id);int x=l.x(i),y=l.y(i);String label=title(id)+(s.bindings?": "+RuntimeBindings.label(id):enabled(id)?": "+t("On","Açık"): ": "+t("Off","Kapalı"));
            button(s,x,y,l.cardWidth-24,48,label,enabled(id),new Runnable(){public void run(){
                if(s.bindings){s.waiting=id;s.message=t("Press a key · Esc cancels · Backspace clears","Tuşa bas · Esc iptal · Backspace kaldırır");return;}
                try{
                    if(flag(id))RuntimeHooks.toggle(id);
                    else if(id.equals("crosshair")){CrosshairSettings c=RuntimeProfiles.crosshair();boolean old=c.enabled;c.enabled=!old;try{RuntimeProfiles.saveCrosshair();}catch(Exception e){c.enabled=old;throw e;}}
                    else{HudLayout.Element e=RuntimeHud.layout().elements.get(id);boolean old=e.enabled;e.enabled=!old;if(!RuntimeHud.save()){e.enabled=old;throw new java.io.IOException("HUD save failed");}}
                    refresh(s);
                }catch(Exception e){error(s,e);}
            }});
            button(s,x+l.cardWidth-21,y,21,21,RuntimeProfiles.favorite(id)?"*":"+",RuntimeProfiles.favorite(id),new Runnable(){public void run(){try{RuntimeProfiles.favoriteToggle(id);refresh(s);}catch(Exception e){error(s,e);}}});
        }
        pager(s,pages);
    }
    private static void pager(final State s,final int pages)throws Exception{
        WorkbenchLayout l=s.layout;s.totalPages=pages;
        button(s,l.x,l.footer,28,20,"<",false,new Runnable(){public void run(){s.page=Math.max(0,s.page-1);refresh(s);}});
        button(s,l.x+33,l.footer,28,20,">",false,new Runnable(){public void run(){s.page=Math.min(pages-1,s.page+1);refresh(s);}});
    }
    private static int formRows(WorkbenchLayout l){boolean wide=l.content>=300;int start=l.gridTop+(wide?0:Math.min(64,(l.gridBottom-l.gridTop)/3)+8);return Math.max(1,(l.gridBottom-start)/25);}
    private static void populateCrosshair(final State s)throws Exception{
        final WorkbenchLayout l=s.layout;final CrosshairSettings c=RuntimeProfiles.crosshair();boolean wide=l.content>=300;int start=l.gridTop+(wide?0:Math.min(64,(l.gridBottom-l.gridTop)/3)+8);int formWidth=wide?(l.content-16)/2:l.content,rows=formRows(l),count=13,pages=(count+rows-1)/rows;s.page=Math.min(s.page,pages-1);
        for(int i=0;i<rows&&s.page*rows+i<count;i++){
            final int setting=s.page*rows+i;int y=start+i*25;
            if(setting<6)button(s,l.x,y,formWidth,21,settingLabel(setting,c),false,new Runnable(){public void run(){try{
                JsonObject before=c.toJson();
                switch(setting){case 0:c.enabled=!c.enabled;break;case 1:c.shape=CrosshairSettings.SHAPES[(Arrays.asList(CrosshairSettings.SHAPES).indexOf(c.shape)+1)%CrosshairSettings.SHAPES.length];break;case 2:int index=0;for(int n=0;n<CrosshairSettings.COLORS.length;n++)if(CrosshairSettings.COLORS[n]==c.color)index=n;c.color=CrosshairSettings.COLORS[(index+1)%CrosshairSettings.COLORS.length];break;case 3:c.outline=!c.outline;break;case 4:c.dot=!c.dot;break;case 5:c.dynamic=!c.dynamic;break;}
                try{RuntimeProfiles.saveCrosshair();}catch(Exception failure){restore(c,before);throw failure;}refresh(s);
            }catch(Exception e){error(s,e);}}});
            else{
                final int property=setting;button(s,l.x+formWidth-46,y,21,21,"-",false,new Runnable(){public void run(){adjust(s,property,-1);}});button(s,l.x+formWidth-21,y,21,21,"+",false,new Runnable(){public void run(){adjust(s,property,1);}});
            }
        }
        pager(s,pages);
    }
    private static void restore(CrosshairSettings c,JsonObject json){CrosshairSettings b=CrosshairSettings.fromJson(json);c.enabled=b.enabled;c.shape=b.shape;c.color=b.color;c.length=b.length;c.thickness=b.thickness;c.gap=b.gap;c.opacity=b.opacity;c.outline=b.outline;c.dot=b.dot;c.dynamic=b.dynamic;}
    private static void adjust(State s,int property,int delta){try{CrosshairSettings c=RuntimeProfiles.crosshair();JsonObject before=c.toJson();switch(property){case 6:c.length+=delta;break;case 7:c.gap+=delta;break;case 8:c.thickness+=delta;break;case 9:c.opacity+=delta*.05;break;case 10:c.color=(c.color&0x00FFFF)|(Math.max(0,Math.min(255,((c.color>>16)&255)+delta*5))<<16);break;case 11:c.color=(c.color&0xFF00FF)|(Math.max(0,Math.min(255,((c.color>>8)&255)+delta*5))<<8);break;case 12:c.color=(c.color&0xFFFF00)|Math.max(0,Math.min(255,(c.color&255)+delta*5));break;}c.validate();try{RuntimeProfiles.saveCrosshair();}catch(Exception failure){restore(c,before);throw failure;}refresh(s);}catch(Exception e){error(s,e);}}
    private static String shapeName(String shape){int i=Arrays.asList(CrosshairSettings.SHAPES).indexOf(shape);return (RuntimeUi.tr()?new String[]{"Artı","Nokta","Halka","Köşeler"}:new String[]{"Cross","Dot","Ring","Brackets"})[Math.max(0,i)];}
    private static String settingLabel(int i,CrosshairSettings c){String on=t("On","Açık"),off=t("Off","Kapalı");switch(i){case 0:return t("Enabled: ","Etkin: ")+(c.enabled?on:off);case 1:return t("Shape: ","Şekil: ")+shapeName(c.shape);case 2:return t("Color: #","Renk: #")+String.format(Locale.ROOT,"%06X",c.color);case 3:return t("Outline: ","Dış çizgi: ")+(c.outline?on:off);case 4:return t("Center dot: ","Merkez nokta: ")+(c.dot?on:off);case 5:return t("Dynamic: ","Dinamik: ")+(c.dynamic?on:off);case 6:return t("Length: ","Uzunluk: ")+c.length;case 7:return t("Gap: ","Açıklık: ")+c.gap;case 8:return t("Thickness: ","Kalınlık: ")+c.thickness;case 9:return t("Opacity: ","Opaklık: ")+Math.round(c.opacity*100)+"%";case 10:return t("Red: ","Kırmızı: ")+((c.color>>16)&255);case 11:return t("Green: ","Yeşil: ")+((c.color>>8)&255);default:return t("Blue: ","Mavi: ")+(c.color&255);}}
    private static void populateProfiles(final State s)throws Exception{
        final WorkbenchLayout l=s.layout;
        input(s,l.x,l.top+12,l.content,20,s.name,t("Profile name...","Profil adı..."),new Consumer<String>(){public void accept(String value){s.name=value;}});
        String[] labels={t("Save new","Yeni kaydet"),t("Overwrite","Üzerine yaz"),s.selected!=null&&s.selected.equals(s.confirmDelete)?t("Confirm?","Onayla?"):t("Delete","Sil"),t("Import","İçe aktar"),t("Export","Dışa aktar"),t("Presets","Hazırlar")};
        int bw=(l.content-8)/3;
        for(int i=0;i<6;i++){final int action=i;button(s,l.x+(i%3)*(bw+4),l.gridTop+(i/3)*24,bw,20,labels[i],false,new Runnable(){public void run(){profileAction(s,action);}});}
        s.profiles.clear();s.profiles.addAll(RuntimeProfiles.store().list());int rows=Math.max(1,(l.gridBottom-l.gridTop-52)/34),pages=Math.max(1,(s.profiles.size()+rows-1)/rows);s.page=Math.min(s.page,pages-1);
        for(int i=0;i<rows&&s.page*rows+i<s.profiles.size();i++){
            final JsonObject profile=s.profiles.get(s.page*rows+i);final String id=profile.get("id").getAsString();int y=l.gridTop+52+i*34;
            button(s,l.x,y,l.content-59,29,profile.get("name").getAsString(),id.equals(s.selected),new Runnable(){public void run(){s.selected=id;s.name=profile.get("name").getAsString();s.confirmDelete=null;refresh(s);}});
            button(s,l.x+l.content-55,y,55,29,t("Apply","Uygula"),false,new Runnable(){public void run(){try{RuntimeProfiles.apply(profile);s.selected=id;s.message=t("Profile applied","Profil uygulandı");refresh(s);}catch(Exception e){error(s,e);}}});
        }
        pager(s,pages);
    }
    private static JsonObject selected(State s)throws Exception{for(JsonObject p:RuntimeProfiles.store().list())if(p.get("id").getAsString().equals(s.selected))return p;throw new IllegalArgumentException(t("Select a profile first","Önce bir profil seç"));}
    private static void profileAction(final State s,int action){try{
        switch(action){
            case 0:s.selected=RuntimeProfiles.store().add(RuntimeProfiles.snapshot(s.name));s.message=t("Profile saved","Profil kaydedildi");break;
            case 1:JsonObject current=selected(s);if(!("replace:"+s.selected).equals(s.confirmDelete)){s.confirmDelete="replace:"+s.selected;s.message=t("Click Overwrite again to confirm","Onay için Üzerine yaz'a tekrar bas");refresh(s);return;}RuntimeProfiles.store().replace(s.selected,RuntimeProfiles.snapshot(s.name));s.confirmDelete=null;s.message=t("Profile updated","Profil güncellendi");break;
            case 2:selected(s);if(!s.selected.equals(s.confirmDelete)){s.confirmDelete=s.selected;s.message=t("Click Delete again to confirm","Onay için Sil'e tekrar bas");refresh(s);return;}RuntimeProfiles.store().remove(s.selected);s.selected=null;s.confirmDelete=null;s.message=t("Profile deleted","Profil silindi");break;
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
        for(Constructor<?> constructor:type.getConstructors()){Class<?>[] a=constructor.getParameterTypes();if(a.length==6&&a[0].isInstance(font)&&a[1]==int.class&&a[2]==int.class&&a[3]==int.class&&a[4]==int.class&&a[5].isInstance(caption)){edit=constructor.newInstance(font,x+5,y+6,w-10,h-8,caption);break;}}
        if(edit==null)throw new NoSuchMethodException("Native search field");
        RuntimeHooks.call(edit,new String[]{"setText","setValue","method_1852"},value);RuntimeHooks.callQuiet(edit,new String[]{"setMaxLength","method_1880"},40);
        RuntimeHooks.callQuiet(edit,new String[]{"setDrawsBackground","setBordered","method_1858"},false);
        RuntimeHooks.call(edit,new String[]{"setChangedListener","setResponder","method_1863"},changed);
        RuntimeHooks.call(screen,new String[]{"addDrawableChild","addRenderableWidget","method_37063"},edit);s.input=edit;
        if(s.focusInput){s.focusInput=false;RuntimeHooks.callQuiet(screen,new String[]{"setInitialFocus","method_37067"},edit);RuntimeHooks.callQuiet(screen,new String[]{"setFocused","method_25395"},edit);RuntimeHooks.callQuiet(edit,new String[]{"setFocused","method_25365"},true);}
    }
    static boolean paint(Object screen,Object graphics,int mx,int my,float delta)throws Exception{
        State s=state(screen);WorkbenchLayout l=s.layout;if(l==null)return false;RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");if(!p.valid()||font==null)return false;
        int w=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),h=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
        p.fill(graphics,0,0,w,h,0x990A0D12);p.fill(graphics,l.left,l.top,l.left+l.width,l.top+l.height,0xF0171C23);p.fill(graphics,l.left,l.top,l.left+3,l.top+l.height,0xFFCDB17D);p.fill(graphics,l.left+6,l.top+6,l.left+l.side+8,l.top+l.height-6,0xA00C1117);
        p.text(graphics,font,"CENTURIA",l.left+12,l.top+13,0xFFCDB17D);p.text(graphics,font,"WORKSHOP",l.left+12,l.top+27,0xFF82919E);
        if(s.mode.equals("crosshair"))paintCrosshair(s,p,graphics,font);else{
            int iw=s.mode.equals("features")?l.content-58:l.content;p.fill(graphics,l.x,l.top+12,l.x+iw,l.top+32,0xFF0E131A);
            String value=s.mode.equals("features")?s.query:s.name;if(value.isEmpty())p.text(graphics,font,p.fit(font,s.mode.equals("features")?t("Search features...","Özellik ara..."):t("Profile name...","Profil adı..."),iw-12),l.x+5,l.top+19,0xFF82919E);
            if(s.input!=null)RuntimeHooks.callQuiet(s.input,new String[]{"render","method_25394","extractRenderState"},graphics,mx,my,delta);
            if(s.mode.equals("features"))paintCards(s,p,graphics,font);
        }
        for(Control c:s.controls){boolean hover=mx>=c.x&&mx<c.x+c.w&&my>=c.y&&my<c.y+c.h,focus=Boolean.TRUE.equals(RuntimeHooks.callQuiet(c.widget.get(),new String[]{"isFocused","method_25370"}));int bg=c.selected?0xFF574D39:hover||focus?0xFF354252:0xC0252D38;
            p.fill(graphics,c.x,c.y,c.x+c.w,c.y+c.h,bg);if(c.selected)p.fill(graphics,c.x,c.y,c.x+2,c.y+c.h,0xFFCDB17D);if(focus)RuntimeHud.outline(p,graphics,c.x,c.y,c.w,c.h,0xFFE2C992);
            String label=p.fit(font,c.label,c.w-8);boolean card=c.h==48;
            p.text(graphics,font,label,c.x+5,c.y+(card?9:Math.max(1,(c.h-8)/2)),s.busy?0xFF89939E:0xFFE9EDF2);
            if(card){String id=s.visible.get(cardIndex(s,c));String hint=s.bindings?t("Click to rebind","Tuş atamak için seç"):flag(id)?RuntimeBindings.label(id):id.equals("crosshair")?t("Customize in Crosshair","Nişangâh sekmesinden düzenle"):t("Move & resize in HUD editor","HUD düzenleyicisinde yerleştir");p.text(graphics,font,p.fit(font,hint,c.w-10),c.x+5,c.y+30,0xFF9CAAB9);}
        }
        p.text(graphics,font,(s.page+1)+" / "+s.totalPages,l.x+68,l.footer+6,0xFF93A0AE);
        if(!s.message.isEmpty()){
            p.fill(graphics,l.left,l.top+l.height,l.left+l.width,Math.min(h,l.top+l.height+12),0xEE111720);
            p.text(graphics,font,p.fit(font,s.message,l.width-10),l.left+5,Math.min(h-9,l.top+l.height+2),0xFFFFD89D);
        }
        return true;
    }
    private static int cardIndex(State s,Control c){return ((c.y-s.layout.gridTop)/54)*s.layout.columns+(c.x-s.layout.x)/(s.layout.cardWidth+8);}
    private static void paintCards(State s,RuntimeUi.Painter p,Object g,Object font)throws Exception{
        if(s.visible.isEmpty())p.text(g,font,t("No matching features","Eşleşen özellik yok"),s.layout.x+8,s.layout.gridTop+16,0xFF9CAAB9);
    }
    private static void paintCrosshair(State s,RuntimeUi.Painter p,Object g,Object font)throws Exception{
        WorkbenchLayout l=s.layout;CrosshairSettings c=RuntimeProfiles.crosshair();p.text(g,font,t("CROSSHAIR STUDIO","NİŞANGÂH STÜDYOSU"),l.x,l.top+20,0xFFE9EDF2);
        boolean wide=l.content>=300;int formWidth=wide?(l.content-16)/2:l.content,previewX=wide?l.x+formWidth+12:l.x,previewY=l.gridTop,previewW=wide?l.content-formWidth-12:l.content,previewH=wide?l.gridBottom-l.gridTop:Math.min(64,(l.gridBottom-l.gridTop)/3);
        p.fill(g,previewX,previewY,previewX+previewW,previewY+previewH,0xFF101820);
        int cx=previewX+previewW/2,cy=previewY+previewH/2;p.fill(g,cx,previewY,cx+1,previewY+previewH,0x3046505B);p.fill(g,previewX,cy,previewX+previewW,cy+1,0x3046505B);
        int extent=2;for(int[] rect:c.rectangles(true))extent=Math.max(extent,Math.max(Math.abs(rect[0])+rect[2],Math.abs(rect[1])+rect[3])+2);
        int zoom=Math.max(1,Math.min(4,Math.min(previewW,Math.max(12,previewH-20))/(extent*2)));
        p.text(g,font,t("PREVIEW ","ÖNİZLEME ")+zoom+"x",previewX+5,previewY+5,0xFF7D8E9E);
        RuntimeCrosshair.draw(p,g,c,cx,cy+4,c.dynamic&&(System.nanoTime()/1_000_000_000L)%2==0,zoom);
        int rows=formRows(l),start=l.gridTop+(wide?0:previewH+8);
        for(int i=0;i<rows&&s.page*rows+i<13;i++){int setting=s.page*rows+i;if(setting>=6)p.text(g,font,p.fit(font,settingLabel(setting,c),formWidth-52),l.x+2,start+i*25+7,0xFFCDD6E2);}
    }
}
