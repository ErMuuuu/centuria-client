package dev.freebuff.runtime;

import java.util.*;
import java.text.SimpleDateFormat;

/** Low-frequency native game sampling; no server requests and no invented telemetry. */
final class RuntimeHudMetrics {
    private static final Map<String,List<String>> lines=new HashMap<String,List<String>>();
    static final List<Object> armor=new ArrayList<Object>();
    static Object held;
    static final class EffectRow {final String name,time,icon;EffectRow(String name,String time,String icon){this.name=name;this.time=time;this.icon=icon;}}
    static final List<EffectRow> effectRows=new ArrayList<EffectRow>();
    private static long sessionStart=System.nanoTime();
    static void reset(){sessionStart=System.nanoTime();lines.clear();armor.clear();effectRows.clear();held=null;}
    static List<String> lines(String id){List<String> v=lines.get(id);return v==null?Collections.singletonList("--"):v;}
    static void sample(){
        Object player=RuntimeHooks.player;if(player==null)return;boolean tr=RuntimeUi.tr();
        double x=decimal(call(player,"getX","method_23317")),y=decimal(call(player,"getY","method_23318")),z=decimal(call(player,"getZ","method_23321"));
        put("coordinates",String.format(Locale.ROOT,"X %.0f  Z %.0f",Math.floor(x),Math.floor(z)),String.format(Locale.ROOT,"Y %.0f",Math.floor(y)));
        Object facing=call(player,"getHorizontalFacing","getDirection","method_5735");Object direction=call(facing,"getName","getSerializedName","method_10151");
        String dir=direction==null?"--":direction.toString().toUpperCase(Locale.ROOT);if(tr){if(dir.equals("NORTH"))dir="KUZEY";if(dir.equals("SOUTH"))dir="GÜNEY";if(dir.equals("EAST"))dir="DOĞU";if(dir.equals("WEST"))dir="BATI";}put("direction",dir);
        Object velocity=call(player,"getVelocity","getDeltaMovement","method_18798");double vx=decimal(RuntimeHooks.get(velocity,"x","field_1352")),vz=decimal(RuntimeHooks.get(velocity,"z","field_1350"));
        put("speed",String.format(Locale.ROOT,"%.2f m/s",Math.sqrt(vx*vx+vz*vz)*20));
        put("clock",new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date()));long secs=(System.nanoTime()-sessionStart)/1_000_000_000L;
        put("session",(tr?"Oturum ":"Session ")+String.format(Locale.ROOT,"%02d:%02d:%02d",secs/3600,(secs/60)%60,secs%60));
        Runtime vm=Runtime.getRuntime();put("memory",((vm.totalMemory()-vm.freeMemory())/1048576)+" / "+(vm.maxMemory()/1048576)+" MB");
        held=call(player,"getMainHandStack","getMainHandItem","method_6047");
        if(empty(held))put("item",tr?"Eldeki eşya":"Held item",tr?"Boş":"Empty");else put("item",stackName(held),durability(held));
        armor.clear();Object equipment=call(player,"getArmorItems","getArmorSlots","method_5661");
        if(equipment instanceof Iterable)for(Object item:(Iterable<?>)equipment){if(armor.size()<4)armor.add(item);}
        if(armor.isEmpty()){
            Class<?> slot=RuntimeHooks.type("net.minecraft.world.entity.EquipmentSlot","net.minecraft.entity.EquipmentSlot","net.minecraft.class_1304");
            if(slot!=null&&slot.isEnum())for(Object value:slot.getEnumConstants()){
                String n=((Enum<?>)value).name();if(!Arrays.asList("FEET","LEGS","CHEST","HEAD","field_6171","field_6172","field_6174","field_6173").contains(n))continue;
                Object stack=RuntimeHooks.callQuiet(player,new String[]{"getItemBySlot","getEquippedStack","method_6118"},value);if(stack!=null&&armor.size()<4)armor.add(stack);
            }
        }
        Collections.reverse(armor);List<String> armorLines=new ArrayList<String>();for(Object stack:armor)armorLines.add(empty(stack)?"--":stackName(stack)+" · "+durability(stack));
        if(armorLines.isEmpty())armorLines.add(tr?"Zırh yok":"No armor");lines.put("armor",armorLines);
        List<String> effects=new ArrayList<String>();effectRows.clear();Object active=call(player,"getStatusEffects","getActiveEffects","method_6026");
        if(active instanceof Iterable)for(Object effect:(Iterable<?>)active){
            if(effects.size()>=5)break;Object type=call(effect,"getEffectType","getEffect","method_5579");Object val=call(type,"value","comp_349");if(val!=null)type=val;
            String label=text(call(type,"getName","getDisplayName","method_5560"));int ticks=number(call(effect,"getDuration","method_5584")),level=number(call(effect,"getAmplifier","method_5578"))+1;
            String name=(label.isEmpty()?"Effect":label)+(level>1?" "+level:""),time=ticks<0?"∞":String.format(Locale.ROOT,"%d:%02d",ticks/1200,(ticks/20)%60);
            effects.add(name+" "+time);Object rawKey=call(type,"getTranslationKey","getDescriptionId","method_5567");String key=rawKey instanceof String?(String)rawKey:text(rawKey);
            effectRows.add(new EffectRow(name,time,effectIcon(key)));
        }
        if(effects.isEmpty())effects.add(tr?"Etki yok":"No effects");lines.put("effects",effects);
        Object inventory=call(player,"getInventory","method_31548");int count=0;
        for(int i=0;i<36;i++){Object item=RuntimeHooks.callQuiet(inventory,new String[]{"getStack","getItem","method_5438"},i);if(!empty(item))count+=number(call(item,"getCount","method_7947"));}
        put("itemcount",(tr?"Eşyalar: ":"Items: ")+count);
        Object world=RuntimeHooks.get(RuntimeHooks.client,"world","level","field_1687");Object pos=call(player,"getBlockPos","blockPosition","method_24515");Object biome=pos==null?null:RuntimeHooks.callQuiet(world,new String[]{"getBiome","method_23753"},pos);
        Object key=call(biome,"getKey","unwrapKey","method_40230");if(key instanceof Optional)key=((Optional<?>)key).orElse(null);
        Object value=call(key,"getValue","identifier","location","method_29177");String name=value==null?"--":value.toString();int colon=name.indexOf(':');if(colon>=0)name=name.substring(colon+1);put("biome",name.replace('_',' '));
    }
    static String effectIcon(String key){
        if(key.contains("strength"))return "strength";
        if(key.contains("regeneration")||key.contains("absorption")||key.contains("health_boost"))return "heart";
        if(key.contains("fire_resistance"))return "fire";
        if(key.contains("resistance"))return "armor";
        if(key.contains("night_vision")||key.contains("invisibility"))return "nightvision";
        if(key.contains("water_breathing"))return "water";
        if(key.contains("jump_boost")||key.contains("levitation")||key.contains("slow_falling"))return "jump";
        if(key.contains("haste")||key.contains("mining_fatigue"))return "item";
        if(key.contains("speed")||key.contains("slowness"))return "speed";
        return "effects";
    }
    private static Object call(Object o,String... names){return RuntimeHooks.callQuiet(o,names);}
    private static void put(String id,String... value){lines.put(id,Arrays.asList(value));}
    static boolean empty(Object stack){return stack==null||Boolean.TRUE.equals(call(stack,"isEmpty","method_7960"));}
    static String stackName(Object stack){return text(call(stack,"getName","getHoverName","method_7964"));}
    static String text(Object text){Object s=call(text,"getString","method_10851");return s instanceof String?(String)s:"";}
    private static double decimal(Object n){return n instanceof Number?((Number)n).doubleValue():0;}
    private static int number(Object n){return n instanceof Number?((Number)n).intValue():0;}
    static String durability(Object stack){int max=number(call(stack,"getMaxDamage","method_7936")),damage=number(call(stack,"getDamage","getDamageValue","method_7919"));return max>0?Math.max(0,max-damage)+" / "+max:number(call(stack,"getCount","method_7947"))+" x";}
    static boolean worn(Object stack){int max=number(call(stack,"getMaxDamage","method_7936"));return max>0&&number(call(stack,"getDamage","getDamageValue","method_7919"))>=max*.9;}
}
