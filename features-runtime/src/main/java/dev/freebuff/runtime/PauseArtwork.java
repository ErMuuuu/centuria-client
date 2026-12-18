package dev.freebuff.runtime;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.*;
import javax.imageio.ImageIO;

/** Cached white alpha silhouette of Centuria's own artwork; no texture API dependency. */
final class PauseArtwork {
    private static final int SIZE=88;
    private static final int[][] LOGO=load();
    private static int[][] load(){
        List<int[]> spans=new ArrayList<int[]>();
        try(InputStream input=PauseArtwork.class.getResourceAsStream("/assets/centuria/pause-logo.png")){
            BufferedImage image=ImageIO.read(input);
            if(image==null)throw new java.io.IOException("Pause artwork could not be decoded");
            spans.addAll(Arrays.asList(rasterize(image)));
        }catch(Exception unavailable){RuntimeHooks.warn("pause-logo",unavailable);}
        return spans.toArray(new int[spans.size()][]);
    }
    static int[][] rasterize(BufferedImage image){
        List<int[]> spans=new ArrayList<int[]>();int w=image.getWidth(),h=image.getHeight();
        // Sample the central artwork proportionally; asset dimensions are not fixed.
        for(int y=0;y<SIZE;y++){int start=-1;
            for(int x=0;x<=SIZE;x++){
                boolean solid=false;
                if(x<SIZE){int sx=Math.min(w-1,(int)(w*(.10+.8*x/SIZE))),sy=Math.min(h-1,(int)(h*(.10+.8*y/SIZE)));int pixel=image.getRGB(sx,sy);solid=(pixel>>>24)>96&&((pixel>>16)&255)>55;}
                if(solid&&start<0)start=x;if(!solid&&start>=0){spans.add(new int[]{start,y,x});start=-1;}
            }
        }return spans.toArray(new int[spans.size()][]);
    }
    static void logo(RuntimeUi.Painter p,Object graphics,int x,int y,int size)throws Exception{
        if(LOGO.length==0){WorkshopIcons.draw(p,graphics,"centuria",x,y,size,0xFFFFFFFF);return;}
        for(int[] span:LOGO){int top=y+span[1]*size/SIZE,bottom=y+(span[1]+1)*size/SIZE;
            if(bottom>top)p.fill(graphics,x+span[0]*size/SIZE,top,x+span[2]*size/SIZE,bottom,0xFFFFFFFF);}
    }
    static void icon(RuntimeUi.Painter p,Object g,String role,int x,int y)throws Exception{
        if(role.equals("github")){
            // Same GitHub silhouette used by the launcher, sampled to its native GUI-pixel size.
            String[] rows={"      ####      ","    ########    ","  ############  ","  ############  "," ###        ### ","####        ####","###          ###","###          ###","###          ###","###          ###","####        ####"," # ##      #### "," ## ##    ##### ","  ##      ####  ","   ###    ###   ","     #    #     "};
            for(int row=0;row<rows.length;row++)for(int col=0;col<rows[row].length();col++)if(rows[row].charAt(col)=='#')p.fill(g,x+col,y+row,x+col+1,y+row+1,0xFFF4F4F4);
        }else{
            p.fill(g,x+2,y,x+12,y+1,0xFFF4F4F4);p.fill(g,x+2,y,x+3,y+13,0xFFF4F4F4);p.fill(g,x+12,y,x+13,y+13,0xFFF4F4F4);p.fill(g,x+2,y+12,x+13,y+13,0xFFF4F4F4);
            for(int row=0;row<3;row++)p.fill(g,x+5,y+3+row*3,x+10,y+4+row*3,0xFFF4F4F4);
        }
    }
}
