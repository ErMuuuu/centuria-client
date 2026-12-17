package dev.freebuff.runtime;

import com.google.gson.*;
import java.util.*;

/** Portable crosshair geometry; the same rectangles draw the editor and gameplay. */
public final class CrosshairSettings {
    public static final String[] SHAPES={"CROSS","DOT","RING","BRACKETS"};
    public static final int[] COLORS={0xFFFFFF,0xCDB17D,0x79E8CC,0x71B7FF,0xFF7896,0xC29BFF,0xFFCF64,0x11151C};
    private transient String cachedGeometry;
    private transient List<int[]> cachedRectangles;
    public boolean enabled,outline=true,dot,dynamic;
    public String shape="CROSS";
    public int color=0xFFFFFF,length=6,gap=3,thickness=1;
    public double opacity=1;
    public void validate(){if(!Arrays.asList(SHAPES).contains(shape))shape="CROSS";color&=0xFFFFFF;length=bound(length,1,20);gap=bound(gap,0,16);thickness=bound(thickness,1,6);opacity=HudLayout.clamp(opacity,.1,1);}
    private static int bound(int n,int min,int max){return Math.max(min,Math.min(max,n));}
    public static CrosshairSettings fromJson(JsonObject json){CrosshairSettings s=new Gson().fromJson(json,CrosshairSettings.class);if(s==null)throw new IllegalArgumentException("Invalid crosshair");s.validate();return s;}
    public JsonObject toJson(){validate();return new Gson().toJsonTree(this).getAsJsonObject();}
    /** x,y,width,height rectangles, centered at 0,0. */
    public List<int[]> rectangles(boolean moving){
        validate();String cacheKey=shape+":"+length+":"+gap+":"+thickness+":"+dot+":"+(dynamic&&moving);if(cacheKey.equals(cachedGeometry))return cachedRectangles;List<int[]> out=new ArrayList<int[]>();int t=thickness,g=gap+(dynamic&&moving?3:0),l=length,o=-(t/2);
        if(shape.equals("RING")){
            int r=Math.max(2,g+l/2);for(int y=-r;y<=r;y++)for(int x=-r;x<=r;x++){double d=Math.sqrt(x*x+y*y);if(d<=r&&d>=Math.max(0,r-t))out.add(new int[]{x,y,1,1});}
        }else if(shape.equals("BRACKETS")){
            out.add(new int[]{-g-l,-l,t,l*2+t});out.add(new int[]{g+l-t,-l,t,l*2+t});
            out.add(new int[]{-g-l,-l,l,t});out.add(new int[]{-g-l,l,l,t});out.add(new int[]{g,-l,l,t});out.add(new int[]{g,l,l,t});
        }else if(shape.equals("CROSS")){
            out.add(new int[]{o,-g-l,t,l});out.add(new int[]{o,g+1,t,l});out.add(new int[]{-g-l,o,l,t});out.add(new int[]{g+1,o,l,t});
        }
        if(dot||shape.equals("DOT"))out.add(new int[]{o,o,t,t});cachedGeometry=cacheKey;cachedRectangles=Collections.unmodifiableList(out);return cachedRectangles;
    }
}
