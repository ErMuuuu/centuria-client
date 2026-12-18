package dev.freebuff.runtime;

import com.google.gson.JsonObject;
import java.util.*;

/** Editor transactions and geometry; independent of Minecraft's input/render APIs. */
public final class HudEditSession {
    public static final int HISTORY_LIMIT=50;
    public HudLayout layout;
    public final Set<String> selection=new LinkedHashSet<String>();
    public String primary="fps";
    public int guideX=-1,guideY=-1;
    private final Deque<JsonObject> undo=new ArrayDeque<JsonObject>(),redo=new ArrayDeque<JsonObject>();
    private JsonObject before;
    private final Map<String,int[]> origin=new LinkedHashMap<String,int[]>();
    public HudEditSession(HudLayout layout){this.layout=layout;selection.add(primary);}
    public void select(String id,boolean additive){
        if(!layout.elements.containsKey(id))return;
        if(!additive){selection.clear();selection.add(id);}else if(selection.contains(id)){if(selection.size()>1)selection.remove(id);}else selection.add(id);
        primary=selection.contains(id)?id:selection.iterator().next();
    }
    public void selectVisible(){selection.clear();for(String id:HudLayout.IDS)if(layout.elements.get(id).enabled)selection.add(id);if(selection.isEmpty())selection.add(primary);primary=selection.iterator().next();}
    public void begin(){if(before==null)before=layout.toJson();}
    public boolean commit(){if(before==null)return false;boolean changed=!before.equals(layout.toJson());if(changed){undo.addLast(before);while(undo.size()>HISTORY_LIMIT)undo.removeFirst();redo.clear();}before=null;origin.clear();guideX=guideY=-1;return changed;}
    public boolean canUndo(){return !undo.isEmpty();}public boolean canRedo(){return !redo.isEmpty();}
    public boolean undo(){commit();if(undo.isEmpty())return false;redo.addLast(layout.toJson());layout=HudLayout.fromJson(undo.removeLast());return true;}
    public boolean redo(){commit();if(redo.isEmpty())return false;undo.addLast(layout.toJson());layout=HudLayout.fromJson(redo.removeLast());return true;}
    public void beginMove(int width,int height){begin();origin.clear();for(String id:selection){HudLayout.Element e=layout.elements.get(id);origin.put(id,new int[]{e.left(id,width),e.top(id,height),e.width(id),e.height(id)});}}
    /** Offset is always relative to pointer-down, so dragging preserves group spacing. */
    public void move(double dx,double dy,int width,int height,boolean alignment,boolean grid){
        if(origin.isEmpty())return;
        int left=Integer.MAX_VALUE,top=Integer.MAX_VALUE,right=0,bottom=0;
        for(int[] r:origin.values()){left=Math.min(left,r[0]);top=Math.min(top,r[1]);right=Math.max(right,r[0]+r[2]);bottom=Math.max(bottom,r[1]+r[3]);}
        if(grid){dx=Math.round((left+dx)/8D)*8-left;dy=Math.round((top+dy)/8D)*8-top;}
        dx=HudLayout.clamp(dx,-left,Math.max(-left,width-right));dy=HudLayout.clamp(dy,-top,Math.max(-top,height-bottom));guideX=guideY=-1;
        if(alignment){
            List<Integer> xs=new ArrayList<Integer>(Arrays.asList(0,width/2,width)),ys=new ArrayList<Integer>(Arrays.asList(0,height/2,height));
            for(String id:HudLayout.IDS)if(!selection.contains(id)&&layout.elements.get(id).enabled){HudLayout.Element e=layout.elements.get(id);int x=e.left(id,width),y=e.top(id,height);xs.add(x);xs.add(x+e.width(id)/2);xs.add(x+e.width(id));ys.add(y);ys.add(y+e.height(id)/2);ys.add(y+e.height(id));}
            double[] ax=snap(left+dx,right+dx,xs),ay=snap(top+dy,bottom+dy,ys);
            double nx=HudLayout.clamp(dx+ax[0],-left,Math.max(-left,width-right)),ny=HudLayout.clamp(dy+ay[0],-top,Math.max(-top,height-bottom));
            if(ax[1]>=0&&Math.abs(nx-dx-ax[0])<.01)guideX=(int)ax[1];if(ay[1]>=0&&Math.abs(ny-dy-ay[0])<.01)guideY=(int)ay[1];dx=nx;dy=ny;
        }
        for(Map.Entry<String,int[]> entry:origin.entrySet()){int[] r=entry.getValue();layout.elements.get(entry.getKey()).move(entry.getKey(),r[0]+dx,r[1]+dy,width,height);}
    }
    private static double[] snap(double start,double end,List<Integer> targets){double best=5.01,offset=0,guide=-1;for(int target:targets)for(double anchor:new double[]{start,(start+end)/2,end}){double diff=target-anchor;if(Math.abs(diff)<best){best=Math.abs(diff);offset=diff;guide=target;}}return new double[]{offset,guide};}
    public void nudge(int dx,int dy,int width,int height){beginMove(width,height);move(dx,dy,width,height,false,false);commit();}
    public void change(double scale,double opacity){begin();for(String id:selection){HudLayout.Element e=layout.elements.get(id);e.scale=Math.rint((e.scale+scale)*100)/100;e.opacity=Math.rint((e.opacity+opacity)*100)/100;e.validate();}commit();}
    public void visible(){begin();boolean value=!layout.elements.get(primary).enabled;for(String id:selection)layout.elements.get(id).enabled=value;commit();}
    public void reset(){begin();HudLayout defaults=new HudLayout();for(String id:selection)layout.elements.put(id,defaults.elements.get(id));commit();}
}
