package dev.freebuff.runtime;

import java.util.*;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Live HUD sampling and rendering. No network polling, fake ping, or synthetic click counts. */
public final class RuntimeHud {
    private static HudLayout layout;
    private static Path file;
    private static boolean loadFailed,quickHeld;
    public static boolean leftDown,rightDown;
    private static final ArrayDeque<Long> left=new ArrayDeque<Long>(),right=new ArrayDeque<Long>();
    private static Object lastPlayer;
    private static long nextSample;
    private static int fps,ping=-1;
    public static boolean ownsLegacyHud(String name){return !RuntimeHooks.legacy&&(name.equals("FPS")||name.equals("CPS")||name.equals("Keystrokes")||name.equals("Ping")||name.equals("ArmorStatus"));}
    static HudLayout layout(){
        if(layout==null){file=FabricLoader.getInstance().getConfigDir().resolve("centuria-hud.json");try{layout=HudLayout.read(file);}catch(Exception failure){layout=new HudLayout();loadFailed=true;RuntimeHooks.warn("hud-load",failure);}}
        return layout;
    }
    static void replace(HudLayout next){layout=next;loadFailed=false;}
    static boolean save(){try{layout();if(loadFailed)return false;layout.save(file);return true;}catch(Exception failure){RuntimeHooks.warn("hud-save",failure);return false;}}
    public static Object screen(){Object s=RuntimeHooks.get(RuntimeHooks.client,"currentScreen","screen","field_1755");if(s==null)s=RuntimeHooks.callQuiet(RuntimeHooks.get(RuntimeHooks.client,"gui"),new String[]{"screen"});return s;}
    static boolean gameplay(){return RuntimeHooks.player!=null&&screen()==null;}
    static boolean hidden(){
        if(Boolean.TRUE.equals(RuntimeHooks.get(RuntimeHooks.options,"hudHidden","hideGui","field_1842")))return true;
        Object hud=RuntimeHooks.get(RuntimeHooks.get(RuntimeHooks.client,"gui"),"hud");
        return Boolean.TRUE.equals(RuntimeHooks.callQuiet(hud,new String[]{"isHidden"}));
    }
    public static void tick(boolean gameplay){
        boolean pressed=RuntimeHooks.physicalKey(344,54,"KEY_RSHIFT");
        if(pressed&&!quickHeld&&gameplay)RuntimeUi.openQuick();quickHeld=pressed;
        if(lastPlayer!=RuntimeHooks.player){lastPlayer=RuntimeHooks.player;left.clear();right.clear();ping=-1;nextSample=0;RuntimeHudMetrics.reset();}
        if(RuntimeHooks.player==null)return;
        long now=System.nanoTime();prune(left,now);prune(right,now);if(now<nextSample)return;nextSample=now+250_000_000L;boolean extended=RuntimeUi.hudEditing();for(int i=4;i<HudLayout.IDS.length&&!extended;i++)extended=layout().elements.get(HudLayout.IDS[i]).enabled;if(extended)RuntimeHudMetrics.sample();
        Object value=RuntimeHooks.callQuiet(RuntimeHooks.client,new String[]{"getCurrentFps","getFps","method_47599"});if(!(value instanceof Number))value=RuntimeHooks.get(RuntimeHooks.client,"fps","currentFps","field_1738");fps=value instanceof Number?((Number)value).intValue():0;
        Object connection=RuntimeHooks.callQuiet(RuntimeHooks.client,new String[]{"getNetworkHandler","getConnection","method_1562"});
        Object uuid=RuntimeHooks.callQuiet(RuntimeHooks.player,new String[]{"getUuid","getUUID","method_5667"});
        Object entry=uuid==null?null:RuntimeHooks.callQuiet(connection,new String[]{"getPlayerListEntry","getPlayerInfo","method_2871"},uuid);
        Object latency=RuntimeHooks.callQuiet(entry,new String[]{"getLatency","method_2959"});ping=latency instanceof Number?Math.max(0,((Number)latency).intValue()):-1;
    }
    public static void mouse(int button,int action){
        if(button==0)leftDown=action!=0;if(button==1)rightDown=action!=0;
        if(action==1&&gameplay()&&(button==0||button==1)){ArrayDeque<Long> samples=button==0?left:right;long now=System.nanoTime();prune(samples,now);if(samples.size()<512)samples.addLast(now);}
    }
    public static void mouseInfo(Object info,int action){
        Object button=RuntimeHooks.callQuiet(info,new String[]{"button"});if(!(button instanceof Number))return;int code=((Number)button).intValue();
        Class<?> input=RuntimeHooks.type("com.mojang.blaze3d.platform.InputConstants");
        if(input!=null&&RuntimeHooks.hasMethod(input,"isKeyDown",1)){
            Object l=RuntimeHooks.get(input,"MOUSE_BUTTON_LEFT"),r=RuntimeHooks.get(input,"MOUSE_BUTTON_RIGHT");
            code=l instanceof Number&&code==((Number)l).intValue()?0:r instanceof Number&&code==((Number)r).intValue()?1:-1;
        }
        mouse(code,action);
    }
    private static void prune(ArrayDeque<Long> q,long now){while(!q.isEmpty()&&now-q.peekFirst()>=1_000_000_000L)q.removeFirst();}
    public static int cps(boolean secondary){ArrayDeque<Long> q=secondary?right:left;prune(q,System.nanoTime());return q.size();}
    public static void paint(Object graphics){
        if(!gameplay()||hidden())return;
        try{Object window=RuntimeHooks.callQuiet(RuntimeHooks.client,new String[]{"getWindow","method_22683"});int w=number(RuntimeHooks.callQuiet(window,new String[]{"getScaledWidth","getGuiScaledWidth","method_4486"})),h=number(RuntimeHooks.callQuiet(window,new String[]{"getScaledHeight","getGuiScaledHeight","method_4502"}));if(w>0&&h>0){try{draw(graphics,w,h,false,null);}catch(Throwable failure){RuntimeHooks.warn("hud-widgets",failure);}RuntimeNotices.paint(graphics,w,h);}}catch(Throwable failure){RuntimeHooks.warn("hud-render",failure);}
    }
    private static int number(Object n){return n instanceof Number?((Number)n).intValue():0;}
    static void draw(Object graphics,int width,int height,boolean editor,String selected)throws Exception{
        RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());Object font=RuntimeHooks.get(RuntimeHooks.client,"font","textRenderer","field_1772");if(!p.valid()||font==null)return;
        for(String id:HudLayout.IDS){HudLayout.Element e=layout().elements.get(id);if(!editor&&(!e.enabled||e.opacity==0))continue;
            int x=e.left(id,width),y=e.top(id,height);double opacity=editor?Math.max(.3,e.opacity):e.opacity;
            element(graphics,p,font,id,e,x,y,opacity,editor);
            if(editor){int color=id.equals(selected)?0xFFFFFFFF:e.enabled?0x707E8995:0x707C5252;outline(p,graphics,x-2,y-2,e.width(id)+4,e.height(id)+4,color);}
        }
    }
    private static void element(Object graphics,RuntimeUi.Painter p,Object font,String id,HudLayout.Element e,int x,int y,double opacity,boolean editor)throws Exception{
            boolean oldShadow=p.shadows;p.shadows=e.shadow;Object matrices=RuntimeHooks.callQuiet(graphics,new String[]{"getMatrices","pose","method_51448"});boolean pushed=false;
            try{
                if(matrices!=null){RuntimeHooks.call(matrices,new String[]{"push","pushMatrix","method_22903"});pushed=true;
                    try{RuntimeHooks.call(matrices,new String[]{"translate","method_22904"},(double)x,(double)y,0D);RuntimeHooks.call(matrices,new String[]{"scale","method_22905"},(float)e.scale,(float)e.scale,1F);}
                    catch(NoSuchMethodException modern){RuntimeHooks.call(matrices,new String[]{"translate"},(float)x,(float)y);RuntimeHooks.call(matrices,new String[]{"scale"},(float)e.scale,(float)e.scale);}
                }
                int ox=pushed?0:x,oy=pushed?0:y,bg=e.background?alpha(0xC00B141B,opacity):0,fg=alpha(0xFF000000|e.color,opacity);
                if(id.equals("keys"))keys(p,graphics,font,ox,oy,bg,fg,opacity,editor);
                else if(id.equals("effects"))HudVisuals.effects(p,graphics,font,e,ox,oy,opacity);
                else if(id.equals("armor")){
                    int row=0;for(Object stack:RuntimeHudMetrics.armor){int yy=oy+3+row*18;
                        HudVisuals.surface(p,graphics,ox,yy,HudLayout.baseWidth(id),17,e.background,opacity,id);
                        if(!RuntimeHudMetrics.empty(stack)){
                            if(!editor||!RuntimeHudEditor.covered(x+(int)(3*e.scale),y+(int)((3+row*18)*e.scale),(int)(16*e.scale),(int)(16*e.scale)))item(graphics,stack,ox+3,yy);
                            p.text(graphics,font,p.fit(font,RuntimeHudMetrics.durability(stack),101),ox+23,yy+3,RuntimeHudMetrics.worn(stack)?alpha(0xFFFF9977,opacity):fg);
                        }else{HudVisuals.icon(p,graphics,"armor",ox+5,yy+2,12,opacity);p.text(graphics,font,"--",ox+24,yy+3,alpha(fg,.65));}if(++row>=4)break;
                    }
                    if(row==0)HudVisuals.metric(p,graphics,font,id,e,ox,oy,opacity,RuntimeUi.tr()?"Zırh yok":"No armor");
                }else{
                    if(id.equals("fps")||id.equals("cps")||id.equals("ping")){
                        String text=id.equals("fps")?fps+" FPS":id.equals("cps")?cps(false)+" | "+cps(true)+" CPS":(ping<0?"--":Integer.toString(ping))+" ms";
                        HudVisuals.metric(p,graphics,font,id,e,ox,oy,opacity,text);
                    }else HudVisuals.metric(p,graphics,font,id,e,ox,oy,opacity,RuntimeHudMetrics.lines(id).toArray(new String[0]));
                }
            }finally{p.shadows=oldShadow;if(pushed)RuntimeHooks.call(matrices,new String[]{"pop","popMatrix","method_22909"});}
    }
    static void preview(Object graphics,String id,int x,int y,int width,int height)throws Exception{
        RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());Object font=RuntimeHooks.get(RuntimeHooks.client,"font","textRenderer","field_1772");
        HudLayout.Element original=layout().elements.get(id),e=new HudLayout.Element(0,0);e.scale=Math.min(original.scale,Math.min((width-12D)/HudLayout.baseWidth(id),(height-12D)/HudLayout.baseHeight(id)));e.opacity=original.opacity;e.background=original.background;e.shadow=original.shadow;e.color=original.color;
        element(graphics,p,font,id,e,x+(width-e.width(id))/2,y+(height-e.height(id))/2,e.opacity,true);
    }
    private static void item(Object graphics,Object stack,int x,int y){
        try{RuntimeHooks.call(graphics,new String[]{"drawItem","renderItem","item","method_51427"},stack,x,y);}catch(Exception unavailable){RuntimeHooks.warn("hud-item-icons",unavailable);}
    }
    static int alpha(int color,double opacity){return ((int)Math.round((color>>>24)*opacity)<<24)|(color&0xFFFFFF);}
    static void outline(RuntimeUi.Painter p,Object g,int x,int y,int w,int h,int color)throws Exception{p.fill(g,x,y,x+w,y+1,color);p.fill(g,x,y+h-1,x+w,y+h,color);p.fill(g,x,y,x+1,y+h,color);p.fill(g,x+w-1,y,x+w,y+h,color);}
    private static void keys(RuntimeUi.Painter p,Object g,Object font,int x,int y,int bg,int fg,double opacity,boolean editor)throws Exception{
        String[] fields={"forwardKey","leftKey","backKey","rightKey","jumpKey"};String[] official={"keyUp","keyLeft","keyDown","keyRight","keyJump"};String[] mapped={"field_1894","field_1913","field_1881","field_1849","field_1903"};String[] fallback={"W","A","S","D","SPACE"};
        int[] xx={25,2,25,48,2},yy={2,25,25,25,48};
        for(int i=0;i<5;i++){Object binding=RuntimeHooks.get(RuntimeHooks.options,fields[i],official[i],mapped[i]);Object label=RuntimeHooks.callQuiet(binding,new String[]{"getBoundKeyLocalizedText","getTranslatedKeyMessage","method_16007"});Object text=RuntimeHooks.callQuiet(label,new String[]{"getString","method_10851"});boolean down=!editor&&Boolean.TRUE.equals(RuntimeHooks.callQuiet(binding,new String[]{"isPressed","isDown","method_1434"}));key(p,g,font,x+xx[i],y+yy[i],i==4?66:20,i==4?12:20,text instanceof String?(String)text:fallback[i],down?alpha(0xCC328471,opacity):bg,fg);}
        key(p,g,font,x+2,y+63,31,17,"LMB",!editor&&leftDown?alpha(0xCC328471,opacity):bg,fg);key(p,g,font,x+37,y+63,31,17,"RMB",!editor&&rightDown?alpha(0xCC328471,opacity):bg,fg);
    }
    private static void key(RuntimeUi.Painter p,Object g,Object font,int x,int y,int w,int h,String text,int bg,int fg)throws Exception{if((bg>>>24)>0)WorkshopPaint.panel(p,g,x,y,w,h,bg,alpha(fg,.2));text=p.fit(font,text,w-2);p.text(g,font,text,x+(w-p.width(font,text))/2,y+(h-8)/2,fg);}
}
