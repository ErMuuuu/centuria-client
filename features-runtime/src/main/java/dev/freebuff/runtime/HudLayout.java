package dev.freebuff.runtime;

import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Validated per-pack HUD state, stored independently from feature/keybind settings. */
public final class HudLayout {
    public static final String[] IDS={"fps","cps","ping","keys"};
    public static final class Element {
        public boolean enabled=true;
        public double x,y,scale=1,opacity=.9;
        public Element(double x,double y){this.x=x;this.y=y;}
        public int width(String id){return (int)Math.ceil(baseWidth(id)*scale);}
        public int height(String id){return (int)Math.ceil(baseHeight(id)*scale);}
        public int left(String id,int sw){return (int)Math.round(x*Math.max(0,sw-width(id)));}
        public int top(String id,int sh){return (int)Math.round(y*Math.max(0,sh-height(id)));}
        public void move(String id,double px,double py,int sw,int sh){x=clamp(px/Math.max(1,sw-width(id)),0,1);y=clamp(py/Math.max(1,sh-height(id)),0,1);}
        public void validate(){x=clamp(x,0,1);y=clamp(y,0,1);scale=clamp(scale,.5,2.5);opacity=clamp(opacity,0,1);}
    }
    public final Map<String,Element> elements=new LinkedHashMap<String,Element>();
    public HudLayout(){for(int i=0;i<IDS.length;i++)elements.put(IDS[i],new Element(.02,i==3?.24:.025+i*.065));}
    public static int baseWidth(String id){return id.equals("cps")?104:id.equals("ping")?82:72;}
    public static int baseHeight(String id){return id.equals("keys")?82:20;}
    public static double clamp(double value,double min,double max){return Double.isNaN(value)||Double.isInfinite(value)?min:Math.max(min,Math.min(max,value));}
    public static HudLayout read(Path file)throws Exception{
        HudLayout layout=new HudLayout();if(!Files.exists(file))return layout;
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>65536)throw new java.io.IOException("Invalid HUD settings");
        JsonObject json=new JsonParser().parse(new String(Files.readAllBytes(file),StandardCharsets.UTF_8)).getAsJsonObject();
        for(String id:IDS){if(!json.has(id)||!json.get(id).isJsonObject())continue;JsonObject e=json.getAsJsonObject(id);Element item=layout.elements.get(id);
            if(e.has("enabled"))item.enabled=e.get("enabled").getAsBoolean();
            if(e.has("x"))item.x=e.get("x").getAsDouble();if(e.has("y"))item.y=e.get("y").getAsDouble();
            if(e.has("scale"))item.scale=e.get("scale").getAsDouble();if(e.has("opacity"))item.opacity=e.get("opacity").getAsDouble();item.validate();
        }return layout;
    }
    public void save(Path file)throws Exception{
        JsonObject json=new JsonObject();for(String id:IDS){Element e=elements.get(id);e.validate();json.add(id,new Gson().toJsonTree(e));}
        Files.createDirectories(file.toAbsolutePath().getParent());Path temporary=Files.createTempFile(file.toAbsolutePath().getParent(),"centuria-hud-",".tmp");
        try{Files.write(temporary,new GsonBuilder().setPrettyPrinting().create().toJson(json).getBytes(StandardCharsets.UTF_8));
            try{Files.move(temporary,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException unsupported){Files.move(temporary,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temporary);}
    }
}
