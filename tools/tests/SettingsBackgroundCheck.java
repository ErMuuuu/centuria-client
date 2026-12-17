import dev.freebuff.runtime.RuntimeSettingsTheme;
import java.util.*;

/** The theme must never rewrite native geometry or draw a second settings heading. */
public final class SettingsBackgroundCheck {
 public static final class Widget {public int x,y,width,height;Widget(int x,int y,int w,int h){this.x=x;this.y=y;this.width=w;this.height=h;}}
 public static final class OptionsScreen {
  public int width,height;
  public final List<Widget> widgets=new ArrayList<>();
  public List<Widget> children(){return widgets;}
 }
 public static final class Graphics {
  int fills,texts,right,bottom,color;
  public void fill(int x,int y,int r,int b,int c){fills++;right=r;bottom=b;color=c;}
  public void drawText(Object font,String value,int x,int y,int color,boolean shadow){texts++;}
 }
 public static void main(String[] args){
  OptionsScreen screen=new OptionsScreen();screen.widgets.add(new Widget(7,22,130,20));screen.widgets.add(new Widget(140,22,20,20));
  int checks=0;
  for(int w:new int[]{320,427,640,938,1280,1876})for(int h:new int[]{240,360,492,720,984}){
   screen.width=w;screen.height=h;
   // Simulate vanilla relayout happening repeatedly on the same Screen instance.
   screen.widgets.get(0).x=w/2-75;screen.widgets.get(1).x=w/2+55;
   int first=screen.widgets.get(0).x,second=screen.widgets.get(1).x;
   Graphics g=new Graphics();require(RuntimeSettingsTheme.background(screen,g),"Theme paints background");
   require(screen.widgets.get(0).x==first&&screen.widgets.get(1).x==second,"Native layout remains authoritative after resize");
   require(screen.widgets.get(0).width==130&&screen.widgets.get(1).width==20,"Native difficulty/lock dimensions preserved");
   require(g.fills==1&&g.right==w&&g.bottom==h,"Background follows current viewport, without cached panels");
   require(g.texts==0,"No duplicate Game settings/branding text");checks+=5;
  }
  System.out.println("PASS: "+checks+" native settings background/resize checks");
 }
 static void require(boolean b,String message){if(!b)throw new AssertionError(message);}
}
