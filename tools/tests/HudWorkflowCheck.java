import dev.freebuff.runtime.*;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;

/** Editor action history/group invariants and opt-in exact server-profile lifecycle. */
public final class HudWorkflowCheck {
 static int checks;
 static void require(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
 interface Checked {void run()throws Exception;}
 static void rejects(Checked action,String why)throws Exception{try{action.run();throw new AssertionError(why);}catch(java.io.IOException|IllegalArgumentException expected){checks++;}}
 static HudLayout base(){HudLayout h=new HudLayout();for(HudLayout.Element e:h.elements.values())e.enabled=false;h.elements.get("fps").move("fps",20,40,640,400);h.elements.get("cps").move("cps",150,90,640,400);return h;}
 static JsonObject number(int n){JsonObject j=new JsonObject();j.addProperty("n",n);return j;}
 public static void main(String[] args)throws Exception{
  HudEditSession edit=new HudEditSession(base());edit.select("cps",true);require(edit.selection.size()==2,"Shift add");edit.select("cps",true);require(edit.selection.size()==1&&edit.primary.equals("fps"),"Shift remove preserves primary");edit.select("cps",true);
  int gap=edit.layout.elements.get("cps").left("cps",640)-edit.layout.elements.get("fps").left("fps",640);
  edit.beginMove(640,400);edit.move(50,40,640,400,false,false);require(edit.commit(),"One drag recorded");require(edit.layout.elements.get("fps").left("fps",640)==70,"Move from initial pointer");require(edit.layout.elements.get("cps").left("cps",640)-70==gap,"Group spacing retained");
  require(edit.undo()&&edit.layout.elements.get("fps").left("fps",640)==20,"Undo entire drag");require(edit.redo()&&edit.layout.elements.get("fps").left("fps",640)==70,"Redo entire drag");
  edit.beginMove(640,400);edit.move(9999,-9999,640,400,false,false);edit.commit();require(edit.layout.elements.get("cps").left("cps",640)+edit.layout.elements.get("cps").width("cps")==640,"Group clamps at right edge");require(edit.layout.elements.get("fps").top("fps",400)==0,"Group clamps at top edge");require(edit.layout.elements.get("cps").left("cps",640)-edit.layout.elements.get("fps").left("fps",640)==gap,"Clamping never bunches group");
  edit.undo();edit.undo();edit.begin();require(!edit.commit(),"Click with no movement adds no history");require(edit.canRedo(),"No-op keeps redo");edit.nudge(1,0,640,400);require(!edit.canRedo(),"New edit invalidates redo");
  edit=new HudEditSession(base());edit.beginMove(640,400);edit.move(262,0,640,400,true,false);require(edit.guideX==320&&edit.layout.elements.get("fps").left("fps",640)==284,"Center alignment guide");edit.commit();edit.undo();edit.beginMove(640,400);edit.move(-17,0,640,400,true,false);require(edit.guideX==0&&edit.layout.elements.get("fps").left("fps",640)==0,"Edge snap");edit.commit();edit.undo();
  edit.layout.elements.get("cps").enabled=true;edit.beginMove(640,400);edit.move(127,0,640,400,true,false);require(edit.guideX==150&&edit.layout.elements.get("fps").left("fps",640)==150,"Other-widget alignment");edit.commit();
  edit=new HudEditSession(base());edit.beginMove(640,400);edit.move(9,13,640,400,false,true);require(edit.layout.elements.get("fps").left("fps",640)%8==0&&edit.layout.elements.get("fps").top("fps",400)%8==0,"8 pixel grid");edit.commit();
  for(int i=0;i<75;i++)edit.nudge(1,0,640,400);int count=0;while(edit.undo())count++;require(count==50,"Bounded history");
  edit=new HudEditSession(base());edit.select("cps",true);edit.change(.3,-.2);require(edit.layout.elements.get("fps").scale==1.3&&edit.layout.elements.get("cps").scale==1.3,"Group size");edit.undo();require(edit.layout.elements.get("fps").scale==1,"Undo group appearance");edit.visible();require(edit.layout.elements.get("fps").enabled&&edit.layout.elements.get("cps").enabled,"Group visibility");edit.reset();require(edit.layout.elements.get("fps").x==new HudLayout().elements.get("fps").x&&edit.layout.elements.get("cps").scale==1&&!edit.layout.elements.get("ping").enabled,"Group reset preserves unselected widgets");
  for(int w:new int[]{320,427,640,1280})for(int h:new int[]{240,400,800}){
   HudLayout layout=new HudLayout();for(HudLayout.Element e:layout.elements.values())e.enabled=true;edit=new HudEditSession(layout);edit.selectVisible();
   for(int dx:new int[]{-9999,-4,0,4,9999})for(int dy:new int[]{-9999,0,9999}){edit.beginMove(w,h);edit.move(dx,dy,w,h,true,true);edit.commit();for(String id:HudLayout.IDS){HudLayout.Element e=edit.layout.elements.get(id);require(e.left(id,w)>=0&&e.top(id,h)>=0&&e.left(id,w)+e.width(id)<=w&&e.top(id,h)+e.height(id)<=h,"Group remains inside viewport");}}
  }
  Path root=Files.createTempDirectory("centuria-server-profiles-");try{
   String id=UUID.randomUUID().toString();Path file=root.resolve("links.json");ServerProfileStore store=new ServerProfileStore(file);
   require(ServerProfileStore.normalize("EXAMPLE.org.").equals("example.org:25565"),"Case/trailing dot/default port");require(ServerProfileStore.normalize("example.org:00080").equals("example.org:80"),"Port normalization");
   require(ServerProfileStore.normalize("[::1]").equals(ServerProfileStore.normalize("[0:0:0:0:0:0:0:1]:25565")),"Numeric IPv6 normalization");require(ServerProfileStore.normalize("[::ffff:127.0.0.1]").equals("127.0.0.1:25565"),"IPv4-mapped IPv6 stays a valid canonical key");
   for(String bad:new String[]{"","a:0","a:65536","user@host","http://host","host/a","a b","a:","[bad]","[::1%eth0]","::1"})rejects(()->ServerProfileStore.normalize(bad),"Invalid address "+bad);
   store.bind("Example.org",id);require(new ServerProfileStore(file).profile("example.org:25565").equals(id),"Server link persists");require(store.profile("example.org:25566")==null,"Ports remain distinct");require(store.profile("sub.example.org")==null,"No wildcard matching");
   store.removeProfile(id);require(new ServerProfileStore(file).profile("example.org")==null,"Deleted profile links removed");store.bind("example.org",id);store.unbind("example.org");require(store.profile("example.org")==null,"Unlink persists");
   Files.writeString(file,"broken");rejects(()->new ServerProfileStore(file),"Corrupt link store rejected");require(Files.readString(file).equals("broken"),"Corrupt links not overwritten");
  }finally{try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
  class Adapter implements ServerProfileSession.Adapter {int value=7,applies;boolean fail,failCheckpoint;JsonObject pending;public void checkpoint(JsonObject p)throws Exception{if(failCheckpoint)throw new java.io.IOException("checkpoint failure");pending=p;}public JsonObject linked(String address){return address.startsWith("linked")?number(42):null;}public JsonObject snapshot(){return number(value);}public void apply(JsonObject p)throws Exception{if(fail)throw new java.io.IOException("injected failure");value=p.get("n").getAsInt();applies++;}}
  Adapter a=new Adapter();ServerProfileSession session=new ServerProfileSession();session.update(null,false,a);require(a.applies==0,"Singleplayer untouched");session.update("linked:25565",true,a);require(a.applies==0,"Editor defers switching");session.update("linked:25565",false,a);require(a.value==42&&a.applies==1&&a.pending.get("n").getAsInt()==7,"Apply linked server after baseline checkpoint");a.value=43;session.update("linked:25565",false,a);require(a.value==43&&a.applies==1,"No reapply on tick/respawn");session.update(null,false,a);require(a.value==7&&a.pending==null,"Disconnect restores baseline and clears checkpoint");session.update("unlinked:25565",false,a);require(a.value==7&&a.applies==2,"Unlinked server untouched");session.update("linked:25565",false,a);require(a.value==42,"Direct server switch");session.unlinked("linked:25565");session.update(null,false,a);require(a.value==42,"Explicit unlink keeps current setup");
  a=new Adapter();session=new ServerProfileSession();a.fail=true;final Adapter failing=a;final ServerProfileSession failingSession=session;rejects(()->failingSession.update("linked:25565",false,failing),"Apply failure");a.fail=false;session.update("linked:25565",false,a);require(a.applies==0&&a.value==7,"Failed join does not retry over user changes");session.update(null,false,a);session.update("linked:25565",false,a);a.fail=true;rejects(()->failingSession.update(null,false,failing),"Restore failure");a.fail=false;session.update(null,false,a);require(a.value==7,"Failed restoration is retryable");
  Adapter backupFailure=new Adapter();backupFailure.failCheckpoint=true;ServerProfileSession backupSession=new ServerProfileSession();rejects(()->backupSession.update("linked:25565",false,backupFailure),"Checkpoint failure blocks apply");require(backupFailure.applies==0&&backupFailure.value==7,"No profile writes without a return checkpoint");
  System.out.println("PASS: "+checks+" HUD undo/redo, group drag/snap/bounds and server-profile persistence/lifecycle checks");
 }
}
