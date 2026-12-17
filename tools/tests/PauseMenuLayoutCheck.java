import dev.freebuff.runtime.PauseMenuLayout;

/** Geometry checks for supported Minecraft GUI sizes, independent of a graphics driver. */
public final class PauseMenuLayoutCheck {
    public static void main(String[] args) {
        int checks=0;
        for(int width:new int[]{320,360,427,480,640,854,1280,1920})for(int height:new int[]{240,270,360,480,720,1080}){
            PauseMenuLayout l=new PauseMenuLayout(width,height,12);
            require(l.count==3&&l.rows==3,"Exactly three primary actions");
            require(l.left>=0&&l.left+l.width<=width,"Central actions fit");
            require(l.logoY>=0&&l.logoY+l.logoSize<l.y(0),"Logo clears buttons");
            require(l.y(2)+l.buttonHeight<=height-l.margin,"Primary stack fits vertically");
            require(l.margin+l.sideWidth<l.left,"Features clear central stack");
            require(l.skinX>l.left+l.width,"Preview clears central stack");
            require(l.skinX+l.sideWidth<=width-l.margin,"Preview fits horizontally");
            require(l.skinY+l.skinHeight+26<l.iconY,"Preview clears footer");
            require(l.margin+2*l.iconSize+6<l.left,"Corner icons clear central stack");
            for(int i=1;i<3;i++)require(l.y(i)>l.y(i-1)+l.buttonHeight,"Native targets do not overlap");
            checks+=11;
        }
        System.out.println("PASS: "+checks+" pause-menu geometry checks");
    }
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
