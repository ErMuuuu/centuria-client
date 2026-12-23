package dev.freebuff.runtime;
import java.util.*;

/** Short, bounded, local notices; only committed changes should enqueue one. */
public final class RuntimeNotices {
 private RuntimeNotices(){}
 private static final List<Notice> notices=new ArrayList<Notice>();
 static final class Notice {final String id,text;final long until;Notice(String id,String text,long until){this.id=id;this.text=text;this.until=until;}}
 public static void show(String id,String text){showAt(id,text,System.nanoTime());}
 static synchronized void showAt(String id,String text,long now){if(id==null||text==null||text.trim().isEmpty())return;for(Iterator<Notice> it=notices.iterator();it.hasNext();)if(it.next().id.equals(id))it.remove();notices.add(new Notice(id,text.substring(0,Math.min(160,text.length())),now+2800000000L));while(notices.size()>3)notices.remove(0);}
 static synchronized List<Notice> visible(long now){for(Iterator<Notice> it=notices.iterator();it.hasNext();)if(it.next().until<=now)it.remove();return new ArrayList<Notice>(notices);}
 static void feature(String id,boolean on){String title;
  if(id.equals("crosshair"))title=RuntimeUi.tr()?"Nişangâh":"Crosshair";
  else{int n=Arrays.asList(RuntimeBindings.FLAGS).indexOf(id);String[] names={"Freelook","Zoom","Toggle Sprint","Toggle Sneak","Fullbright","Night Vision","No Hurt Cam"};title=n>=0?names[n]:RuntimeHudEditor.title(id);}
  show("feature:"+id,title+" · "+(RuntimeUi.tr()?(on?"Açık":"Kapalı"):(on?"On":"Off")));
 }
 static void paint(Object graphics,int width,int height)throws Exception{
  List<Notice> active=visible(System.nanoTime());if(active.isEmpty()||width<60||height<48)return;
  RuntimeUi.Painter p=RuntimeUi.PAINTERS.get(graphics.getClass());Object font=RuntimeHooks.get(RuntimeHooks.client,"font","textRenderer","field_1772");if(!p.valid()||font==null)return;
  int w=Math.min(220,width-16),x=(width-w)/2,y=14;for(int i=Math.max(0,active.size()-2);i<active.size()&&y+24<height-20;i++){
   Notice n=active.get(i);WorkshopPaint.panel(p,graphics,x,y,w,24,0xDF101C1A,0x8072CEAB);p.fill(graphics,x,y,x+2,y+24,0xFF72CEAB);WorkshopPaint.center(p,graphics,font,p.fit(font,n.text,w-16),x,y+8,w,0xFFF2F5ED);y+=29;
  }
 }
}
