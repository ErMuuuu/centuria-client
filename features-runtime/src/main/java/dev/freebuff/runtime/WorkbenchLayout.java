package dev.freebuff.runtime;

/** One source of geometry for glass cards, native hit targets and small GUI scales. */
public final class WorkbenchLayout {
    public final int left,top,width,height,side,x,content,gridTop,gridBottom,columns,rows,cardWidth,cardHeight,footer,categoryY,searchY;
    public final boolean compact;
    public WorkbenchLayout(int w,int h){
        width=Math.max(280,Math.min(860,w-32));height=Math.max(200,Math.min(480,h-64));left=(w-width)/2;top=(h-height)/2;
        side=width>=550?108:76;x=left+side+16;content=width-side-28;compact=content<365;
        categoryY=top+42;searchY=compact?categoryY+22:categoryY;gridTop=categoryY+(compact?48:27);footer=top+height-25;gridBottom=footer-8;
        columns=content>=365?3:content>=230?2:1;rows=Math.max(1,Math.min(3,(gridBottom-gridTop+8)/112));
        cardWidth=(content-(columns-1)*8)/columns;cardHeight=(gridBottom-gridTop-(rows-1)*8)/rows;
    }
    public int x(int index){return x+(index%columns)*(cardWidth+8);}
    public int y(int index){return gridTop+(index/columns)*(cardHeight+8);}
    public int pageSize(){return columns*rows;}
    public int sideY(int index){return top+65+index*20;}
    public int sideHeight(){return 17;}
}
