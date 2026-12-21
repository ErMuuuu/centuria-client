package dev.freebuff.runtime;

import java.util.*;

public final class RuntimeCrosshair {
    private RuntimeCrosshair(){}
    public static boolean active(){
        if(RuntimeHooks.legacy||!RuntimeHud.gameplay()||!RuntimeProfiles.crosshair().enabled||RuntimeHud.hidden())return false;
        if(Boolean.TRUE.equals(RuntimeHooks.callQuiet(RuntimeHooks.player,new String[]{"isSpectator","method_7325"})))return false;
        Object view=RuntimeHooks.callQuiet(RuntimeHooks.options,new String[]{"getPerspective","getCameraType","method_31044"});
        return Boolean.TRUE.equals(RuntimeHooks.callQuiet(view,new String[]{"isFirstPerson","method_31034"}));
    }
    /** Replace vanilla only after drawing successfully in its own crosshair layer. */
    public static boolean render(Object graphics){
        if(!active()||graphics==null)return false;
        try{
            RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());if(p.fill==null)return false;
            int width=dimension(graphics,"guiWidth","getScaledWindowWidth","method_51421"),height=dimension(graphics,"guiHeight","getScaledWindowHeight","method_51443");
            if(width<=0||height<=0){
                Object window=RuntimeHooks.callQuiet(RuntimeHooks.client,new String[]{"getWindow","method_22683"});
                width=dimension(window,"getScaledWidth","getGuiScaledWidth","method_4486");height=dimension(window,"getScaledHeight","getGuiScaledHeight","method_4502");
            }
            if(width<=0||height<=0)return false;
            boolean moving=Boolean.TRUE.equals(RuntimeHooks.callQuiet(RuntimeHooks.player,new String[]{"isSprinting","method_5624"}));
            draw(p,graphics,RuntimeProfiles.crosshair(),width/2,height/2,moving);return true;
        }catch(Throwable failure){RuntimeHooks.warn("crosshair-render",failure);return false;}
    }
    private static int dimension(Object target,String... names){Object value=RuntimeHooks.callQuiet(target,names);return value instanceof Number?((Number)value).intValue():0;}
    static void draw(RuntimeUi.Painter p,Object graphics,CrosshairSettings s,int cx,int cy,boolean moving)throws Exception{
        draw(p,graphics,s,cx,cy,moving,1);
    }
    static void draw(RuntimeUi.Painter p,Object graphics,CrosshairSettings s,int cx,int cy,boolean moving,int scale)throws Exception{
        List<int[]> rectangles=s.rectangles(moving);int color=((int)Math.round(s.opacity*255)<<24)|s.color;
        if(s.outline)for(int[] r:rectangles)p.fill(graphics,cx+(r[0]-1)*scale,cy+(r[1]-1)*scale,cx+(r[0]+r[2]+1)*scale,cy+(r[1]+r[3]+1)*scale,RuntimeHud.alpha(0xFF000000,s.opacity));
        for(int[] r:rectangles)p.fill(graphics,cx+r[0]*scale,cy+r[1]*scale,cx+(r[0]+r[2])*scale,cy+(r[1]+r[3])*scale,color);
    }
}
