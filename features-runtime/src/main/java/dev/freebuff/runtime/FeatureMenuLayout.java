package dev.freebuff.runtime;
/** Pure layout shared by painting and native keyboard/mouse hit targets. */
public final class FeatureMenuLayout {
 public final int left,top,width,height,columns,rows,cardWidth,cardHeight,gridTop,footerY;
 public FeatureMenuLayout(int screenWidth,int screenHeight){
  width=Math.max(120,Math.min(620,screenWidth-24));columns=width>=250?2:1;rows=(8+columns-1)/columns;
  int header=screenHeight>=260?64:43;cardHeight=Math.min(56,Math.max(12,(screenHeight-header-66-(rows-1)*6)/rows));
  cardWidth=(width-24-(columns-1)*8)/columns;height=header+rows*cardHeight+(rows-1)*6+46;
  left=(screenWidth-width)/2;top=Math.max(4,(screenHeight-height)/2);gridTop=top+header;footerY=gridTop+rows*(cardHeight+6)+4;
 }
 public int x(int index){return left+12+(index%columns)*(cardWidth+8);}
 public int y(int index){return gridTop+(index/columns)*(cardHeight+6);}
}
