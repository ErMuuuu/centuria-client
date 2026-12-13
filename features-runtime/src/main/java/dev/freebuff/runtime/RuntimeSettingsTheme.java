package dev.freebuff.runtime;

import java.lang.ref.WeakReference;
import java.util.*;

/** Rendering-only skin for native settings: values, events, tooltips and navigation stay native. */
public final class RuntimeSettingsTheme {
 private static boolean active;
 private static WeakReference<Object> previous=new WeakReference<Object>(null);
 private static final Map<Object,MainState> main=new WeakHashMap<Object,MainState>();
 private static final class MainState{int w,h,count;WeakReference<Object> first;SettingsMenuLayout layout;}
 private RuntimeSettingsTheme(){}
 public static boolean isSettings(Object screen){return isSettings(screen,0);}
 public static boolean isThemedMenu(Object screen){return isSettings(screen,0);}
 public static void frame(Object screen,Object graphics){begin(screen);if(active)background(screen,graphics);}
 private static boolean isSettings(Object screen,int depth){
  if(screen==null||depth>4)return false;
  for(Class<?> c=screen.getClass();c!=null;c=c.getSuperclass()){
   String name=c.getName(),s=c.getSimpleName();
   if(name.contains(".screens.options.")||name.contains(".screen.option.")||name.contains(".reeses_sodium_options.client.gui.")||name.contains(".sodium.client.gui.VideoSettingsScreen")||name.contains(".modmenu.gui.")||name.contains(".screens.reporting."))return true;
   if(Arrays.asList("OptionsScreen","OptionsSubScreen","PackSelectionScreen","PackScreen","LanguageOptionsScreen","VideoOptionsScreen","PauseScreen","GameMenuScreen","StatsScreen","StatisticsScreen","SocialInteractionsScreen","FriendsOverlayScreen","FriendsListConfirmScreen").contains(s)||s.endsWith("AdvancementsScreen"))return true;
  }
  Object parent=RuntimeHooks.get(screen,"lastScreen","parent","prevScreen","parentScreen","previousScreen","centuriaParent","field_21335");
  return parent!=screen&&isSettings(parent,depth+1);
 }
 public static void begin(Object screen){
  boolean next=isSettings(screen);
  // Confirmation screens opened from settings retain the same visual context.
  if(!next&&screen!=null&&active&&previous.get()!=screen&&screen.getClass().getSimpleName().contains("Confirm"))next=true;
  if(screen==previous.get()&&active&&screen!=null&&screen.getClass().getSimpleName().contains("Confirm"))next=true;
  active=next;previous=new WeakReference<Object>(screen);
 }
 private static int number(Object value){return value instanceof Number?((Number)value).intValue():0;}
 static String caption(Object widget){Object message=RuntimeHooks.callQuiet(widget,new String[]{"getMessage","method_25369"});Object value=RuntimeHooks.callQuiet(message,new String[]{"getString","asString","method_10851"});return value instanceof String?(String)value:"";}
 private static boolean kind(Object object,String... names){for(Class<?> c=object.getClass();c!=null;c=c.getSuperclass())for(String n:names)if(c.getSimpleName().equals(n))return true;return false;}
 private static MainState arrange(Object screen,int w,int h)throws Exception{
  Object raw=RuntimeHooks.callQuiet(screen,new String[]{"children","method_25396"});if(!(raw instanceof List))return null;
  List<Object> controls=new ArrayList<Object>();List<Object> titles=new ArrayList<Object>();Object done=null;
  for(Object child:(List<?>)raw){
   if(kind(child,"AbstractButton","AbstractSliderButton","ButtonWidget","SliderWidget")){
    String label=caption(child);if(label.equals("Done")||label.equals("Bitti"))done=child;else controls.add(child);
   }else if(kind(child,"StringWidget"))titles.add(child);
  }
  if(done==null||controls.isEmpty())return null;
  Object first=controls.get(0);int count=controls.size()+1;MainState saved=main.get(screen);
  if(saved!=null&&saved.w==w&&saved.h==h&&saved.count==count&&saved.first.get()==first)return saved;
  Collections.sort(controls,new Comparator<Object>(){public int compare(Object a,Object b){int y=Integer.compare(number(RuntimeHooks.get(a,"y","field_22761")),number(RuntimeHooks.get(b,"y","field_22761")));return y!=0?y:Integer.compare(number(RuntimeHooks.get(a,"x","field_22760")),number(RuntimeHooks.get(b,"x","field_22760")));}});
  controls.add(done);SettingsMenuLayout l=new SettingsMenuLayout(w,h,count);
  // Resolve all fields before writing geometry.
  for(Object widget:controls)for(String name:new String[]{"x","y","width","height"})RuntimeHooks.field(widget,name);
  for(int i=0;i<count;i++){Object widget=controls.get(i);RuntimeHooks.field(widget,"x").setInt(widget,l.x(i));RuntimeHooks.field(widget,"y").setInt(widget,l.y(i));RuntimeHooks.field(widget,"width").setInt(widget,l.buttonWidth(i));RuntimeHooks.field(widget,"height").setInt(widget,l.buttonHeight);}
  for(Object title:titles)RuntimeHooks.field(title,"visible").setBoolean(title,false);
  MainState state=new MainState();state.w=w;state.h=h;state.count=count;state.first=new WeakReference<Object>(first);state.layout=l;main.put(screen,state);return state;
 }
 public static boolean background(Object screen,Object graphics){
  begin(screen);if(!active||graphics==null)return false;
  String name=screen.getClass().getSimpleName();if(name.equals("PauseScreen")||name.equals("GameMenuScreen")||screen.getClass().getName().startsWith("dev.freebuff.runtime.generated."))return false;
  try{
   RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(!p.valid())return false;
   int w=number(RuntimeHooks.get(screen,"width","field_22789")),h=number(RuntimeHooks.get(screen,"height","field_22790"));Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");if(font==null)return false;
   p.fill(graphics,0,0,w,h,0xF212171E);
   MainState state=screen.getClass().getSimpleName().equals("OptionsScreen")?arrange(screen,w,h):null;
   if(state!=null){SettingsMenuLayout l=state.layout;p.fill(graphics,l.left+3,l.top+4,l.left+l.width+3,l.top+l.height+4,0x70000000);p.fill(graphics,l.left,l.top,l.left+l.width,l.top+l.height,0xFF191F27);p.fill(graphics,l.left,l.top,l.left+l.width,l.top+2,0xFFC3A878);p.text(graphics,font,"CENTURIA",l.left+14,l.top+12,0xFFC3A878);p.text(graphics,font,RuntimeUi.tr()?"Oyun ayarları":"Game settings",l.left+14,l.top+27,0xFFF3F5F8);if(l.header>=60)p.text(graphics,font,p.fit(font,RuntimeUi.tr()?"Görünüm, ses ve kontroller — hepsi senin elinde.":"Your visuals, sound and controls.",l.width-28),l.left+14,l.top+43,0xFF99A8BA);p.text(graphics,font,RuntimeUi.tr()?"Esc · Geri":"Esc · Back",l.left+14,l.top+l.height-l.footer+9,0xFF99A8BA);}
   else{p.fill(graphics,6,0,w-6,2,0xFFC3A878);p.fill(graphics,0,h-36,w,h,0xFF191F27);p.fill(graphics,6,h-37,w-6,h-36,0xFF495142);p.text(graphics,font,"C",8,10,0xFFC3A878);}
   if(name.contains("Confirm")){Object layout=RuntimeHooks.get(screen,"layout");if(layout!=null){int x=number(RuntimeHooks.callQuiet(layout,new String[]{"getX"}))-18,y=number(RuntimeHooks.callQuiet(layout,new String[]{"getY"}))-18,pw=number(RuntimeHooks.callQuiet(layout,new String[]{"getWidth"}))+37,ph=number(RuntimeHooks.callQuiet(layout,new String[]{"getHeight"}))+36;if(pw>40&&ph>40){p.fill(graphics,x+3,y+4,x+pw+3,y+ph+4,0x70000000);p.fill(graphics,x,y,x+pw,y+ph,0xFF191F27);border(p,graphics,x,y,pw,ph,0xFFC3A878);}}}
   return true;
  }catch(Throwable ex){RuntimeHooks.warn("settings-background",ex);return false;}
 }
 public static boolean advancementFrame(Object graphics,int left,int top,int right,int bottom){
  if(!active)return false;
  try{RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(!p.valid())return false;
   p.fill(graphics,left,top,right,top+22,0xFF191F27);p.fill(graphics,left,top+22,left+6,bottom,0xFF191F27);p.fill(graphics,right-6,top+22,right,bottom,0xFF191F27);p.fill(graphics,left,bottom-6,right,bottom,0xFF191F27);border(p,graphics,left,top,right-left,bottom-top,0xFFC3A878);return true;
  }catch(Throwable e){RuntimeHooks.warn("advancements-frame",e);return false;}
 }
 public static void fixedAdvancementFrame(Object screen,Object graphics){int x=number(RuntimeHooks.get(screen,"leftPos")),y=number(RuntimeHooks.get(screen,"topPos"));advancementFrame(graphics,x,y,x+252,y+140);}
 public static boolean button(Object widget,Object graphics){
  if(!active)return false;
  try{RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(!p.valid())return false;
   int x=number(RuntimeHooks.get(widget,"x","field_22760")),y=number(RuntimeHooks.get(widget,"y","field_22761")),w=number(RuntimeHooks.get(widget,"width","field_22758")),h=number(RuntimeHooks.get(widget,"height","field_22759"));
   boolean enabled=!Boolean.FALSE.equals(RuntimeHooks.get(widget,"active","field_22763")),hover=Boolean.TRUE.equals(RuntimeHooks.get(widget,"isHovered","field_22762")),focus=Boolean.TRUE.equals(RuntimeHooks.callQuiet(widget,new String[]{"isFocused","method_25370"}));
   p.fill(graphics,x,y,x+w,y+h,!enabled?0xFF202731:hover||focus?0xFF3B4756:0xFF293340);border(p,graphics,x,y,w,h,hover||focus?0xFFC3A878:0xFF43505F);return true;
  }catch(Throwable ex){RuntimeHooks.warn("settings-button",ex);return false;}
 }
 public static boolean slider(Object widget,Object graphics){
  if(!active)return false;
  try{if(!button(widget,graphics))return false;RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());
   int x=number(RuntimeHooks.get(widget,"x")),y=number(RuntimeHooks.get(widget,"y")),w=number(RuntimeHooks.get(widget,"width")),h=number(RuntimeHooks.get(widget,"height"));double value=((Number)RuntimeHooks.get(widget,"value")).doubleValue();int knob=x+3+(int)(Math.max(0,Math.min(1,value))*(w-8));
   p.fill(graphics,x+3,y+h-4,x+w-3,y+h-2,0xFF12171E);p.fill(graphics,x+3,y+h-4,knob+2,y+h-2,0xFFC3A878);p.fill(graphics,knob,y+h-6,knob+3,y+h-1,0xFFE8CEA0);
   Object effects=RuntimeHooks.type("net.minecraft.client.gui.GuiGraphicsExtractor$HoveredTextEffects");Object none=RuntimeHooks.get(effects,"NONE");
   Object collector=none==null?null:RuntimeHooks.callQuiet(graphics,new String[]{"textRendererForWidget"},widget,none);
   if(collector!=null)RuntimeHooks.call(widget,new String[]{"extractScrollingStringOverContents"},collector,RuntimeHooks.call(widget,new String[]{"getMessage"}),2);
   else{Object font=RuntimeHooks.get(RuntimeHooks.client,"font","textRenderer","field_1772");String text=p.fit(font,caption(widget),w-12);p.text(graphics,font,text,x+(w-p.width(font,text))/2,y+Math.max(2,(h-12)/2),Boolean.FALSE.equals(RuntimeHooks.get(widget,"active"))?0xFF99A3B1:0xFFE6ECF3);}
   RuntimeHooks.callQuiet(widget,new String[]{"handleCursor"},graphics);return true;
  }catch(Throwable ex){RuntimeHooks.warn("settings-slider",ex);return false;}
 }
 public static boolean list(Object widget,Object graphics,boolean separators){
  if(!active)return false;
  try{RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(!p.valid())return false;int x=number(RuntimeHooks.callQuiet(widget,new String[]{"getX"})),y=number(RuntimeHooks.callQuiet(widget,new String[]{"getY"})),w=number(RuntimeHooks.callQuiet(widget,new String[]{"getWidth"})),h=number(RuntimeHooks.callQuiet(widget,new String[]{"getHeight"}));if(separators){p.fill(graphics,x,y,x+w,y+1,0xFF495345);p.fill(graphics,x,y+h-1,x+w,y+h,0xFF495345);}else p.fill(graphics,x,y,x+w,y+h,0xF0181E26);return true;}catch(Throwable ex){RuntimeHooks.warn("settings-list",ex);return false;}
 }
 public static void edit(Object widget,Object graphics){if(!active)return;try{RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(!p.valid()||Boolean.FALSE.equals(RuntimeHooks.get(widget,"bordered")))return;border(p,graphics,number(RuntimeHooks.get(widget,"x")),number(RuntimeHooks.get(widget,"y")),number(RuntimeHooks.get(widget,"width")),number(RuntimeHooks.get(widget,"height")),Boolean.TRUE.equals(RuntimeHooks.callQuiet(widget,new String[]{"isFocused"}))?0xFFC3A878:0xFF526173);}catch(Throwable ex){RuntimeHooks.warn("settings-edit",ex);}}
 private static void border(RuntimeUi.Painter p,Object g,int x,int y,int w,int h,int color)throws Exception{p.fill(g,x,y,x+w,y+1,color);p.fill(g,x,y+h-1,x+w,y+h,color);p.fill(g,x,y,x+1,y+h,color);p.fill(g,x+w-1,y,x+w,y+h,color);}
 /** Optional Sodium/RSO drawing helpers share the palette without replacing their controls. */
 public static int modTextColor(int color){if(!active)return color;int rgb=color&0xFFFFFF,r=rgb>>16,g=(rgb>>8)&255,b=rgb&255;if(color==-7019309||color==-3342866||color==-8741218||r<g&&r<b&&Math.max(g,b)>90)return (color&0xFF000000)|0xC3A878;return color;}
 public static int modColor(int color){if(!active)return color;int rgb=color&0xFFFFFF,a=color&0xFF000000;if(color==-7019309||color==-3342866||color==-8741218||color==-2147418130)return a|0xC3A878;int r=rgb>>16,g=(rgb>>8)&255,b=rgb&255;if(r<g&&r<b&&Math.max(g,b)>90)return a|0xC3A878;if(r==g&&g==b&&r<180)return a|(r<32?0x191F27:0x293340);return color;}
}
