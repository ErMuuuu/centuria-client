package dev.freebuff.runtime;

import java.awt.image.BufferedImage;
import java.util.*;

/** Textured orthographic 3D skin model, independent of Minecraft's changing texture/render APIs. */
final class SkinPreview {
 final int width,height;final int[] pixels;private final double[] depth;private final double yaw,pitch=.12,scale;
 private SkinPreview(int width,int height,double degrees){this.width=width;this.height=height;pixels=new int[width*height];depth=new double[pixels.length];Arrays.fill(depth,Double.POSITIVE_INFINITY);yaw=Math.toRadians(degrees);scale=Math.min(width/24.0,height/37.0);}
 static SkinPreview render(SkinImage skin,boolean slim,int width,int height,double degrees){
  SkinPreview p=new SkinPreview(Math.max(16,Math.min(128,width)),Math.max(32,Math.min(208,height)),degrees);
  p.box(skin.preview,-4,0,-4,8,8,8,0,0,0);p.box(skin.preview,-4,8,-2,8,12,4,16,16,0);
  int arm=slim?3:4;p.box(skin.preview,-4-arm,8,-2,arm,12,4,40,16,0);p.box(skin.preview,4,8,-2,arm,12,4,32,48,0);
  p.box(skin.preview,-4,20,-2,4,12,4,0,16,0);p.box(skin.preview,0,20,-2,4,12,4,16,48,0);
  p.box(skin.preview,-4,0,-4,8,8,8,32,0,.5);
  if(!skin.legacy){p.box(skin.preview,-4,8,-2,8,12,4,16,32,.25);p.box(skin.preview,-4-arm,8,-2,arm,12,4,40,32,.25);p.box(skin.preview,4,8,-2,arm,12,4,48,48,.25);p.box(skin.preview,-4,20,-2,4,12,4,0,32,.25);p.box(skin.preview,0,20,-2,4,12,4,0,48,.25);}return p;
 }
 private void box(BufferedImage skin,double x,double y,double z,int w,int h,int d,int u,int v,double inflate){
  double x0=x-inflate,x1=x+w+inflate,y0=y-inflate,y1=y+h+inflate,z0=z-inflate,z1=z+d+inflate;
  face(skin,u+d,v+d,w,h,new double[]{x0,y0,z0},new double[]{x1,y0,z0},new double[]{x0,y1,z0},1);
  face(skin,u+2*d+w,v+d,w,h,new double[]{x1,y0,z1},new double[]{x0,y0,z1},new double[]{x1,y1,z1},.8);
  face(skin,u,v+d,d,h,new double[]{x0,y0,z1},new double[]{x0,y0,z0},new double[]{x0,y1,z1},.78);
  face(skin,u+d+w,v+d,d,h,new double[]{x1,y0,z0},new double[]{x1,y0,z1},new double[]{x1,y1,z0},.85);
  face(skin,u+d,v,w,d,new double[]{x0,y0,z1},new double[]{x1,y0,z1},new double[]{x0,y0,z0},1);
  face(skin,u+d+w,v,w,d,new double[]{x0,y1,z0},new double[]{x1,y1,z0},new double[]{x0,y1,z1},.65);
 }
 private void face(BufferedImage skin,int u,int v,int w,int h,double[] origin,double[] right,double[] down,double shade){
  double[] a=new double[3],b=new double[3],c=new double[3],d=new double[3];
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){int rgb=skin.getRGB(u+x,v+y);if((rgb>>>24)<128)continue;int color=0xff000000|((int)(((rgb>>16)&255)*shade)<<16)|((int)(((rgb>>8)&255)*shade)<<8)|(int)((rgb&255)*shade);
   point(origin,right,down,x/(double)w,y/(double)h,a);point(origin,right,down,(x+1)/(double)w,y/(double)h,b);point(origin,right,down,x/(double)w,(y+1)/(double)h,c);point(origin,right,down,(x+1)/(double)w,(y+1)/(double)h,d);triangle(a,b,c,color);triangle(b,d,c,color);
  }
 }
 private void point(double[] a,double[] b,double[] c,double u,double v,double[] out){double x=a[0]+(b[0]-a[0])*u+(c[0]-a[0])*v,y=a[1]+(b[1]-a[1])*u+(c[1]-a[1])*v-16,z=a[2]+(b[2]-a[2])*u+(c[2]-a[2])*v;double rx=x*Math.cos(yaw)+z*Math.sin(yaw),rz=-x*Math.sin(yaw)+z*Math.cos(yaw);out[0]=width/2.0+rx*scale;out[1]=height/2.0+(y*Math.cos(pitch)-rz*Math.sin(pitch))*scale;out[2]=rz*Math.cos(pitch)+y*Math.sin(pitch);}
 private void triangle(double[] a,double[] b,double[] c,int color){
  double determinant=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1]);if(Math.abs(determinant)<.00001)return;
  int x0=Math.max(0,(int)Math.floor(Math.min(a[0],Math.min(b[0],c[0])))),x1=Math.min(width-1,(int)Math.ceil(Math.max(a[0],Math.max(b[0],c[0]))));int y0=Math.max(0,(int)Math.floor(Math.min(a[1],Math.min(b[1],c[1])))),y1=Math.min(height-1,(int)Math.ceil(Math.max(a[1],Math.max(b[1],c[1]))));
  for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){double p=((b[1]-c[1])*(x+.5-c[0])+(c[0]-b[0])*(y+.5-c[1]))/determinant,q=((c[1]-a[1])*(x+.5-c[0])+(a[0]-c[0])*(y+.5-c[1]))/determinant,r=1-p-q;if(p<-.00001||q<-.00001||r<-.00001)continue;double z=p*a[2]+q*b[2]+r*c[2];int i=y*width+x;if(z<depth[i]){depth[i]=z;pixels[i]=color;}}
 }
 void paint(RuntimeUi.Painter p,Object g,int x,int y)throws Exception{for(int row=0;row<height;row++){int col=0;while(col<width){int color=pixels[row*width+col],start=col++;while(col<width&&pixels[row*width+col]==color)col++;if((color>>>24)!=0)p.fill(g,x+start,y+row,x+col,y+row+1,color);}}}
}
