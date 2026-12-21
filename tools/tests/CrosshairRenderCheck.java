package dev.freebuff.runtime;

import java.lang.reflect.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Execute the injected Minecraft entry points, including failure paths that must retain vanilla. */
public final class CrosshairRenderCheck implements Opcodes {
 static int checks;
 static void require(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
 public static final class View {boolean first=true;public boolean isFirstPerson(){return first;}}
 public static final class Options {public boolean hudHidden;final View view=new View();public View getPerspective(){return view;}}
 public static final class Player {boolean spectator,sprinting;public boolean isSpectator(){return spectator;}public boolean isSprinting(){return sprinting;}}
 public static final class Window {public int getScaledWidth(){return 800;}public int getScaledHeight(){return 600;}}
 public static final class ModernHud {boolean hidden;public boolean isHidden(){return hidden;}}
 public static final class Gui {public final ModernHud hud=new ModernHud();}
 public static final class Client {public Object currentScreen,font=new Object();public final Gui gui=new Gui();public Window getWindow(){return new Window();}}
 public static class Graphics {
  final List<int[]> fills=new ArrayList<>();
  public int guiWidth(){return 320;}public int guiHeight(){return 180;}
  public void fill(int x,int y,int r,int b,int color){fills.add(new int[]{x,y,r,b,color});}
  public void drawText(Object font,String value,int x,int y,int color,boolean shadow){throw new IllegalStateException("injected HUD text failure");}
 }
 public static final class BrokenGraphics extends Graphics {public void fill(int x,int y,int r,int b,int color){throw new IllegalStateException("injected fill failure");}}
 public static final class FillOnlyGraphics {int count;public void fill(int x,int y,int r,int b,int color){require(x>=330&&x<=470&&y>=230&&y<=370,"Window dimensions used by fill-only adapter");count++;}}
 static final class Loader extends ClassLoader {Loader(){super(CrosshairRenderCheck.class.getClassLoader());}Class<?> define(byte[] b){return defineClass(null,b,0,b.length);}}
 static void field(Class<?> type,String name,Object value)throws Exception{Field f=type.getDeclaredField(name);f.setAccessible(true);f.set(null,value);}
 static Class<?> fixture(String simple,String name)throws Exception{
  ClassNode n=new ClassNode();n.version=V1_8;n.access=ACC_PUBLIC;n.name="crosshairfixture/"+simple;n.superName="java/lang/Object";n.fields.add(new FieldNode(ACC_PUBLIC|ACC_STATIC,"vanilla","I",null,null));
  MethodNode init=new MethodNode(ACC_PUBLIC,"<init>","()V",null,null);init.instructions.add(new VarInsnNode(ALOAD,0));init.instructions.add(new MethodInsnNode(INVOKESPECIAL,"java/lang/Object","<init>","()V",false));init.instructions.add(new InsnNode(RETURN));n.methods.add(init);
  MethodNode m=new MethodNode(ACC_PUBLIC,name,"(Ljava/lang/Object;F)V",null,null);m.maxLocals=3;m.instructions.add(new FieldInsnNode(GETSTATIC,n.name,"vanilla","I"));m.instructions.add(new InsnNode(ICONST_1));m.instructions.add(new InsnNode(IADD));m.instructions.add(new FieldInsnNode(PUTSTATIC,n.name,"vanilla","I"));m.instructions.add(new InsnNode(RETURN));n.methods.add(m);
  new RuntimePlugin().postApply(n.name,n,"fixture",null);ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);n.accept(w);return new Loader().define(w.toByteArray());
 }
 static int invoke(Class<?> type,String name,Object graphics)throws Exception{type.getField("vanilla").setInt(null,0);type.getMethod(name,Object.class,float.class).invoke(type.getConstructor().newInstance(),graphics,0F);return type.getField("vanilla").getInt(null);}
 public static void main(String[] args)throws Exception{
  Client client=new Client();Options options=new Options();Player player=new Player();RuntimeHooks.client=client;RuntimeHooks.options=options;RuntimeHooks.player=player;RuntimeHooks.legacy=false;
  CrosshairSettings settings=new CrosshairSettings();settings.enabled=true;settings.color=0xFF00FF;settings.opacity=1;settings.outline=false;settings.dot=false;field(RuntimeProfiles.class,"crosshair",settings);
  HudLayout layout=new HudLayout();for(HudLayout.Element e:layout.elements.values())e.enabled=false;layout.elements.get("fps").enabled=true;field(RuntimeHud.class,"layout",layout);
  String[][] aliases={{"Hud","extractCrosshair"},{"InGameHud","renderCrosshair"},{"class_329","method_1736"}};
  for(String[] alias:aliases){
   Class<?> type=fixture(alias[0],alias[1]);
   for(String shape:CrosshairSettings.SHAPES){settings.shape=shape;Graphics g=new Graphics();require(invoke(type,alias[1],g)==0,"Suppress vanilla after successful "+shape+" / "+alias[0]);require(!g.fills.isEmpty(),"Crosshair actually drawn in its own injected entry point");for(int[] rect:g.fills)require(rect[0]>90&&rect[2]<230&&rect[1]>20&&rect[3]<160&&rect[4]==0xFFFF00FF,"Geometry uses graphics dimensions and configured color");}
   settings.enabled=false;require(invoke(type,alias[1],new Graphics())==1,"Disabled crosshair preserves vanilla");settings.enabled=true;
   options.view.first=false;require(invoke(type,alias[1],new Graphics())==1,"Third-person preserves vanilla path");options.view.first=true;
   options.hudHidden=true;require(invoke(type,alias[1],new Graphics())==1,"Hidden HUD does not draw custom crosshair");options.hudHidden=false;
   client.gui.hud.hidden=true;require(invoke(type,alias[1],new Graphics())==1,"26.3 HUD-owned hidden state respected");Graphics hiddenHud=new Graphics();RuntimeHud.paint(hiddenHud);require(hiddenHud.fills.isEmpty(),"26.3 F1 also hides custom HUD widgets");client.gui.hud.hidden=false;
   client.currentScreen=new Object();require(invoke(type,alias[1],new Graphics())==1,"Menu preview does not enable gameplay drawing");client.currentScreen=null;
   player.spectator=true;require(invoke(type,alias[1],new Graphics())==1,"Spectator rules stay with vanilla");player.spectator=false;
   require(invoke(type,alias[1],new Object())==1,"Missing fill adapter preserves vanilla");require(invoke(type,alias[1],null)==1,"Missing graphics preserves vanilla");require(invoke(type,alias[1],new BrokenGraphics())==1,"Failed custom draw preserves vanilla");
   Graphics brokenHud=new Graphics();RuntimeHud.paint(brokenHud);brokenHud.fills.clear();require(invoke(type,alias[1],brokenHud)==0&&!brokenHud.fills.isEmpty(),"HUD text exception cannot blank the independent crosshair");
  }
  FillOnlyGraphics fills=new FillOnlyGraphics();client.font=null;require(RuntimeCrosshair.render(fills)&&fills.count>0,"Crosshair does not depend on font or text renderer");
  RuntimeHooks.legacy=true;require(!RuntimeCrosshair.render(new Graphics()),"Legacy compatibility retained");RuntimeHooks.legacy=false;
  System.out.println("PASS: "+checks+" injected crosshair draw, mapping, geometry, visibility and vanilla-fallback checks");
 }
}
