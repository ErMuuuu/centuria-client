package dev.freebuff.runtime;
import java.awt.image.BufferedImage;
import java.util.*;

/** Symbolic HUD bounds/opacity and visible white logo across source image dimensions. */
public final class HudArtworkCheck {
 static int checks;
 static void require(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 public static final class Font{public int width(String s){return s.length()*5;}}
 public static final class Graphics{
  int w,h,fills,white,colored,texts,peak;List<String> words=new ArrayList<String>();
  public void fill(int x,int y,int r,int b,int color){require(x>=0&&y>=0&&r<=w&&b<=h&&r>=x&&b>=y,"HUD artwork stays in bounds");if((color>>>24)>0){fills++;if((color&0xFFFFFF)==0xFFFFFF)white++;else colored++;peak=Math.max(peak,color>>>24);}}
  public void drawText(Object font,String text,int x,int y,int color,boolean shadow){require(x>=0&&y>=0&&x+((Font)font).width(text)<=w&&y+8<=h,"Text stays in HUD bounds");texts++;words.add(text);peak=Math.max(peak,color>>>24);}
 }
 static Graphics graphics(int w,int h){Graphics g=new Graphics();g.w=w;g.h=h;return g;}
 public static void main(String[] args)throws Exception{
  Font font=new Font();
  for(String id:HudLayout.IDS)if(!id.equals("keys")&&!id.equals("armor")&&!id.equals("effects")){
   Graphics g=graphics(HudLayout.baseWidth(id),HudLayout.baseHeight(id));RuntimeUi.Painter p=new RuntimeUi.Painter(Graphics.class);HudLayout.Element e=new HudLayout.Element(0,0);HudVisuals.metric(p,g,font,id,e,0,0,.5,"Example value that must fit", "Second value");require(g.fills>0&&g.colored>0&&g.texts>0,"Every HUD has real semantic artwork and data");require(g.peak<=128,"Opacity applies to symbols and surfaces");
   Graphics transparent=graphics(g.w,g.h);e.background=false;HudVisuals.metric(p,transparent,font,id,e,0,0,0,"0");require(transparent.fills==0&&transparent.peak==0,"Zero opacity leaves no visible glyph or surface");
  }
  RuntimeUi.Painter p=new RuntimeUi.Painter(Graphics.class);HudLayout.Element e=new HudLayout.Element(0,0);
  RuntimeHudMetrics.effectRows.clear();for(int i=0;i<5;i++)RuntimeHudMetrics.effectRows.add(new RuntimeHudMetrics.EffectRow("Long potion effect name",i+":45",i%2==0?"speed":"heart"));Graphics effects=graphics(128,76);HudVisuals.effects(p,effects,font,e,0,0,1);require(effects.texts==10,"Five effect rows have separate names and times");require(effects.words.contains("4:45"),"Countdown kept visible when the name is clipped");RuntimeHudMetrics.effectRows.clear();
  Map<String,String> symbols=Map.of("speed","speed","strength","strength","regeneration","heart","fire_resistance","fire","resistance","armor","night_vision","nightvision","water_breathing","water","jump_boost","jump","haste","item");for(var row:symbols.entrySet())require(RuntimeHudMetrics.effectIcon("effect.minecraft."+row.getKey()).equals(row.getValue()),"Effect icon matches semantic type");require(RuntimeHudMetrics.effectIcon("modded.effect").equals("effects"),"Unknown effects keep a potion icon");
  for(int size:new int[]{18,44,60,88}){Graphics logo=graphics(size,size);PauseArtwork.logo(p,logo,0,0,size);require(logo.white>10&&logo.colored==0,"Client artwork is visible and pure white");}
  for(int size:new int[]{64,128,512,1024}){BufferedImage image=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);for(int y=size/3;y<2*size/3;y++)for(int x=size/3;x<2*size/3;x++)image.setRGB(x,y,0xFFFFC070);int[][] spans=PauseArtwork.rasterize(image);require(spans.length>20,"Logo sampling adapts to image dimensions");for(int[] span:spans)require(span[0]>=0&&span[2]<=88&&span[0]<span[2]&&span[1]>=0&&span[1]<88,"Logo raster bounds");}
  System.out.println("PASS: "+checks+" semantic HUD glyph/opacity/text bounds, effect timers and white pause artwork checks");
 }
}
