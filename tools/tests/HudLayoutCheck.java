import dev.freebuff.runtime.HudLayout;
import java.nio.file.*;

/** Real persistence, corrupt-input validation and resolution-independent drag/scale bounds. */
public final class HudLayoutCheck {
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("centuria-hud-check-");int checks=0;
  try{
   Path file=root.resolve("config/centuria-hud.json");HudLayout layout=new HudLayout();
   for(String id:HudLayout.IDS)for(int w:new int[]{320,427,640,854,1920})for(int h:new int[]{240,360,480,1080})for(double scale:new double[]{.5,1,1.7,2.5}){
    var e=layout.elements.get(id);e.scale=scale;e.move(id,-100,-100,w,h);require(e.left(id,w)==0&&e.top(id,h)==0,"Clamp top-left");
    e.move(id,99999,99999,w,h);require(e.left(id,w)+e.width(id)<=w&&e.top(id,h)+e.height(id)<=h,"Clamp bottom-right after scaling");checks+=2;
   }
   var fps=layout.elements.get("fps");fps.move("fps",105,63,640,360);fps.scale=1.4;fps.opacity=.35;fps.enabled=false;fps.background=false;fps.shadow=true;fps.color=0x79E8CC;
   layout.save(file);var loaded=HudLayout.read(file).elements.get("fps");require(loaded.x==fps.x&&loaded.y==fps.y&&loaded.scale==1.4&&loaded.opacity==.35&&!loaded.enabled&&!loaded.background&&loaded.shadow&&loaded.color==0x79E8CC,"Round-trip all editor settings");checks++;
   Files.writeString(file,"{\"fps\":{\"x\":999,\"y\":-5,\"scale\":100,\"opacity\":-4}}");loaded=HudLayout.read(file).elements.get("fps");require(loaded.x==1&&loaded.y==0&&loaded.scale==2.5&&loaded.opacity==0,"Validate external settings");checks++;
   Files.writeString(file,"broken json");try{HudLayout.read(file);throw new AssertionError("Malformed input accepted");}catch(com.google.gson.JsonParseException|IllegalStateException|java.io.IOException expected){}require(Files.readString(file).equals("broken json"),"Loading never overwrites a broken file");checks++;
   System.out.println("PASS: "+checks+" HUD layout and persistence checks");
  }finally{try(var files=Files.walk(root)){for(Path p:files.sorted(java.util.Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
 private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
}
