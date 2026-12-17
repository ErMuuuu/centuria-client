package dev.freebuff.runtime;

/** Shared geometry for native controls and custom paint, including small GUI scales. */
public final class WorkbenchLayout {
    public final int left,top,width,height,side,x,content,gridTop,gridBottom,columns,rows,cardWidth,footer;
    public WorkbenchLayout(int w,int h){
        width=Math.max(280,Math.min(850,w-20));height=Math.max(200,Math.min(540,h-20));left=(w-width)/2;top=(h-height)/2;
        side=width>=500?112:82;x=left+side+20;content=width-side-32;gridTop=top+47;footer=top+height-30;gridBottom=footer-8;
        columns=content>=360?2:1;rows=Math.max(1,(gridBottom-gridTop+6)/54);cardWidth=(content-(columns-1)*8)/columns;
    }
    public int x(int i){return x+(i%columns)*(cardWidth+8);}
    public int y(int i){return gridTop+(i/columns)*54;}
    public int pageSize(){return columns*rows;}
    public int sideY(int i){return gridTop+i*((height-82)/8);}
    public int sideHeight(){return Math.min(25,(height-82)/8-3);}
}
