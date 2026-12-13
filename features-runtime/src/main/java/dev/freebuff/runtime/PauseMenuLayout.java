package dev.freebuff.runtime;

/** Shared paint and native hit-target geometry; first/last actions span both columns. */
public final class PauseMenuLayout {
    public final int left,top,width,height,header,buttonHeight,gap,footer;
    public final int count,rows;
    public PauseMenuLayout(int screenWidth,int screenHeight,int actions){
        count=Math.max(2,actions);rows=2+(count-2+1)/2;
        width=Math.max(100,Math.min(440,screenWidth-24));
        header=screenHeight>=300?62:40;footer=screenHeight>=300?28:18;
        gap=screenHeight>=300?7:4;
        buttonHeight=Math.max(12,Math.min(30,(screenHeight-16-header-footer-(rows-1)*gap)/rows));
        height=header+rows*buttonHeight+(rows-1)*gap+footer;
        left=(screenWidth-width)/2;top=Math.max(4,(screenHeight-height)/2);
    }
    public int x(int index){return left+14+(index>0&&index<count-1?(index-1)%2*(halfWidth()+8):0);}
    public int y(int index){int row=index==0?0:index==count-1?rows-1:1+(index-1)/2;return top+header+row*(buttonHeight+gap);}
    public int buttonWidth(int index){return index==0||index==count-1?width-28:halfWidth();}
    private int halfWidth(){return (width-36)/2;}
}
