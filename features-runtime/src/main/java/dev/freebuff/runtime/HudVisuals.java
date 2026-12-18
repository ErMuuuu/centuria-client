package dev.freebuff.runtime;

/** Compact semantic HUD artwork. All coordinates stay inside the existing widget bounds. */
final class HudVisuals {
    private HudVisuals(){}
    static int accent(String id){
        if(id.equals("effects")||id.equals("nightvision"))return 0xC5A0F5;
        if(id.equals("heart"))return 0xF18FA9;
        if(id.equals("speed")||id.equals("strength")||id.equals("fire"))return 0xEAAF7B;
        if(id.equals("armor")||id.equals("coordinates")||id.equals("itemcount"))return 0xDFC38E;
        if(id.equals("ping")||id.equals("biome"))return 0x9FD8A0;
        if(id.equals("fps")||id.equals("keys")||id.equals("memory"))return 0x80D6BE;
        return 0x9EC6ED;
    }
    static void surface(RuntimeUi.Painter p,Object g,int x,int y,int w,int h,boolean background,double opacity,String id)throws Exception{
        if(!background)return;
        WorkshopPaint.panel(p,g,x,y,w,h,RuntimeHud.alpha(0xC00B141B,opacity),RuntimeHud.alpha(0x70425862,opacity));
        WorkshopPaint.round(p,g,x+1,y+4,2,Math.max(2,h-8),1,RuntimeHud.alpha(0xB0000000|accent(id),opacity));
    }
    static void icon(RuntimeUi.Painter p,Object g,String id,int x,int y,int size,double opacity)throws Exception{WorkshopIcons.draw(p,g,id,x,y,size,RuntimeHud.alpha(0xFF000000|accent(id),opacity));}
    static void metric(RuntimeUi.Painter p,Object g,Object font,String id,HudLayout.Element e,int x,int y,double opacity,String... lines)throws Exception{
        int w=HudLayout.baseWidth(id),h=HudLayout.baseHeight(id),fg=RuntimeHud.alpha(0xFF000000|e.color,opacity);
        surface(p,g,x,y,w,h,e.background,opacity,id);icon(p,g,id,x+5,y+(h-14)/2,14,opacity);
        int row=0;for(String text:lines){if(6+row*13+8>h)break;p.text(g,font,p.fit(font,text,w-29),x+24,y+6+row*13,fg);row++;}
    }
    static void effects(RuntimeUi.Painter p,Object g,Object font,HudLayout.Element e,int x,int y,double opacity)throws Exception{
        int w=HudLayout.baseWidth("effects"),fg=RuntimeHud.alpha(0xFF000000|e.color,opacity);
        if(RuntimeHudMetrics.effectRows.isEmpty()){
            surface(p,g,x,y,w,20,e.background,opacity,"effects");icon(p,g,"effects",x+5,y+3,14,opacity);p.text(g,font,p.fit(font,RuntimeUi.tr()?"Etki yok":"No effects",w-29),x+24,y+6,fg);return;
        }
        int row=0;for(RuntimeHudMetrics.EffectRow effect:RuntimeHudMetrics.effectRows){if(row>=5)break;int yy=y+row*15;
            surface(p,g,x,yy,w,14,e.background,opacity,effect.icon);icon(p,g,effect.icon,x+5,yy+1,11,opacity);
            int timeWidth=p.width(font,effect.time);p.text(g,font,p.fit(font,effect.name,w-28-timeWidth),x+21,yy+3,fg);
            p.text(g,font,effect.time,x+w-5-timeWidth,yy+3,RuntimeHud.alpha(fg,.76));row++;
        }
    }
}
