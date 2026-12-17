package dev.freebuff.runtime;

/** Shared Centuria glass surfaces: soft corners, fine borders and restrained accents. */
final class WorkshopPaint {
    static final int GOLD=0xFFE0C497,TEXT=0xFFF0F1EE,MUTED=0xFFA3ADB2,ON=0xFF287A60,OFF=0xFF783A49;
    static void round(RuntimeUi.Painter p,Object g,int x,int y,int w,int h,int radius,int color)throws Exception{
        int r=Math.min(radius,Math.min(w,h)/2);if(w<=0||h<=0)return;
        p.fill(g,x+r,y,x+w-r,y+h,color);p.fill(g,x,y+r,x+w,y+h-r,color);
        for(int row=0;row<r;row++){int inset=(int)Math.ceil(r-Math.sqrt(Math.max(0,r*r-(r-row-.5)*(r-row-.5))));p.fill(g,x+inset,y+row,x+w-inset,y+row+1,color);p.fill(g,x+inset,y+h-row-1,x+w-inset,y+h-row,color);}
    }
    static void panel(RuntimeUi.Painter p,Object g,int x,int y,int w,int h,int color,int border)throws Exception{round(p,g,x,y,w,h,6,border);round(p,g,x+1,y+1,w-2,h-2,5,color);}
    static void line(RuntimeUi.Painter p,Object g,int x,int y,int w,int color)throws Exception{p.fill(g,x,y,x+w,y+1,color);}
    static void center(RuntimeUi.Painter p,Object g,Object font,String value,int x,int y,int w,int color)throws Exception{value=p.fit(font,value,w-8);p.text(g,font,value,x+(w-p.width(font,value))/2,y,color);}
}
