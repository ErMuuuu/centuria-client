package dev.freebuff.runtime;
import com.google.gson.*;import java.util.*;import java.lang.reflect.*;
/** Portable symbolic keyboard bindings; SDL, GLFW and LWJGL numbers never cross saves. */
public final class RuntimeBindings {
 public static final String[] FLAGS={"freelook","zoom","toggleSprint","toggleSneak","fullbright","nightvision","nohurtcam"};
 private static final Map<String,int[]> CODES=new LinkedHashMap<String,int[]>();
 private static volatile Map<String,String> keys=defaults();
 private static final boolean[] held=new boolean[3];
 static{for(char c='A';c<='Z';c++)add("KEY_"+c,c,legacy(c));for(int i=0;i<10;i++)add("KEY_"+i,48+i,i==0?11:i+1);for(int i=1;i<=12;i++)add("KEY_F"+i,289+i,i<=10?58+i:76+i);
  add("KEY_SPACE",32,57);add("KEY_LSHIFT",340,42);add("KEY_RSHIFT",344,54);add("KEY_LCONTROL",341,29);add("KEY_RCONTROL",345,157);add("KEY_LALT",342,56);add("KEY_RALT",346,184);add("KEY_TAB",258,15);add("KEY_ENTER",257,28);add("KEY_BACKSPACE",259,14);add("KEY_ESCAPE",256,1);add("KEY_UP",265,200);add("KEY_DOWN",264,208);add("KEY_LEFT",263,203);add("KEY_RIGHT",262,205);add("KEY_HOME",268,199);add("KEY_END",269,207);add("KEY_INSERT",260,210);add("KEY_DELETE",261,211);add("KEY_PAGEUP",266,201);add("KEY_PAGEDOWN",267,209);}
 private RuntimeBindings(){}
 private static void add(String name,int glfw,int lwjgl){CODES.put(name,new int[]{glfw,lwjgl});}
 private static int legacy(char c){int[] codes={30,48,46,32,18,33,34,35,23,36,37,38,50,49,24,25,16,19,31,20,22,47,17,45,21,44};return codes[c-'A'];}
 private static Map<String,String> defaults(){Map<String,String> result=new HashMap<String,String>();for(String flag:FLAGS)result.put(flag,"UNBOUND");result.put("zoom","KEY_C");result.put("freelook","KEY_RALT");return Collections.unmodifiableMap(result);}
 public static void load(JsonObject json){Map<String,String> next=new HashMap<String,String>(defaults());JsonObject stored=null;try{stored=json.getAsJsonObject("keybinds");}catch(RuntimeException ignored){}if(stored!=null)for(String flag:FLAGS)try{String key=stored.get(flag).getAsString();if(validKey(key)&&!(flag.equals("zoom")&&key.equals("KEY_LALT")))next.put(flag,key);}catch(Exception ignored){}keys=Collections.unmodifiableMap(next);}
 public static boolean assigned(String flag){return !"UNBOUND".equals(key(flag));}public static String key(String flag){String key=keys.get(flag);return key==null?"UNBOUND":key;}
 public static boolean validKey(String name){return "UNBOUND".equals(name)||CODES.containsKey(name);}
 public static boolean bind(String flag,String key)throws Exception{if(!Arrays.asList(FLAGS).contains(flag)||!validKey(key)||(key.equals("KEY_ESCAPE")||key.equals("KEY_RSHIFT"))||flag.equals("zoom")&&key.equals("KEY_LALT"))return false;
  if(!key.equals("UNBOUND"))for(String other:FLAGS)if(!other.equals(flag)&&key(other).equals(key))return false;
  Map<String,String> next=new HashMap<String,String>(keys);next.put(flag,key);JsonObject json=new JsonObject();for(String f:FLAGS)json.addProperty(f,next.get(f));RuntimeHooks.saveBindings(json);keys=Collections.unmodifiableMap(next);return true;
 }
 public static void reset()throws Exception{RuntimeHooks.saveBindings(new JsonObject());keys=defaults();}
 public static boolean down(String flag){String name=key(flag);int[] code=CODES.get(name);return code!=null&&RuntimeHooks.physicalKey(code[0],code[1],name);}
 public static String fromRaw(int raw){if(raw<0)return null;for(Map.Entry<String,int[]> entry:CODES.entrySet())if(raw==platformCode(entry.getKey(),entry.getValue()))return entry.getKey();return null;}
 private static int platformCode(String name,int[] code){if(RuntimeHooks.legacy)return code[1];Class<?> input=RuntimeHooks.type("com.mojang.blaze3d.platform.InputConstants");if(input!=null&&RuntimeHooks.hasMethod(input,"isKeyDown",1)){Object value=RuntimeHooks.get(input,name.equals("KEY_ENTER")?"KEY_RETURN":name,name);if(value instanceof Number)return ((Number)value).intValue();return -1;}return code[0];}
 public static String label(String flag){String name=key(flag);if(name.equals("UNBOUND")){if(flag.equals("toggleSprint")||flag.equals("toggleSneak")){
   Object binding=flag.equals("toggleSprint")?RuntimeHooks.get(RuntimeHooks.options,"sprintKey","keySprint","field_1867"):RuntimeHooks.get(RuntimeHooks.options,"sneakKey","keyShift","field_1832");
   Object text=RuntimeHooks.callQuiet(binding,new String[]{"getBoundKeyLocalizedText","getTranslatedKeyMessage","method_16007"});
   Object label=RuntimeHooks.callQuiet(text,new String[]{"getString","method_10851"});
   return label instanceof String?(String)label:flag.equals("toggleSprint")?"Sprint key":"Sneak key";
  }return "--";}String value=name.substring(4);if(value.equals("LCONTROL"))return "Left Ctrl";if(value.equals("RCONTROL"))return "Right Ctrl";if(value.equals("LALT"))return "Left Alt";if(value.equals("RALT"))return "Right Alt";if(value.equals("LSHIFT"))return "Left Shift";if(value.equals("RSHIFT"))return "Right Shift";return value;}
 static void tick(boolean gameplay){String[] flags={"fullbright","nightvision","nohurtcam"};for(int i=0;i<flags.length;i++){boolean down=gameplay&&assigned(flags[i])&&down(flags[i]);if(down&&!held[i])RuntimeHooks.toggle(flags[i]);held[i]=down;}}
}
