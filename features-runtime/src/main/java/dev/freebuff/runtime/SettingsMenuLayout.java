package dev.freebuff.runtime;
/** Main settings grid. Native controls remain the sole input and value owners. */
public final class SettingsMenuLayout {
 public final int left,top,width,height,header,footer,rows,buttonHeight,gap,count;
 public SettingsMenuLayout(int sw,int sh,int actions){
  count=Math.max(1,actions);rows=(count-1+1)/2+1;width=Math.max(100,Math.min(500,sw-24));
  header=sh>=330?62:40;footer=sh>=330?26:18;gap=sh>=330?7:4;
  buttonHeight=Math.max(12,Math.min(28,(sh-16-header-footer-(rows-1)*gap)/rows));
  height=header+rows*buttonHeight+(rows-1)*gap+footer;left=(sw-width)/2;top=Math.max(4,(sh-height)/2);
 }
 public int x(int i){return left+14+(i==count-1?0:i%2*((width-36)/2+8));}
 public int y(int i){return top+header+(i==count-1?rows-1:i/2)*(buttonHeight+gap);}
 public int buttonWidth(int i){return i==count-1?width-28:(width-36)/2;}
}
