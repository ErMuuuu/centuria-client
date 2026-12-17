import dev.freebuff.runtime.*;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;

/** Portable profiles, legacy HUD migration, bounded imports and crosshair geometry. */
public final class WorkshopCheck {
 static int checks;
 static void require(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
 interface Checked {void run()throws Exception;}
 static void rejects(Checked action,String label)throws Exception{try{action.run();throw new AssertionError(label);}catch(java.io.IOException|IllegalArgumentException|IllegalStateException expected){checks++;}}
 public static void main(String[] args)throws Exception{
  Path root=Files.createTempDirectory("centuria-workshop-check-");
  try{
   JsonObject old=new JsonParser().parse("{\"fps\":{\"x\":0.31,\"scale\":1.4,\"enabled\":false}}").getAsJsonObject();HudLayout hud=HudLayout.fromJson(old);
   require(hud.elements.size()==15,"All HUD widgets available");require(hud.elements.get("fps").x==.31&&!hud.elements.get("fps").enabled,"Old positions/visibility retained");
   require(!hud.elements.get("armor").enabled&&hud.elements.get("cps").enabled,"New widgets opt in; existing defaults retained");
   CrosshairSettings cross=new CrosshairSettings();cross.length=999;cross.gap=-4;cross.opacity=Double.NaN;cross.thickness=-10;cross.validate();require(cross.length==20&&cross.gap==0&&cross.opacity==.1&&cross.thickness==1,"Crosshair bounds");
   for(String shape:CrosshairSettings.SHAPES)for(int thickness:new int[]{1,2,6})for(int length:new int[]{1,6,20}){
    cross.shape=shape;cross.thickness=thickness;cross.length=length;cross.dynamic=true;var geometry=cross.rectangles(false);require(!geometry.isEmpty(),"Every shape has pixels");require(geometry==cross.rectangles(false),"Geometry cache avoids per-frame allocation");
    for(var rect:geometry)require(rect[2]>0&&rect[3]>0&&Math.abs(rect[0])<60&&Math.abs(rect[1])<60,"Bounded positive crosshair rectangles");
   }
   JsonObject features=new JsonObject();features.addProperty("zoom",true);features.addProperty("accountToken","must not export");features.addProperty("jvmArgs","must not export");
   JsonObject snapshot=ProfileStore.snapshot("PvP Türkçe",hud,cross,features);require(!snapshot.toString().contains("accountToken")&&!snapshot.toString().contains("jvmArgs"),"Profile whitelist strips unrelated data");
   Path file=root.resolve("centuria-profiles.json");ProfileStore store=new ProfileStore(file);String id=store.add(snapshot);ProfileStore again=new ProfileStore(file);require(again.list().size()==1&&again.list().get(0).get("name").getAsString().equals("PvP Türkçe"),"Unicode named profile round trip");
   var modified=ProfileStore.snapshot("Updated",new HudLayout(),new CrosshairSettings(),new JsonObject());again.replace(id,modified);require(new ProfileStore(file).list().get(0).get("name").getAsString().equals("Updated"),"Overwrite stable profile id");
   Path export=root.resolve("shared.json");ProfileStore.exportFile(export,snapshot);var imported=ProfileStore.importFile(export);require(imported.getAsJsonObject("features").get("zoom").getAsBoolean(),"Import restores whitelisted features");
   rejects(()->ProfileStore.exportFile(export,modified),"Export must not replace an existing file");
   JsonObject keys=new JsonObject();keys.addProperty("zoom","KEY_RSHIFT");features.add("keybinds",keys);rejects(()->ProfileStore.snapshot("reserved",hud,cross,features),"Quick-panel key is reserved");
   keys.addProperty("zoom","KEY_RALT");rejects(()->ProfileStore.snapshot("duplicate",hud,cross,features),"No conflicting default bindings");
   features.remove("keybinds");snapshot.addProperty("schema",999);rejects(()->ProfileStore.validate(snapshot),"Unknown schema rejected");
   Files.writeString(root.resolve("huge.json")," ".repeat(65537));rejects(()->ProfileStore.importFile(root.resolve("huge.json")),"Oversized profile rejected");
   again.remove(id);require(new ProfileStore(file).list().isEmpty(),"Profile deletion persisted");
   List<JsonObject> batch=new ArrayList<>();for(int i=0;i<24;i++)batch.add(modified);again.addAll(batch);String before=Files.readString(file);rejects(()->again.addAll(List.of(modified)),"Bounded profile count");require(Files.readString(file).equals(before),"Failed batch does not partially save");
   Files.writeString(file,"broken JSON");rejects(()->new ProfileStore(file),"Malformed store preserved");require(Files.readString(file).equals("broken JSON"),"No silent overwrite on parse error");
   for(int w:new int[]{320,427,640,854,1280})for(int h:new int[]{240,267,360,480,800}){
    var l=new WorkbenchLayout(w,h);require(l.left>=0&&l.top>=0&&l.left+l.width<=w&&l.top+l.height<=h,"Panel in viewport");
    require(l.categoryY+18<=l.gridTop&&l.searchY+18<=l.gridTop,"Filters and search stay above card grid");
    for(int n=0;n<l.pageSize();n++)require(l.x(n)>=l.x&&l.x(n)+l.cardWidth<=l.left+l.width&&l.y(n)+l.cardHeight<=l.gridBottom,"Cards fit current page");
   }
   System.out.println("PASS: "+checks+" profile/whitelist/migration/crosshair/responsive-workshop checks");
  }finally{try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
