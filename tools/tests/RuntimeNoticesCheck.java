package dev.freebuff.runtime;
import dev.freebuff.centuria.config.SettingsBackups;
import java.nio.file.*;
import java.util.*;
public final class RuntimeNoticesCheck {
 static int checks;static void require(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 public static final class Client {public final Object font=new Font();}
 public static final class Font {public int width(String text){return text.length()*6;}}
 public static final class Graphics {final int w,h;int fills,texts;Graphics(int w,int h){this.w=w;this.h=h;}public void fill(int x,int y,int r,int b,int color){require(x>=0&&y>=0&&r<=w&&b<=h&&r>=x&&b>=y,"Notice inside viewport");fills++;}public void drawText(Object font,String text,int x,int y,int color,boolean shadow){require(x>=0&&x+text.length()*6<=w&&y>=0&&y+8<=h,"Notice text clipped to viewport");texts++;}}
 public static void main(String[] args)throws Exception{
  RuntimeNotices.visible(Long.MAX_VALUE);for(int i=0;i<30;i++)RuntimeNotices.showAt("id"+i,"notice"+i,0);require(RuntimeNotices.visible(1).size()==3,"Notice queue bounded under repeated changes");RuntimeNotices.showAt("id29","updated",10);require(RuntimeNotices.visible(11).size()==3&&RuntimeNotices.visible(11).get(2).text.equals("updated"),"Latest state replaces previous notice for the same setting");require(RuntimeNotices.visible(3000000000L).isEmpty(),"Notices expire");RuntimeNotices.showAt("long","x".repeat(1000),0);require(RuntimeNotices.visible(1).get(0).text.length()==160,"Notice text bounded");RuntimeNotices.visible(Long.MAX_VALUE);
  RuntimeHooks.client=new Client();for(int[] size:new int[][]{{80,60},{320,240},{640,400},{1280,800}}){RuntimeNotices.show("a","A long feature title with its current state");RuntimeNotices.show("b","Profile applied");Graphics g=new Graphics(size[0],size[1]);RuntimeNotices.paint(g,size[0],size[1]);require(g.fills>0&&g.texts<=2&&g.texts>0,"Bounded visible notice stack");RuntimeNotices.visible(Long.MAX_VALUE);}
  Path dir=Files.createTempDirectory("centuria-toggle-save-");try{
   Path file=dir.resolve("centuriafeatures.json");Files.writeString(file,"{\"fullbright\":false}");var f=RuntimeHooks.class.getDeclaredField("config");f.setAccessible(true);f.set(null,file);RuntimeHooks.state=new RuntimeHooks.State();RuntimeHooks.options=null;
   RuntimeHooks.toggle("fullbright");require(RuntimeHooks.state.fullbright&&Files.readString(file).contains("true"),"Feature state published only after persistence succeeds");require(SettingsBackups.list(file).size()==1&&Files.readString(SettingsBackups.list(file).get(0)).contains("false"),"Feature toggle creates recovery history");
   Files.writeString(file,"broken JSON");RuntimeHooks.toggle("nightvision");require(!RuntimeHooks.state.nightvision&&Files.readString(file).equals("broken JSON"),"Failed feature persistence keeps both current state and corrupt source bytes");require(RuntimeNotices.visible(System.nanoTime()).stream().anyMatch(n->n.id.equals("save-failed")),"Failed change gives feedback");
  }finally{RuntimeNotices.visible(Long.MAX_VALUE);try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
  System.out.println("PASS: "+checks+" bounded notice lifetime/rendering and transactional feature-save checks");
 }
}
