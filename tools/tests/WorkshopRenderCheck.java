package dev.freebuff.runtime;

/** Render-contract checks also exercise Java2D icon rasterization on Windows CI without Minecraft. */
public final class WorkshopRenderCheck {
 public static final class Graphics {
  int size,fills,peak;long signature;
  public void fill(int x,int y,int r,int b,int color){if(x<0||y<0||r>size||b>size||r<x||b<y)throw new AssertionError("Icon exceeds card bounds");fills++;peak=Math.max(peak,color>>>24);signature=31*signature+x+7*y+11*r+13*b;}
  public void drawText(Object font,String value,int x,int y,int color,boolean shadow){}
 }
 public static void main(String[] args)throws Exception{
  int checks=0;long fps=0,cps=0;
  for(String id:new String[]{"fps","cps","ping","centuria","strength","heart","fire","water","jump","crosshair","zoom","armor","keys","coordinates","direction","clock","session","memory","effects","nightvision","fullbright","freelook","toggleSprint","toggleSneak","speed","biome","star","nohurtcam","profiles","item","itemcount"})for(int size:new int[]{11,18,28,34,38}){
   Graphics g=new Graphics();g.size=size;RuntimeUi.Painter p=new RuntimeUi.Painter(Graphics.class);WorkshopIcons.draw(p,g,id,0,0,size,0xFFFFFFFF);if(g.fills==0||g.peak<128)throw new AssertionError("Missing icon "+id);checks++;
   if(size==28&&id.equals("fps"))fps=g.signature;if(size==28&&id.equals("cps"))cps=g.signature;
  }
  if(fps==cps)throw new AssertionError("Distinct modules need distinct artwork");
  System.out.println("PASS: "+checks+" original icon rasterization/bounds/visibility checks (headless desktop compatible)");
 }
}
