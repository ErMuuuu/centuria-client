package dev.freebuff.runtime;

/** Pixel scrolling with time-based easing; independent of render rate and input device. */
public final class WorkshopScroll {
    private double offset,target,maximum;
    public double offset(){return offset;}public double target(){return target;}public double maximum(){return maximum;}
    public void bounds(double value){maximum=finite(value)?Math.max(0,value):0;offset=clamp(offset);target=clamp(target);}
    public void reset(){offset=target=0;}
    public void wheel(double amount){if(finite(amount))by(-amount*48);}
    public void by(double pixels){if(finite(pixels))target=clamp(target+pixels);}
    public void advance(double seconds){if(!finite(seconds)||seconds<=0)return;offset+=(target-offset)*(1-Math.exp(-16*Math.min(.1,seconds)));if(Math.abs(target-offset)<.02)offset=target;offset=clamp(offset);}
    private double clamp(double value){return Math.max(0,Math.min(maximum,value));}
    private static boolean finite(double v){return !Double.isNaN(v)&&!Double.isInfinite(v);}
    public static int top(int y,int viewportTop){return Math.max(y,viewportTop);}
    public static int height(int y,int height,int viewportTop,int viewportBottom){return Math.max(0,Math.min(y+height,viewportBottom)-Math.max(y,viewportTop));}
}
