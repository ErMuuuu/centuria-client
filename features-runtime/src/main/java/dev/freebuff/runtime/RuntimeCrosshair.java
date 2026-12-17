package dev.freebuff.runtime;

import java.util.*;

public final class RuntimeCrosshair {
    private RuntimeCrosshair(){}
    public static boolean active(){
        if(RuntimeHooks.legacy||!RuntimeHud.gameplay()||!RuntimeProfiles.crosshair().enabled||Boolean.TRUE.equals(RuntimeHooks.get(RuntimeHooks.options,"hudHidden","hideGui","field_1842")))return false;
        if(Boolean.TRUE.equals(RuntimeHooks.callQuiet(RuntimeHooks.player,new String[]{"isSpectator","method_7325"})))return false;
        Object view=RuntimeHooks.callQuiet(RuntimeHooks.options,new String[]{"getPerspective","getCameraType","method_31044"});
        return Boolean.TRUE.equals(RuntimeHooks.callQuiet(view,new String[]{"isFirstPerson","method_31034"}));
    }
    static void paint(Object graphics,int width,int height)throws Exception{
        if(!active())return;boolean moving=Boolean.TRUE.equals(RuntimeHooks.callQuiet(RuntimeHooks.player,new String[]{"isSprinting","method_5624"}));
        draw(RuntimeUi.PAINTERS.get(graphics.getClass()),graphics,RuntimeProfiles.crosshair(),width/2,height/2,moving);
    }
    static void draw(RuntimeUi.Painter p,Object graphics,CrosshairSettings s,int cx,int cy,boolean moving)throws Exception{
        List<int[]> rectangles=s.rectangles(moving);int color=((int)Math.round(s.opacity*255)<<24)|s.color;
        if(s.outline)for(int[] r:rectangles)p.fill(graphics,cx+r[0]-1,cy+r[1]-1,cx+r[0]+r[2]+1,cy+r[1]+r[3]+1,RuntimeHud.alpha(0xFF000000,s.opacity));
        for(int[] r:rectangles)p.fill(graphics,cx+r[0],cy+r[1],cx+r[0]+r[2],cy+r[1]+r[3],color);
    }
}
