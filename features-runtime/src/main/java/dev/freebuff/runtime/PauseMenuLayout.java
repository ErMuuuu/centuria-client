package dev.freebuff.runtime;

/** One geometry source for the three primary actions and the corner controls. GUI pixels. */
public final class PauseMenuLayout {
    public final int left,top,width,height,header,buttonHeight,gap,footer;
    public final int count=3,rows=3,logoSize,logoX,logoY;
    public final int margin,sideWidth,skinX,skinY,skinHeight,iconSize,iconY;
    public PauseMenuLayout(int screenWidth,int screenHeight,int ignoredActions){
        margin=screenWidth>=600?22:12;
        width=Math.min(220,Math.max(112,screenWidth/3));
        buttonHeight=screenHeight>=360?30:24;gap=6;footer=0;
        logoSize=Math.min(88,Math.max(44,screenHeight/4));header=logoSize+16;
        height=header+3*buttonHeight+2*gap;
        left=(screenWidth-width)/2;top=Math.max(8,(screenHeight-height)/2);
        logoX=(screenWidth-logoSize)/2;logoY=top;
        sideWidth=Math.max(54,Math.min(144,left-2*margin));
        skinX=screenWidth-margin-sideWidth;skinY=margin;
        skinHeight=Math.min(170,Math.max(70,screenHeight-2*margin-26-24-10));
        iconSize=24;iconY=screenHeight-margin-iconSize;
    }
    public int x(int index){return left;}
    public int y(int index){return top+header+index*(buttonHeight+gap);}
    public int buttonWidth(int index){return width;}
}
