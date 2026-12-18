package dev.freebuff.runtime;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.lang.reflect.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Version-free feature state. Minecraft symbols stay behind reflective adapters. */
public final class RuntimeHooks {
    public static final class State {
        public boolean fullbright,nightvision,nohurtcam,zoom,freelook,toggleSprint,toggleSneak;
    }
    private static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    public static volatile State state=new State();
    public static Object client,player,options;
    public static boolean legacy;
    private static Path config;
    private static long stamp=-1,nextPoll;
    private static Object gammaOption,nvOwned;
    private static Number originalGamma;
    private static Field legacyGamma;
    private static boolean zoomHeld,lookHeld,sprintLatch,sneakLatch,sprintPressed,sneakPressed;
    private static boolean sprintOwned,sneakOwned,movementGameplay;
    private static float offsetYaw,offsetPitch;
    private static final Map<Field,Float> cameraSaved=new LinkedHashMap<Field,Float>();
    private static final Set<String> hooks=Collections.synchronizedSet(new LinkedHashSet<String>());
    private static final Set<String> warnings=Collections.synchronizedSet(new LinkedHashSet<String>());
    private static volatile boolean dirty;
    private static final int CACHE_LIMIT=256;
    /** ClassValue keys use actual Class identity, including its classloader. */
    private static final ClassValue<MemberCache> members=new ClassValue<MemberCache>(){
        protected MemberCache computeValue(Class<?> type){return new MemberCache();}
    };
    private static final class MemberCache {
        final java.util.concurrent.ConcurrentMap<LookupKey,Optional<Field>> fields=new java.util.concurrent.ConcurrentHashMap<LookupKey,Optional<Field>>();
        final java.util.concurrent.ConcurrentMap<LookupKey,Optional<Method>> methods=new java.util.concurrent.ConcurrentHashMap<LookupKey,Optional<Method>>();
        final java.util.concurrent.ConcurrentMap<String,Boolean> arities=new java.util.concurrent.ConcurrentHashMap<String,Boolean>();
    }
    private static final class LookupKey {
        final String[] names;
        final Class<?>[] argumentTypes;
        final int hash;
        LookupKey(String[] names,Object[] args){
            this.names=names.clone();
            if(args==null)this.argumentTypes=null;
            else {
                this.argumentTypes=new Class<?>[args.length];
                for(int i=0;i<args.length;i++)this.argumentTypes[i]=args[i]==null?null:args[i].getClass();
            }
            this.hash=31*Arrays.hashCode(this.names)+Arrays.hashCode(this.argumentTypes);
        }
        public int hashCode(){return hash;}
        public boolean equals(Object other){
            if(this==other)return true;if(!(other instanceof LookupKey))return false;
            LookupKey key=(LookupKey)other;
            return Arrays.equals(names,key.names)&&Arrays.equals(argumentTypes,key.argumentTypes);
        }
    }
    private static <K,V> void remember(java.util.concurrent.ConcurrentMap<K,V> cache,K key,V value){
        if(cache.size()>=CACHE_LIMIT)return;
        synchronized(cache){if(cache.size()<CACHE_LIMIT)cache.putIfAbsent(key,value);}
    }
    private RuntimeHooks(){}
    public static synchronized void init(){
        if(config!=null)return;
        config=dev.freebuff.centuria.config.FeatureFiles.resolve(FabricLoader.getInstance().getConfigDir());reload();
        System.out.println("[Centuria Features] Shared runtime initialized for "+FabricLoader.getInstance().getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString());
    }
    public static void hook(String name){if(hooks.add(name)){dirty=true;System.out.println("[Centuria Features] Hook ready: "+name);}}
    public static void warn(String name,Throwable failure){if(warnings.add(name)){dirty=true;System.out.println("[Centuria Features] Adapter unavailable: "+name+" ("+failure+")");}}
    private static void reload(){
        try {if(!Files.isRegularFile(config))return;long modified=Files.getLastModifiedTime(config).toMillis();if(modified==stamp)return;
            State loaded=GSON.fromJson(new String(Files.readAllBytes(config),StandardCharsets.UTF_8),State.class);
            if(loaded!=null){JsonObject json=GSON.fromJson(new String(Files.readAllBytes(config),StandardCharsets.UTF_8),JsonObject.class);if(json.has("togglesprint"))loaded.toggleSprint=json.get("togglesprint").getAsBoolean();if(json.has("togglesneak"))loaded.toggleSneak=json.get("togglesneak").getAsBoolean();state=loaded;RuntimeBindings.load(json);stamp=modified;}
        }catch(Exception failure){warn("config",failure);}
    }
    static Path configFile(){if(config==null)init();return config;}
    static void refreshConfig(){stamp=-1;reload();sprintLatch=false;sneakLatch=false;}
    public static synchronized void toggle(String name){
        try {
            State.class.getField(name).setBoolean(state,!State.class.getField(name).getBoolean(state));
            JsonObject json=Files.isRegularFile(config)?GSON.fromJson(new String(Files.readAllBytes(config),StandardCharsets.UTF_8),JsonObject.class):new JsonObject();
            if(json==null)json=new JsonObject();for(Field field:State.class.getFields())json.addProperty(field.getName(),field.getBoolean(state));json.addProperty("togglesprint",state.toggleSprint);json.addProperty("togglesneak",state.toggleSneak);
            Files.createDirectories(config.getParent());Path temp=Files.createTempFile(config.getParent(),"centuria-flags-",".tmp");
            try{Files.write(temp,GSON.toJson(json).getBytes(StandardCharsets.UTF_8));Files.move(temp,config,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}
            stamp=Files.getLastModifiedTime(config).toMillis();
        }catch(Exception failure){warn("save",failure);}
    }
    static synchronized void saveBindings(JsonObject bindings)throws Exception{
        if(config==null)throw new java.io.IOException("Feature configuration unavailable");
        JsonObject json=Files.isRegularFile(config)?GSON.fromJson(new String(Files.readAllBytes(config),StandardCharsets.UTF_8),JsonObject.class):new JsonObject();if(json==null)json=new JsonObject();json.add("keybinds",bindings);
        Files.createDirectories(config.getParent());Path temp=Files.createTempFile(config.getParent(),"centuria-keys-",".tmp");try{Files.write(temp,GSON.toJson(json).getBytes(StandardCharsets.UTF_8));Files.move(temp,config,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}stamp=Files.getLastModifiedTime(config).toMillis();
    }
    public static void tick(Object instance){
        try {
            client=instance;options=get(client,"field_1690","field_3823","options","gameSettings");
            legacy=client.getClass().getName().equals("net.minecraft.class_1600")||(options!=null&&options.getClass().getName().equals("net.minecraft.class_347"));
            Object current=get(client,"field_1724","field_10310","player","thePlayer");
            if(player!=current){player=current;nvOwned=null;sprintLatch=false;sneakLatch=false;sprintPressed=false;sneakPressed=false;movementGameplay=false;}
            long now=System.currentTimeMillis();if(now>=nextPoll){reload();nextPoll=now+500;writeAudit();}
            gammaOption=get(options,"field_1840","field_959","gamma","gammaSetting");
            legacyGamma=gammaOption instanceof Number?field(options,"field_1840","field_959","gamma","gammaSetting"):null;
            if(legacyGamma!=null){
                if(state.fullbright){if(originalGamma==null)originalGamma=(Number)gammaOption;if(legacyGamma.getType()==float.class)legacyGamma.setFloat(options,16F);else legacyGamma.setDouble(options,16D);hook("gamma");}
                else if(originalGamma!=null){legacyGamma.set(options,originalGamma);originalGamma=null;}
            }
            Object screen=get(client,"field_1755","field_3816","currentScreen","screen");
            if(screen==null){Object gui=get(client,"gui");if(gui!=null)screen=callQuiet(gui,new String[]{"screen"});}
            boolean gameplay=player!=null&&screen==null;
            RuntimeBindings.tick(gameplay);
            // Zoom uses only its configured binding (C by default); no Alt alias.
            zoomHeld=gameplay&&state.zoom&&(RuntimeBindings.down("zoom"));
            boolean nextLook=gameplay&&state.freelook&&RuntimeBindings.down("freelook");
            if(!nextLook||!lookHeld){offsetYaw=0;offsetPitch=0;}lookHeld=nextLook;
            if(options!=null){
                Object sprint=get(options,"field_1867","field_7657","sprintKey","keySprint","keyBindSprint");
                Object sneak=get(options,"field_1832","field_939","sneakKey","keyShift","keyBindSneak");
                boolean sprintRaw=keyDown(sprint,341,29,"KEY_LCONTROL"),sneakRaw=keyDown(sneak,340,42,"KEY_LSHIFT");
                boolean sprintTrigger=RuntimeBindings.assigned("toggleSprint")?RuntimeBindings.down("toggleSprint"):sprintRaw;
                boolean sneakTrigger=RuntimeBindings.assigned("toggleSneak")?RuntimeBindings.down("toggleSneak"):sneakRaw;
                if(!gameplay){sprintLatch=false;sneakLatch=false;}
                else if(movementGameplay){
                    if(state.toggleSprint&&sprintTrigger&&!sprintPressed)sprintLatch=!sprintLatch;
                    if(state.toggleSneak&&sneakTrigger&&!sneakPressed)sneakLatch=!sneakLatch;
                }
                // Track physical edges inside menus as well: closing a screen
                // while holding Shift must not create a new toggle-sneak press.
                sprintPressed=sprintTrigger;sneakPressed=sneakTrigger;movementGameplay=gameplay;
                if(!state.toggleSprint)sprintLatch=false;if(!state.toggleSneak)sneakLatch=false;
                // Only own gameplay bindings while a Centuria toggle is active.
                // Otherwise vanilla's hold/toggle policy must remain untouched.
                if(sprint!=null&&(!gameplay||state.toggleSprint||sprintOwned))setKey(sprint,gameplay&&(sprintRaw||sprintLatch));
                if(sneak!=null&&(!gameplay||state.toggleSneak||sneakOwned))setKey(sneak,gameplay&&(sneakRaw||sneakLatch));
                sprintOwned=gameplay&&state.toggleSprint;sneakOwned=gameplay&&state.toggleSneak;
                if(sprint!=null&&sneak!=null)hook("movement");
            }
            if(player!=null)nightVision();
            RuntimeServerProfiles.tick();
            RuntimeHud.tick(gameplay);
        }catch(Throwable failure){warn("tick",failure);}
    }
    private static boolean keyDown(Object binding,int glfw,int lwjgl,String sdl){
        if(binding==null)return physicalKey(glfw,lwjgl,sdl);
        Object key=get(binding,"field_1655","key","boundKey");
        Object code=key==null?get(binding,"field_907","code","keyCode"):callQuiet(key,new String[]{"method_1444","getCode","getValue"});
        if(code instanceof Number)return rawKey(((Number)code).intValue());
        return physicalKey(glfw,lwjgl,sdl);
    }
    static boolean physicalKey(int glfw,int lwjgl,String sdl){
        try {
            if(legacy)return rawKey(lwjgl);
            Class<?> input=type("com.mojang.blaze3d.platform.InputConstants");
            if(input!=null&&hasMethod(input,"isKeyDown",1)){Object value=get(input,sdl.equals("KEY_ENTER")?"KEY_RETURN":sdl,sdl);if(value instanceof Number)return Boolean.TRUE.equals(call(input,new String[]{"isKeyDown"},value));}
            return rawKey(glfw);
        }catch(Throwable unavailable){return false;}
    }
    private static boolean rawKey(int code){
        try{
            if(legacy){Class<?> keyboard=type("org.lwjgl.input.Keyboard");return keyboard!=null&&Boolean.TRUE.equals(call(keyboard,new String[]{"isKeyDown"},code));}
            Class<?> input=type("com.mojang.blaze3d.platform.InputConstants");
            if(input!=null&&hasMethod(input,"isKeyDown",1))return Boolean.TRUE.equals(call(input,new String[]{"isKeyDown"},code));
            Class<?> glfw=type("org.lwjgl.glfw.GLFW");if(glfw==null)return false;
            long window=((Number)call(glfw,new String[]{"glfwGetCurrentContext"})).longValue();
            return window!=0&&((Number)call(glfw,new String[]{"glfwGetKey"},window,code)).intValue()==1;
        }catch(Throwable unavailable){return false;}
    }
    private static void setKey(Object key,boolean pressed)throws Exception{
        // ToggleKeyMapping.setDown(true) toggles its state, rather than assigning
        // it. Our already-resolved state must not be interpreted as another edge.
        Field state=findField(key.getClass(),new String[]{"field_1653","field_908","pressed","isDown"});
        if(state!=null&&state.getType()==boolean.class){state.setBoolean(key,pressed);return;}
        try{call(key,new String[]{"method_23481","setPressed","setDown"},pressed);}
        catch(NoSuchMethodException legacyBinding){field(key,"field_908","pressed","isDown").setBoolean(key,pressed);}
    }
    public static double fov(double value){
        if(!state.zoom||!zoomHeld)return value;
        // Fabulously Optimized includes Zoomify: let its active zoom own FOV.
        // Otherwise C applies two multipliers, including Zoomify's transition.
        Class<?> zoomify=ZoomifyBridge.TYPE;
        if(zoomify!=null){
            Object instance=get(zoomify,"INSTANCE");
            if(Boolean.TRUE.equals(callQuiet(instance,new String[]{"getZooming"}))
                    ||Boolean.TRUE.equals(callQuiet(instance,new String[]{"getSecondaryZooming"})))return value;
        }
        return value*0.35D;
    }
    private static final class ZoomifyBridge {static final Class<?> TYPE=type("dev.isxander.zoomify.Zoomify");}
    public static boolean noHurt(){return state.nohurtcam;}
    public static Object option(Object option,Object value){return state.fullbright&&option==gammaOption&&value instanceof Double?Double.valueOf(16):value;}
    public static boolean turn(Object entity,double dx,double dy){
        if(!state.freelook||!lookHeld||entity!=player)return false;
        offsetYaw=(float)((offsetYaw+dx*0.15D)%360D);offsetPitch=Math.max(-90F,Math.min(90F,offsetPitch+(float)(dy*0.15D)));return true;
    }
    public static float yaw(float yaw){return lookHeld?yaw+offsetYaw:yaw;}
    public static float pitch(float pitch){return lookHeld?Math.max(-90F,Math.min(90F,pitch+offsetPitch)):pitch;}
    public static void legacyCameraBegin(){
        if(!legacy||!lookHeld||player==null)return;
        try{cameraSaved.clear();for(String name:new String[]{"field_3258","field_3194","field_3193","field_3195"}){
            Field field=field(player,name);float value=field.getFloat(player);cameraSaved.put(field,value);field.setFloat(player,value+(name.equals("field_3258")||name.equals("field_3194")?offsetYaw:offsetPitch));
        }}catch(Throwable failure){legacyCameraEnd();warn("legacy-camera",failure);}
    }
    public static void legacyCameraEnd(){try{for(Map.Entry<Field,Float> entry:cameraSaved.entrySet())entry.getKey().setFloat(player,entry.getValue());}catch(Throwable failure){warn("legacy-camera-restore",failure);}finally{cameraSaved.clear();}}
    @SuppressWarnings("unchecked")
    private static void nightVision()throws Exception{
        Class<?> effectClass=legacy?type("net.minecraft.class_861","net.minecraft.entity.effect.StatusEffectInstance"):type("net.minecraft.class_1293","net.minecraft.entity.effect.StatusEffectInstance","net.minecraft.world.effect.MobEffectInstance");
        if(effectClass==null)return;
        Object effect=legacy?Integer.valueOf(16):get(type("net.minecraft.class_1294","net.minecraft.entity.effect.StatusEffects","net.minecraft.world.effect.MobEffects"),"field_5925","NIGHT_VISION");
        Object existing;
        Map<Object,Object> legacyEffects=null;
        if(legacy){Object raw=get(player,"field_11913","statusEffects","activePotionsMap");if(!(raw instanceof Map))return;legacyEffects=(Map<Object,Object>)raw;existing=legacyEffects.get(effect);}
        else existing=call(player,new String[]{"method_6112","getStatusEffect","getEffect"},effect);
        if(existing!=null&&existing==nvOwned){Object duration=callQuiet(existing,new String[]{"method_5584","method_2453","getDuration"});if(duration instanceof Number&&((Number)duration).intValue()>230)nvOwned=null;}
        if(!state.nightvision){
            if(existing==nvOwned&&nvOwned!=null){if(legacy)legacyEffects.remove(effect);else call(player,new String[]{"method_6016","removeStatusEffect","removeEffect"},effect);}nvOwned=null;return;
        }
        if(existing!=null&&existing!=nvOwned)return;
        Object duration=existing==null?null:callQuiet(existing,new String[]{"method_5584","method_2453","getDuration"});
        if(existing==nvOwned&&duration instanceof Number&&((Number)duration).intValue()>200)return;
        Object instance=null;int best=0;
        for(Constructor<?> constructor:effectClass.getConstructors()){
            Class<?>[] types=constructor.getParameterTypes();if(types.length<3||types.length>6||!(types[0].isInstance(effect)||(types[0]==int.class&&effect instanceof Integer)))continue;
            Object[] args=new Object[types.length];args[0]=effect;args[1]=220;args[2]=0;boolean valid=true;
            for(int i=3;i<types.length;i++){if(types[i]==boolean.class)args[i]=false;else{valid=false;break;}}
            if(valid&&types.length>best){instance=constructor.newInstance(args);best=types.length;if(types.length==6)break;}
        }
        if(instance!=null){call(player,new String[]{"method_6092","method_2654","addStatusEffect","addEffect"},instance);
            nvOwned=legacy?legacyEffects.get(effect):call(player,new String[]{"method_6112","getStatusEffect","getEffect"},effect);hook("nightvision");}
    }
    private static void writeAudit(){
        if(!dirty||config==null)return;dirty=false;
        try{JsonObject json=new JsonObject();json.add("hooks",GSON.toJsonTree(new ArrayList<String>(hooks)));json.add("warnings",GSON.toJsonTree(new ArrayList<String>(warnings)));Files.createDirectories(config.getParent());Files.write(config.resolveSibling("centuria-runtime-support.json"),GSON.toJson(json).getBytes(StandardCharsets.UTF_8));}catch(Exception ignored){}
    }
    public static boolean pausePaint(Object screen,Object graphics,int x,int y,float delta){return RuntimePauseMenu.paint(screen,graphics,x,y);}
    public static void pauseMenu(Object screen){try{RuntimeUi.pauseButton(screen);}catch(Throwable failure){warn("pause-menu",failure);}}
    public static boolean legacyClick(Object screen,Object button){return RuntimeUi.legacyClick(screen,button);}
    public static Class<?> type(String... names){for(String name:names)try{return Class.forName(name,false,RuntimeHooks.class.getClassLoader());}catch(ClassNotFoundException ignored){}return null;}
    private static Field findField(Class<?> type,String[] names){
        MemberCache cache=members.get(type);LookupKey key=new LookupKey(names,null);
        Optional<Field> known=cache.fields.get(key);if(known!=null)return known.orElse(null);
        for(String name:names)for(Class<?> current=type;current!=null;current=current.getSuperclass())try{
            Field found=current.getDeclaredField(name);found.setAccessible(true);remember(cache.fields,key,Optional.of(found));return found;
        }catch(NoSuchFieldException ignored){}
        remember(cache.fields,key,Optional.<Field>empty());return null;
    }
    public static Field field(Object object,String... names)throws NoSuchFieldException{
        if(object==null)throw new NoSuchFieldException("null target");
        Class<?> type=object instanceof Class?(Class<?>)object:object.getClass();
        Field found=findField(type,names);if(found!=null)return found;
        throw new NoSuchFieldException(type.getName()+Arrays.toString(names));
    }
    public static Object get(Object target,String... names){
        if(target==null)return null;
        try{Class<?> type=target instanceof Class?(Class<?>)target:target.getClass();Field found=findField(type,names);return found==null?null:found.get(target instanceof Class?null:target);}
        catch(Exception ignored){return null;}
    }
    private static boolean accepts(Class<?> type,Object value){if(value==null)return !type.isPrimitive();if(type==int.class)return value instanceof Integer;if(type==long.class)return value instanceof Long;if(type==boolean.class)return value instanceof Boolean;if(type==float.class)return value instanceof Float;if(type==double.class)return value instanceof Double;return type.isInstance(value);}
    private static Method findMethod(Class<?> type,String[] names,Object[] args){
        MemberCache cache=members.get(type);LookupKey key=new LookupKey(names,args);
        Optional<Method> known=cache.methods.get(key);if(known!=null)return known.orElse(null);
        for(String name:names)for(Class<?> current=type;current!=null;current=current.getSuperclass())for(Method method:current.getDeclaredMethods()){
            if(!method.getName().equals(name)||method.getParameterTypes().length!=args.length)continue;
            Class<?>[] parameters=method.getParameterTypes();
            boolean valid=true;for(int i=0;i<args.length;i++)valid&=accepts(parameters[i],args[i]);
            if(valid){method.setAccessible(true);remember(cache.methods,key,Optional.of(method));return method;}
        }
        // Modern Minecraft text APIs implement getString() as an interface default.
        // getDeclaredMethods() on the concrete class does not include it.
        for(String name:names)for(Method method:type.getMethods()){
            if(!method.getName().equals(name)||method.getParameterTypes().length!=args.length)continue;
            Class<?>[] parameters=method.getParameterTypes();boolean valid=true;
            for(int i=0;i<args.length;i++)valid&=accepts(parameters[i],args[i]);
            if(valid){method.setAccessible(true);remember(cache.methods,key,Optional.of(method));return method;}
        }
        remember(cache.methods,key,Optional.<Method>empty());return null;
    }
    public static Method method(Class<?> type,String[] names,Object... args)throws NoSuchMethodException{
        Method found=findMethod(type,names,args);if(found!=null)return found;
        throw new NoSuchMethodException(type+Arrays.toString(names));
    }
    public static Object call(Object target,String[] names,Object... args)throws Exception{
        if(target==null)throw new NoSuchMethodException("null target");
        Class<?> type=target instanceof Class?(Class<?>)target:target.getClass();
        return method(type,names,args).invoke(target instanceof Class?null:target,args);
    }
    public static Object callQuiet(Object target,String[] names,Object... args){
        if(target==null)return null;
        try{
            Class<?> type=target instanceof Class?(Class<?>)target:target.getClass();
            Method found=findMethod(type,names,args);
            return found==null?null:found.invoke(target instanceof Class?null:target,args);
        }catch(Exception unavailable){return null;}
    }
    static boolean hasMethod(Class<?> type,String name,int count){
        MemberCache cache=members.get(type);String key=name+"#"+count;
        Boolean known=cache.arities.get(key);if(known!=null)return known.booleanValue();
        for(Method method:type.getDeclaredMethods())if(method.getName().equals(name)&&method.getParameterTypes().length==count){
            remember(cache.arities,key,Boolean.TRUE);return true;
        }
        remember(cache.arities,key,Boolean.FALSE);return false;
    }
}
