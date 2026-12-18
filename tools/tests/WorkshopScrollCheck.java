import dev.freebuff.runtime.WorkshopScroll;

/** Continuous wheel input, stable easing, bounds and clipped native hit rectangles. */
public final class WorkshopScrollCheck {
 static int checks;
 static void require(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static WorkshopScroll create(){WorkshopScroll s=new WorkshopScroll();s.bounds(1000);return s;}
 public static void main(String[] args){
  WorkshopScroll s=create();s.wheel(-1);require(s.offset()==0&&s.target()==48,"Wheel sets a pixel destination without jumping");s.advance(1/60D);require(s.offset()>0&&s.offset()<48,"First frame moves partially");double last=s.offset();for(int i=0;i<60;i++){s.advance(1/60D);require(s.offset()>=last&&s.offset()<=48,"Monotonic bounded easing");last=s.offset();}require(s.offset()==48,"Settles exactly");
  s=create();s.wheel(-.25);require(s.target()==12,"Fractional touchpad input retained");s.wheel(.125);require(s.target()==6,"Direction reversal retains fractional distance");s.wheel(0);require(s.target()==6,"Horizontal-only wheel does not move");
  for(int hz:new int[]{20,30,60,120,240}){s=create();s.by(800);for(int i=0;i<hz;i++)s.advance(1D/hz);require(Math.abs(s.offset()-800)<.02,"Frame-rate independent travel");}
  s=create();s.wheel(-99999);require(s.target()==1000,"Bottom clamp");for(int i=0;i<120;i++)s.advance(1/60D);s.bounds(300);require(s.offset()==300&&s.target()==300,"Resize clamps current and target");s.bounds(0);require(s.offset()==0&&s.target()==0,"Short search resets obsolete range");s.bounds(100);s.wheel(999);require(s.target()==0,"Top clamp");s.by(Double.NaN);s.wheel(Double.NEGATIVE_INFINITY);s.advance(Double.NaN);require(s.offset()==0&&s.target()==0,"Invalid input ignored");s.by(50);s.reset();require(s.offset()==0&&s.target()==0,"Filter reset");
  for(int top:new int[]{50,90,110})for(int bottom:new int[]{190,250,450})if(bottom>top)for(int y=-300;y<800;y+=7)for(int h:new int[]{18,29,100,170}){
   int clipped=WorkshopScroll.height(y,h,top,bottom),start=WorkshopScroll.top(y,top);
   require(clipped>=0,"No negative hit height");if(clipped>0)require(start>=top&&start+clipped<=bottom&&start>=y&&start+clipped<=y+h,"Hit rectangle stays in both widget and viewport");
   else require(y+h<=top||y>=bottom,"Only fully offscreen widgets are hidden");
  }
  System.out.println("PASS: "+checks+" continuous wheel/easing/frame-rate/bounds and clipped hit-area checks");
 }
}
