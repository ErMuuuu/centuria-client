package dev.freebuff.runtime;

import java.lang.ref.WeakReference;
import java.util.*;

/** Rendering-only skin for native settings: values, events, tooltips and navigation stay native. */
public final class RuntimeSettingsTheme {
 private static boolean active;
 private static WeakReference<Object> previous=new WeakReference<Object>(null);
 private RuntimeSettingsTheme(){}
 public static boolean isSettings(Object screen){return isSettings(screen,0);}
 public static boolean isThemedMenu(Object screen){return isSettings(screen,0);}
 public static void frame(Object screen,Object graphics){begin(screen);if(active)background(screen,graphics);}
 private static boolean isSettings(Object screen,int depth){
  if(screen==null||depth>4)return false;
  for(Class<?> c=screen.getClass();c!=null;c=c.getSuperclass()){
   String name=c.getName(),s=c.getSimpleName();
   if(name.contains(".screens.options.")||name.contains(".screen.option.")||name.contains(".reeses_sodium_options.client.gui.")||name.contains(".sodium.client.gui.VideoSettingsScreen")||name.contains(".modmenu.gui.")||name.contains(".screens.reporting."))return true;
   if(Arrays.asList("OptionsScreen","class_429","class_433","OptionsSubScreen","PackSelectionScreen","PackScreen","LanguageOptionsScreen","VideoOptionsScreen","PauseScreen","GameMenuScreen","StatsScreen","StatisticsScreen","SocialInteractionsScreen","FriendsOverlayScreen","FriendsListConfirmScreen").contains(s)||s.endsWith("AdvancementsScreen"))return true;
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
 /** Keep native layout/title ownership: resize/repositionElements must remain authoritative. */
 public static boolean background(Object screen,Object graphics){
  begin(screen);if(!active||graphics==null)return false;
  String name=screen.getClass().getSimpleName();if(name.equals("PauseScreen")||name.equals("GameMenuScreen")||name.equals("class_433")||screen.getClass().getName().startsWith("dev.freebuff.runtime.generated."))return false;
  try{
   RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(!p.valid())return false;
   int w=number(RuntimeHooks.get(screen,"width","field_22789")),h=number(RuntimeHooks.get(screen,"height","field_22790"));
   p.fill(graphics,0,0,w,h,0xA0000000);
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
   int color=!enabled?0x50000000:hover||focus?0xB024282E:0x80000000;
   p.fill(graphics,x+2,y,x+w-2,y+h,color);p.fill(graphics,x,y+2,x+2,y+h-2,color);p.fill(graphics,x+w-2,y+2,x+w,y+h-2,color);
   p.fill(graphics,x+2,y,x+w-2,y+1,focus?0xFFFFFFFF:hover?0x80FFFFFF:0x30FFFFFF);
   if(focus){p.fill(graphics,x,y+2,x+1,y+h-2,0xFFFFFFFF);p.fill(graphics,x+w-1,y+2,x+w,y+h-2,0xFFFFFFFF);p.fill(graphics,x+2,y+h-1,x+w-2,y+h,0xFFFFFFFF);}return true;
  }catch(Throwable ex){RuntimeHooks.warn("settings-button",ex);return false;}
 }
 /** Entire legacy-style button draw; keeps the native event, narration and tooltip pipeline. */
 public static boolean control(Object widget,Object graphics){
  if(!active)return false;
  try{
   RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(!p.valid())return false;
   Object font=RuntimeHooks.get(RuntimeHooks.client,"font","textRenderer","field_1772");
   boolean lock=kind(widget,"LockButtonWidget","LockIconButton","class_347");
   if(!lock&&font==null)return false;
   if(!button(widget,graphics))return false;
   int x=number(RuntimeHooks.get(widget,"x","field_22760")),y=number(RuntimeHooks.get(widget,"y","field_22761")),w=number(RuntimeHooks.get(widget,"width","field_22758")),h=number(RuntimeHooks.get(widget,"height","field_22759"));
   int color=Boolean.FALSE.equals(RuntimeHooks.get(widget,"active","field_22763"))?0xFF858B93:0xFFF4F5F7;
   if(lock){
    boolean locked=Boolean.TRUE.equals(RuntimeHooks.callQuiet(widget,new String[]{"isLocked","method_1896"}));int cx=x+w/2,cy=y+h/2;
    p.fill(graphics,cx-4,cy,cx+4,cy+6,color);p.fill(graphics,cx-3,cy-5,cx+3,cy-4,color);p.fill(graphics,cx-3,cy-4,cx-2,cy,color);
    p.fill(graphics,locked?cx+2:cx+4,cy-4,locked?cx+3:cx+5,locked?cy:cy-1,color);p.fill(graphics,cx,cy+2,cx+1,cy+4,0xFF171A1F);
   }else{
    try{RuntimeHooks.call(widget,new String[]{"drawMessage","renderString","method_48589"},graphics,font,color);}
    catch(NoSuchMethodException shifted){String label=p.fit(font,caption(widget),w-12);p.text(graphics,font,label,x+(w-p.width(font,label))/2,y+Math.max(2,(h-8)/2),color);}
   }
   return true;
  }catch(Throwable unavailable){RuntimeHooks.warn("settings-control",unavailable);return false;}
 }
 public static boolean slider(Object widget,Object graphics){
  if(!active)return false;
  try{if(!button(widget,graphics))return false;RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());
   int x=number(RuntimeHooks.get(widget,"x")),y=number(RuntimeHooks.get(widget,"y")),w=number(RuntimeHooks.get(widget,"width")),h=number(RuntimeHooks.get(widget,"height"));double value=((Number)RuntimeHooks.get(widget,"value")).doubleValue();int knob=x+3+(int)(Math.max(0,Math.min(1,value))*(w-8));
   p.fill(graphics,x+3,y+h-4,x+w-3,y+h-2,0x70000000);p.fill(graphics,x+3,y+h-4,knob+2,y+h-2,0xFFAFB6BF);p.fill(graphics,knob,y+h-6,knob+3,y+h-1,0xFFF4F5F7);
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
