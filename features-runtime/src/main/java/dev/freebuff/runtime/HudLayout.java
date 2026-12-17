package dev.freebuff.runtime;

import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Validated per-pack HUD state, stored independently from feature/keybind settings. */
public final class HudLayout {
    public static final String[] IDS={"fps","cps","ping","keys","coordinates","direction","armor","item","effects","clock","session","memory","speed","biome","itemcount"};
    public static final class Element {
        public boolean enabled=true,background=true,shadow;
        public int color=0xF5F6F8;
        public double x,y,scale=1,opacity=.9;
        public Element(double x,double y){this.x=x;this.y=y;}
        public int width(String id){return (int)Math.ceil(baseWidth(id)*scale);}
        public int height(String id){return (int)Math.ceil(baseHeight(id)*scale);}
        public int left(String id,int sw){return (int)Math.round(x*Math.max(0,sw-width(id)));}
        public int top(String id,int sh){return (int)Math.round(y*Math.max(0,sh-height(id)));}
        public void move(String id,double px,double py,int sw,int sh){x=clamp(px/Math.max(1,sw-width(id)),0,1);y=clamp(py/Math.max(1,sh-height(id)),0,1);}
        public void validate(){x=clamp(x,0,1);y=clamp(y,0,1);scale=clamp(scale,.5,2.5);opacity=clamp(opacity,0,1);color&=0xFFFFFF;}
    }
    public final Map<String,Element> elements=new LinkedHashMap<String,Element>();
    public HudLayout(){
        for(int i=0;i<IDS.length;i++){
            double[] xx={.02,.02,.02,.02,.98,.98,.98,.98,.98,.98,.02,.43,.02,.43,.43};
            double[] yy={.025,.09,.155,.24,.025,.14,.26,.52,.7,.96,.92,.025,.8,.92,.83};
            Element e=new Element(xx[i],yy[i]);
            e.enabled=i<4;elements.put(IDS[i],e);
        }
    }
    public static int baseWidth(String id){return id.equals("coordinates")||id.equals("armor")||id.equals("item")||id.equals("effects")||id.equals("biome")||id.equals("memory")?128:id.equals("session")?116:id.equals("itemcount")?118:id.equals("direction")||id.equals("speed")?104:id.equals("cps")?104:id.equals("ping")?82:72;}
    public static int baseHeight(String id){return id.equals("keys")?82:id.equals("armor")?78:id.equals("effects")?76:id.equals("item")||id.equals("coordinates")?34:20;}
    public static double clamp(double value,double min,double max){return Double.isNaN(value)||Double.isInfinite(value)?min:Math.max(min,Math.min(max,value));}
    public static HudLayout read(Path file)throws Exception{
        if(!Files.exists(file))return new HudLayout();
        return fromJson(WorkshopFiles.read(file,65536));
    }
    public static HudLayout fromJson(JsonObject json){
        HudLayout layout=new HudLayout();
        for(String id:IDS){if(!json.has(id)||!json.get(id).isJsonObject())continue;JsonObject e=json.getAsJsonObject(id);Element item=layout.elements.get(id);
            if(e.has("enabled"))item.enabled=e.get("enabled").getAsBoolean();
            if(e.has("background"))item.background=e.get("background").getAsBoolean();if(e.has("shadow"))item.shadow=e.get("shadow").getAsBoolean();if(e.has("color"))item.color=e.get("color").getAsInt();
            if(e.has("x"))item.x=e.get("x").getAsDouble();if(e.has("y"))item.y=e.get("y").getAsDouble();
            if(e.has("scale"))item.scale=e.get("scale").getAsDouble();if(e.has("opacity"))item.opacity=e.get("opacity").getAsDouble();item.validate();
        }return layout;
    }
    public JsonObject toJson(){
        JsonObject json=new JsonObject();for(String id:IDS){Element e=elements.get(id);e.validate();json.add(id,new Gson().toJsonTree(e));}return json;
    }
    public void save(Path file)throws Exception{WorkshopFiles.write(file,toJson());}
}
