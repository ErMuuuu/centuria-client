package dev.freebuff.runtime;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;

/** Original line icons, rasterized and cached once; no borrowed client artwork or texture API. */
final class WorkshopIcons {
    private static final Map<String,int[][]> CACHE=new HashMap<String,int[][]>();
    static void draw(RuntimeUi.Painter p,Object g,String id,int x,int y,int size,int color)throws Exception{
        String key=id+":"+size;int[][] spans=CACHE.get(key);if(spans==null){spans=render(id,size);CACHE.put(key,spans);}
        for(int[] span:spans)p.fill(g,x+span[0],y+span[1],x+span[2],y+span[1]+1,RuntimeHud.alpha(color,span[3]/255D));
    }
    private static void path(Graphics2D g,double... xy){Path2D p=new Path2D.Double();p.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);g.draw(p);}
    private static void circle(Graphics2D g,double x,double y,double w){g.draw(new Ellipse2D.Double(x,y,w,w));}
    private static int[][] render(String id,int size){
        BufferedImage image=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.scale(size/32D,size/32D);g.setColor(Color.WHITE);g.setStroke(new BasicStroke(2.1F,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        if(id.equals("fps")){g.draw(new Arc2D.Double(3,5,26,26,15,150,Arc2D.OPEN));path(g,16,20,24,11);circle(g,14,18,4);for(int n=0;n<5;n++){double a=Math.PI*(.15+n*.175);path(g,16+Math.cos(a)*10,20-Math.sin(a)*10,16+Math.cos(a)*13,20-Math.sin(a)*13);}}
        else if(id.equals("cps")){g.draw(new RoundRectangle2D.Double(8,3,16,26,12,12));path(g,16,4,16,14);path(g,9,14,23,14);}
        else if(id.equals("ping")){for(int n=0;n<4;n++)g.draw(new RoundRectangle2D.Double(3+n*7,23-n*6,4,6+n*6,1,1));}
        else if(id.equals("item")){path(g,5,27,23,6);path(g,9,6,17,3,25,7,29,14);path(g,17,3,22,9,25,7);}
        else if(id.equals("itemcount")){g.draw(new RoundRectangle2D.Double(5,9,22,19,3,3));path(g,11,9,11,4,21,4,21,9);path(g,5,16,27,16);path(g,14,15,18,15,18,20,14,20,14,15);}
        else if(id.equals("strength")){path(g,6,27,12,21);path(g,6,18,15,27);path(g,10,20,23,4,28,4,28,9,14,23);}
        else if(id.equals("heart")){Path2D heart=new Path2D.Double();heart.moveTo(16,28);heart.curveTo(-6,14,6,-1,16,10);heart.curveTo(26,-1,38,14,16,28);g.draw(heart);}
        else if(id.equals("fire")){Path2D flame=new Path2D.Double();flame.moveTo(15,2);flame.curveTo(19,12,30,13,27,23);flame.curveTo(22,36,0,28,6,16);flame.lineTo(11,20);flame.curveTo(7,12,15,9,15,2);g.draw(flame);path(g,16,17,12,25,18,28,21,24,16,17);}
        else if(id.equals("water")){circle(g,5,12,13);circle(g,18,3,8);circle(g,20,22,7);}
        else if(id.equals("jump")){path(g,16,28,16,5);path(g,6,15,16,5,26,15);path(g,6,29,26,29);}
        else if(id.equals("centuria")){
            g.draw(new Arc2D.Double(4,5,24,24,45,285,Arc2D.OPEN));path(g,16,2,11,19,16,16,21,19,16,2);path(g,16,16,16,30);
            for(int n=0;n<3;n++){path(g,5+n*3,25+n,3+n*3,20+n);path(g,27-n*3,25+n,29-n*3,20+n);}
        }
        else if(id.equals("crosshair")){circle(g,7,7,18);path(g,16,2,16,10);path(g,16,22,16,30);path(g,2,16,10,16);path(g,22,16,30,16);g.fill(new Ellipse2D.Double(14,14,4,4));}
        else if(id.equals("zoom")){circle(g,4,3,18);path(g,19,19,28,28);path(g,9,12,17,12);path(g,13,8,13,16);}
        else if(id.equals("armor")){path(g,16,3,27,7,26,17,23,23,16,29,9,23,6,17,5,7,16,3);path(g,12,15,15,19,21,11);}
        else if(id.equals("keys")){for(int[] q:new int[][]{{11,2},{1,13},{11,13},{21,13}})g.draw(new RoundRectangle2D.Double(q[0],q[1],9,9,2,2));path(g,12,29,20,29);}
        else if(id.equals("coordinates")){g.draw(new Ellipse2D.Double(7,2,18,18));path(g,8,15,16,30,24,15);circle(g,13,8,6);}
        else if(id.equals("direction")){circle(g,3,3,26);path(g,11,21,15,12,22,9,18,20,11,21);}
        else if(id.equals("clock")||id.equals("session")){circle(g,4,4,24);path(g,16,8,16,17,22,20);if(id.equals("session")){path(g,11,1,21,1);}}
        else if(id.equals("memory")){g.draw(new RoundRectangle2D.Double(8,8,16,16,3,3));g.drawRect(12,12,8,8);for(int n=0;n<4;n++){int v=10+n*4;path(g,v,3,v,7);path(g,v,25,v,29);path(g,3,v,7,v);path(g,25,v,29,v);}}
        else if(id.equals("effects")||id.equals("nightvision")){if(id.equals("effects")){path(g,12,3,20,3);path(g,13,3,13,11,6,24,8,28,24,28,26,24,19,11,19,3);path(g,10,20,22,20);circle(g,14,22,2);}else{g.draw(new Arc2D.Double(4,3,24,25,70,280,Arc2D.OPEN));g.draw(new Arc2D.Double(13,0,15,21,100,190,Arc2D.OPEN));}}
        else if(id.equals("fullbright")){circle(g,10,10,12);for(int n=0;n<8;n++){double a=n*Math.PI/4;path(g,16+Math.cos(a)*10,16+Math.sin(a)*10,16+Math.cos(a)*14,16+Math.sin(a)*14);}}
        else if(id.equals("freelook")){Path2D eye=new Path2D.Double();eye.moveTo(2,16);eye.curveTo(9,3,23,3,30,16);eye.curveTo(23,29,9,29,2,16);g.draw(eye);circle(g,11,11,10);}
        else if(id.equals("toggleSprint")||id.equals("toggleSneak")||id.equals("speed")){circle(g,18,2,5);path(g,12,13,19,10,22,17,29,18);path(g,18,12,14,21,7,25);path(g,14,21,21,24,21,30);path(g,3,11,10,11);path(g,1,17,8,17);}
        else if(id.equals("biome")){path(g,4,26,26,4);Path2D leaf=new Path2D.Double();leaf.moveTo(26,4);leaf.curveTo(3,0,0,20,9,24);leaf.curveTo(23,33,31,12,26,4);g.draw(leaf);path(g,13,17,12,10);path(g,16,15,23,16);}
        else if(id.equals("star")){Path2D star=new Path2D.Double();for(int n=0;n<10;n++){double a=-Math.PI/2+n*Math.PI/5,r=n%2==0?13:6;double x=16+Math.cos(a)*r,y=16+Math.sin(a)*r;if(n==0)star.moveTo(x,y);else star.lineTo(x,y);}star.closePath();g.draw(star);}
        else if(id.equals("nohurtcam")){path(g,4,26,28,5);g.draw(new RoundRectangle2D.Double(4,8,24,17,3,3));circle(g,12,12,8);}
        else if(id.equals("profiles")){g.draw(new RoundRectangle2D.Double(4,5,20,22,3,3));path(g,24,9,28,9,28,29,8,29);path(g,9,12,18,12);path(g,9,18,18,18);}
        else{path(g,16,3,28,9,28,23,16,30,4,23,4,9,16,3);path(g,4,9,16,16,28,9);path(g,16,16,16,30);}
        g.dispose();java.util.List<int[]> spans=new ArrayList<int[]>();for(int y=0;y<size;y++){int start=0,alpha=0;for(int x=0;x<=size;x++){int a=x==size?0:((image.getRGB(x,y)>>>24)+15)/32*32;a=Math.min(255,a);if(a!=alpha){if(alpha>0)spans.add(new int[]{start,y,x,alpha});start=x;alpha=a;}}}return spans.toArray(new int[spans.size()][]);
    }
}
