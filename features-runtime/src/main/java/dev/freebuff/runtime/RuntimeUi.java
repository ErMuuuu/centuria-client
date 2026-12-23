package dev.freebuff.runtime;

import java.lang.reflect.*;
import java.lang.ref.WeakReference;
import java.util.*;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;

/** A vanilla widget screen generated against the Screen API actually present. */
public final class RuntimeUi implements Opcodes {
    private static final Map<Object,Map<Object,Runnable>> legacyActions=new WeakHashMap<Object,Map<Object,Runnable>>();
    private static Class<?> generated;
    private static final ThreadLocal<String> requestedTitle=new ThreadLocal<String>();
    private static boolean customPainting;
    private static final class MenuState {boolean bindings,mods,updates,hud,skin;int page;String waiting,message="";}
    private static final Map<Object,MenuState> menus=new WeakHashMap<Object,MenuState>();
    private static MenuState menu(Object screen){MenuState state=menus.get(screen);if(state==null){state=new MenuState();menus.put(screen,state);}return state;}
    private static final Map<Object,Object[]> controls=new WeakHashMap<Object,Object[]>();
    private static final String[] FLAGS={"freelook","zoom","toggleSprint","toggleSneak","fullbright","nightvision","nohurtcam"};
    private static final String[] TITLES={"Freelook","Zoom","Toggle Sprint","Toggle Sneak","Fullbright","Night Vision","No Hurt Cam"};
    private static final String[] HINTS={"Hold Right Alt","Hold C","Press your sprint key","Press your sneak key","Brighter dark areas","Clear low-light vision","Steady damage camera"};
    private static final String[] HINTS_TR={"Sağ Alt basılı tut","C basılı tut","Koşma tuşuna bas","Eğilme tuşuna bas","Karanlık alanları aydınlat","Düşük ışıkta net görüş","Hasarda sabit kamera"};
    private static final Field[] FLAG_FIELDS=flags();
    private static Field[] flags(){try{Field[] result=new Field[FLAGS.length];for(int i=0;i<result.length;i++)result[i]=RuntimeHooks.State.class.getField(FLAGS[i]);return result;}catch(Exception failure){throw new ExceptionInInitializerError(failure);}}
    private RuntimeUi(){}
    public static void pauseButton(final Object parent)throws Exception{
        if(!RuntimeHooks.legacy){RuntimePauseMenu.prepare(parent);return;}
        fallbackPauseButton(parent);
    }
    static void fallbackPauseButton(final Object parent)throws Exception{
        Object w=RuntimeHooks.get(parent,"field_22789","field_1230","width");Object h=RuntimeHooks.get(parent,"field_22790","field_1231","height");
        if(!(w instanceof Number)||!(h instanceof Number))return;
        int width=((Number)w).intValue(),height=((Number)h).intValue();
        int y=Math.min(height-24,height/2+78);final WeakReference<Object> owner=new WeakReference<Object>(parent);
        button(parent,32000,width/2-102,y,204,20,"Centuria Features",new Runnable(){public void run(){try{Object screen=owner.get();if(screen!=null)openFeatures(screen);}catch(Throwable failure){RuntimeHooks.warn("features-screen",failure);}}});
    }
    public static boolean openQuick(){
        if(RuntimeHooks.legacy||RuntimeHooks.player==null||RuntimeHud.screen()!=null)return false;
        try{openFeatures(null);return true;}catch(Exception failure){RuntimeHooks.warn("quick-panel",failure);return false;}
    }
    static void openHudEditorFor(Object parent,String id)throws Exception{if(generated==null)generated=screenClass();Object screen=generated.getConstructor(Object.class).newInstance(parent);menu(screen).hud=true;RuntimeHudEditor.selectInitial(screen,id);open(screen);}
    static boolean hudEditing(){MenuState state=menus.get(RuntimeHud.screen());return state!=null&&state.hud;}
    static void openHudEditor(Object parent)throws Exception{
        if(generated==null)generated=screenClass();Object screen=generated.getConstructor(Object.class).newInstance(parent);menu(screen).hud=true;open(screen);
    }
    static void openFeatures(Object parent)throws Exception{
        if(generated==null)generated=screenClass();Object screen=generated.getConstructor(Object.class).newInstance(parent);open(screen);
    }
    static void openSkinStudio(Object parent)throws Exception{if(generated==null)generated=screenClass();Object screen;requestedTitle.set("Skin Studio");try{screen=generated.getConstructor(Object.class).newInstance(parent);}finally{requestedTitle.remove();}menu(screen).skin=true;RuntimeSkinStudio.configure(screen);open(screen);}
    static void openUpdates(Object parent){
        try{if(generated==null)generated=screenClass();Object screen=generated.getConstructor(Object.class).newInstance(parent);menu(screen).updates=true;open(screen);}
        catch(Exception unavailable){RuntimeHooks.warn("pause-update-log",unavailable);}
    }
    static void openMods(Object parent){
        try{
            Class<?> modMenu=RuntimeHooks.type("com.terraformersmc.modmenu.gui.ModsScreen");
            if(modMenu!=null){for(Constructor<?> c:modMenu.getConstructors())if(c.getParameterTypes().length==1&&c.getParameterTypes()[0].isInstance(parent)){open(c.newInstance(parent));return;}}
            if(generated==null)generated=screenClass();Object screen=generated.getConstructor(Object.class).newInstance(parent);menu(screen).mods=true;open(screen);
        }catch(Throwable failure){RuntimeHooks.warn("mods-screen",failure);}
    }
    public static void populate(final Object screen){
        try{
            if(menu(screen).skin){RuntimeSkinStudio.populate(screen);return;}
            if(menu(screen).hud){RuntimeHudEditor.populate(screen);return;}
            if(menu(screen).updates){populateUpdates(screen);return;}
            if(menu(screen).mods){populateMods(screen);return;}
            if(!RuntimeHooks.legacy){RuntimeWorkbench.populate(screen);return;}
            legacyActions.remove(screen);
            int width=((Number)RuntimeHooks.get(screen,"field_22789","field_1230","width")).intValue();
            int height=((Number)RuntimeHooks.get(screen,"field_22790","field_1231","height")).intValue();
            FeatureMenuLayout layout=new FeatureMenuLayout(width,height);
            final MenuState state=menu(screen);Object[] widgets=new Object[11];controls.put(screen,widgets);
            for(int i=0;i<FLAGS.length;i++){
                final String flag=FLAGS[i],caption=TITLES[i];final Object[] holder=new Object[1];
                int x=layout.x(i),y=layout.y(i);
                holder[0]=button(screen,32100+i,x,y,layout.cardWidth,layout.cardHeight,(state.bindings?caption+": "+RuntimeBindings.label(flag):customPainting?accessible(flag,caption):label(flag,caption)),new Runnable(){public void run(){if(state.bindings){state.waiting=flag;state.message="";return;}RuntimeHooks.toggle(flag);try{message(holder[0],customPainting?accessible(flag,caption):label(flag,caption));}catch(Exception failure){RuntimeHooks.warn("button-label",failure);}}});
                widgets[i]=holder[0];
            }
            final WeakReference<Object> owner=new WeakReference<Object>(screen);
            if(!RuntimeHooks.legacy)widgets[10]=button(screen,32203,layout.x(7),layout.y(7),layout.cardWidth,layout.cardHeight,tr()?"HUD düzenleyicisi":"HUD editor",new Runnable(){public void run(){try{Object value=owner.get();if(value!=null){state.waiting=null;state.message="";openHudEditor(value);}}catch(Exception failure){RuntimeHooks.warn("hud-editor-open",failure);}}});
            widgets[7]=button(screen,32200,layout.left+layout.width-104,layout.footerY,92,24,tr()?"Tamam":"Done",new Runnable(){public void run(){Object value=owner.get();if(value!=null)back(value);}});
            widgets[8]=button(screen,32201,layout.left+12,layout.footerY,100,24,state.bindings?(tr()?"Özellikler":"Features"):(tr()?"Tuşlar":"Keybinds"),new Runnable(){public void run(){state.bindings=!state.bindings;state.waiting=null;state.message="";rebuild(screen);}});
            if(state.bindings)widgets[9]=button(screen,32202,layout.left+118,layout.footerY,52,24,tr()?"Sıfırla":"Reset",new Runnable(){public void run(){try{RuntimeBindings.reset();state.waiting=null;state.message=tr()?"Varsayılan tuşlar geri yüklendi.":"Default keys restored.";}catch(Exception failure){state.message=tr()?"Tuşlar kaydedilemedi.":"Could not save keys.";}}});

        }catch(Throwable failure){RuntimeHooks.warn("features-controls",failure);}
    }
    private static String label(String flag,String title)throws Exception{return title+": "+(enabled(flag)?"ON":"OFF");}
    private static boolean enabled(String flag)throws Exception{return FLAG_FIELDS[Arrays.asList(FLAGS).indexOf(flag)].getBoolean(RuntimeHooks.state);}
    private static String accessible(String flag,String title)throws Exception{int index=Arrays.asList(FLAGS).indexOf(flag);return title+": "+(enabled(flag)?(tr()?"Açık":"On"):(tr()?"Kapalı":"Off"))+". "+hint(index);}
    static boolean tr(){Object lang=RuntimeHooks.get(RuntimeHooks.options,"language","languageCode","field_1883","field_950");return lang instanceof String&&((String)lang).startsWith("tr");}
    private static String hint(int index){if(index==0||index==1)return (tr()?"Basılı tut: ":"Hold ")+RuntimeBindings.label(FLAGS[index]);if(index>=4&&RuntimeBindings.assigned(FLAGS[index]))return RuntimeBindings.label(FLAGS[index])+ (tr()?" ile aç/kapat":" to toggle");return (tr()?HINTS_TR:HINTS)[index];}

    static Object text(String value)throws Exception{
        Class<?> type=RuntimeHooks.type("net.minecraft.class_2561","net.minecraft.text.Text","net.minecraft.network.chat.Component");
        if(type==null)return value;
        Object result=RuntimeHooks.callQuiet(type,new String[]{"method_43470","literal"},value);
        if(result==null){Class<?> literal=RuntimeHooks.type("net.minecraft.class_2585","net.minecraft.text.LiteralText","net.minecraft.network.chat.TextComponent");if(literal!=null)result=literal.getConstructor(String.class).newInstance(value);}
        if(result==null)throw new ReflectiveOperationException("No literal text factory");return result;
    }
    public static Object title(){try{return text(requestedTitle.get()==null?"Client Features":requestedTitle.get());}catch(Exception failure){throw new IllegalStateException(failure);}}
    static Object button(Object screen,int id,int x,int y,int width,int height,String label,final Runnable action)throws Exception{
        Class<?> type=RuntimeHooks.legacy?RuntimeHooks.type("net.minecraft.class_356","net.minecraft.client.gui.widget.ButtonWidget"):RuntimeHooks.type("net.minecraft.class_4185","net.minecraft.client.gui.widget.ButtonWidget","net.minecraft.client.gui.components.Button");
        if(type==null)throw new ClassNotFoundException("Minecraft button widget");
        Object button=null;
        if(RuntimeHooks.legacy){
            button=type.getConstructor(int.class,int.class,int.class,int.class,int.class,String.class).newInstance(id,x,y,width,height,label);
            Object buttons=RuntimeHooks.get(screen,"field_1232","buttons","buttonList");if(!(buttons instanceof List))throw new ReflectiveOperationException("Legacy button list");
            @SuppressWarnings("unchecked") List<Object> list=(List<Object>)buttons;list.add(button);
            Map<Object,Runnable> actions=legacyActions.get(screen);if(actions==null){actions=new WeakHashMap<Object,Runnable>();legacyActions.put(screen,actions);}actions.put(button,action);
        }else{
            Object title=text(label);
            for(Method factory:type.getDeclaredMethods()){
                Class<?>[] args=factory.getParameterTypes();
                if(!Modifier.isStatic(factory.getModifiers())||args.length!=2||!args[0].isInstance(title)||!args[1].isInterface())continue;
                Object callback=Proxy.newProxyInstance(args[1].getClassLoader(),new Class[]{args[1]},new InvocationHandler(){public Object invoke(Object proxy,Method method,Object[] values){
                    if(method.getDeclaringClass()==Object.class){if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);if(method.getName().equals("equals"))return proxy==values[0];return "Centuria button";}
                    action.run();return null;
                }});
                factory.setAccessible(true);Object builder=factory.invoke(null,title,callback);
                if(builder==null)continue;
                Method dimensions=null,build=null;
                for(Method m:builder.getClass().getDeclaredMethods()){
                    Class<?>[] p=m.getParameterTypes();if(p.length==4&&p[0]==int.class&&p[1]==int.class&&p[2]==int.class&&p[3]==int.class)dimensions=m;
                    if(p.length==0&&type.isAssignableFrom(m.getReturnType()))build=m;
                }
                if(dimensions==null||build==null)continue;
                dimensions.setAccessible(true);dimensions.invoke(builder,x,y,width,height);build.setAccessible(true);button=build.invoke(builder);break;
            }
            if(button==null)for(Constructor<?> constructor:type.getDeclaredConstructors()){
                Class<?>[] parameters=constructor.getParameterTypes();
                if(parameters.length!=6||parameters[0]!=int.class||parameters[1]!=int.class||parameters[2]!=int.class||parameters[3]!=int.class||!parameters[5].isInterface())continue;
                Object caption=parameters[4]==String.class?label:title;if(!parameters[4].isInstance(caption))continue;
                Object callback=Proxy.newProxyInstance(parameters[5].getClassLoader(),new Class[]{parameters[5]},new InvocationHandler(){public Object invoke(Object proxy,Method method,Object[] values){
                    if(method.getDeclaringClass()==Object.class){if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);if(method.getName().equals("equals"))return proxy==values[0];return "Centuria button";}
                    action.run();return null;
                }});
                constructor.setAccessible(true);button=constructor.newInstance(x,y,width,height,caption,callback);break;
            }
            if(button==null)throw new ReflectiveOperationException("Minecraft button factory");
            try{RuntimeHooks.call(screen,new String[]{"method_37063","method_25411","addDrawableChild","addRenderableWidget","addButton"},button);}
            catch(NoSuchMethodException olderScreen){Object raw=RuntimeHooks.get(screen,"field_22786","buttons");if(!(raw instanceof List))throw olderScreen;@SuppressWarnings("unchecked") List<Object> buttons=(List<Object>)raw;buttons.add(button);Object children=RuntimeHooks.get(screen,"field_22787","children");if(children instanceof List){@SuppressWarnings("unchecked") List<Object> list=(List<Object>)children;list.add(button);}}
        }
        return button;
    }
    static void message(Object button,String value)throws Exception{
        if(RuntimeHooks.legacy)RuntimeHooks.field(button,"field_1053","message","displayString").set(button,value);
        else RuntimeHooks.call(button,new String[]{"method_25355","setMessage"},text(value));
    }
    public static boolean legacyClick(Object screen,Object button){Map<Object,Runnable> actions=legacyActions.get(screen);if(actions==null)return false;Runnable action=actions.get(button);if(action==null)return false;action.run();return true;}
    public static void back(Object screen){try{if(menu(screen).skin&&!RuntimeSkinStudio.finish(screen))return;if(menu(screen).hud&&!RuntimeHudEditor.finish(screen))return;if(!RuntimeWorkbench.finish(screen))return;Object parent=screen.getClass().getField("centuriaParent").get(screen);legacyActions.remove(screen);controls.remove(screen);menus.remove(screen);open(parent);}catch(Exception failure){RuntimeHooks.warn("screen-back",failure);}}
    private static void open(Object screen)throws Exception{
        try{RuntimeHooks.call(RuntimeHooks.client,new String[]{"method_1507","method_2928","setScreen","displayGuiScreen"},screen);}
        catch(NoSuchMethodException shifted){RuntimeHooks.call(RuntimeHooks.get(RuntimeHooks.client,"gui"),new String[]{"setScreen"},screen);}
    }
    private static Class<?> screenClass()throws Exception{
        Class<?> base=RuntimeHooks.legacy?RuntimeHooks.type("net.minecraft.class_388","net.minecraft.client.gui.screen.Screen"):RuntimeHooks.type("net.minecraft.class_437","net.minecraft.client.gui.screen.Screen","net.minecraft.client.gui.screens.Screen");
        if(base==null)throw new ClassNotFoundException("Minecraft screen");
        String parent=Type.getInternalName(base),name="dev/freebuff/runtime/generated/FeaturesScreen";
        Constructor<?> constructor=null;for(Constructor<?> candidate:base.getDeclaredConstructors())if(candidate.getParameterTypes().length==(RuntimeHooks.legacy?0:1)){constructor=candidate;break;}
        if(constructor==null)throw new NoSuchMethodException("Screen constructor");
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS|ClassWriter.COMPUTE_FRAMES);writer.visit(V1_8,ACC_PUBLIC,name,null,parent,null);
        writer.visitField(ACC_PUBLIC,"centuriaParent","Ljava/lang/Object;",null,null).visitEnd();
        MethodVisitor mv=writer.visitMethod(ACC_PUBLIC,"<init>","(Ljava/lang/Object;)V",null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);
        if(!RuntimeHooks.legacy){mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeUi","title","()Ljava/lang/Object;",false);mv.visitTypeInsn(CHECKCAST,Type.getInternalName(constructor.getParameterTypes()[0]));}
        mv.visitMethodInsn(INVOKESPECIAL,parent,"<init>",Type.getConstructorDescriptor(constructor),false);mv.visitVarInsn(ALOAD,0);mv.visitVarInsn(ALOAD,1);mv.visitFieldInsn(PUTFIELD,name,"centuriaParent","Ljava/lang/Object;");mv.visitInsn(RETURN);mv.visitMaxs(0,0);mv.visitEnd();
        String init=RuntimeHooks.method(base,new String[]{"init","method_25426","method_1044"}).getName();
        mv=writer.visitMethod(ACC_PUBLIC,init,"()V",null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeUi","populate","(Ljava/lang/Object;)V",false);mv.visitInsn(RETURN);mv.visitMaxs(0,0);mv.visitEnd();
        if(RuntimeHooks.legacy){Class<?> button=RuntimeHooks.type("net.minecraft.class_356","net.minecraft.client.gui.widget.ButtonWidget");String click=RuntimeHooks.method(base,new String[]{"method_1027","buttonClicked"},new Object[]{null}).getName();
            mv=writer.visitMethod(ACC_PUBLIC,click,"(L"+Type.getInternalName(button)+";)V",null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);mv.visitVarInsn(ALOAD,1);mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeHooks","legacyClick","(Ljava/lang/Object;Ljava/lang/Object;)Z",false);mv.visitInsn(POP);mv.visitInsn(RETURN);mv.visitMaxs(0,0);mv.visitEnd();
        }else{
            String close=RuntimeHooks.method(base,new String[]{"onClose","close","method_25419"}).getName();
            mv=writer.visitMethod(ACC_PUBLIC,close,"()V",null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeUi","back","(Ljava/lang/Object;)V",false);mv.visitInsn(RETURN);mv.visitMaxs(0,0);mv.visitEnd();
        }
        // Match the render API actually provided, including 26.3 extraction and DrawContext.
        Method render=null;for(Class<?> c=base;c!=null&&render==null;c=c.getSuperclass())for(Method m:c.getDeclaredMethods()){
            Class<?>[] a=m.getParameterTypes();if(Modifier.isFinal(m.getModifiers())||Modifier.isStatic(m.getModifiers())||m.getReturnType()!=void.class)continue;
            if(!Arrays.asList("render","method_25394","extractRenderState").contains(m.getName()))continue;
            if(a.length==4&&!a[0].isPrimitive()&&a[1]==int.class&&a[2]==int.class&&a[3]==float.class){render=m;break;}
        }
        customPainting=render!=null;
        if(render!=null){String descriptor=Type.getMethodDescriptor(render);mv=writer.visitMethod(ACC_PUBLIC,render.getName(),descriptor,null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);mv.visitVarInsn(ALOAD,1);mv.visitVarInsn(ILOAD,2);mv.visitVarInsn(ILOAD,3);mv.visitVarInsn(FLOAD,4);mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeUi","paint","(Ljava/lang/Object;Ljava/lang/Object;IIF)Z",false);org.objectweb.asm.Label fallback=new org.objectweb.asm.Label();mv.visitJumpInsn(IFEQ,fallback);mv.visitInsn(RETURN);mv.visitLabel(fallback);mv.visitVarInsn(ALOAD,0);mv.visitVarInsn(ALOAD,1);mv.visitVarInsn(ILOAD,2);mv.visitVarInsn(ILOAD,3);mv.visitVarInsn(FLOAD,4);mv.visitMethodInsn(INVOKESPECIAL,parent,render.getName(),descriptor,false);mv.visitInsn(RETURN);mv.visitMaxs(0,0);mv.visitEnd();}
        Method keyHandler=null;List<Method> keyCandidates=new ArrayList<Method>(Arrays.asList(base.getMethods()));for(Class<?> c=base;c!=null;c=c.getSuperclass())keyCandidates.addAll(Arrays.asList(c.getDeclaredMethods()));for(Method m:keyCandidates){
            Class<?>[] a=m.getParameterTypes();if(!Arrays.asList("keyPressed","method_25404","keyTyped","method_1028").contains(m.getName())||Modifier.isFinal(m.getModifiers()))continue;
            if(m.getReturnType()==boolean.class&&(a.length==1&&!a[0].isPrimitive()||Arrays.equals(a,new Class[]{int.class,int.class,int.class})))keyHandler=m;
            if(RuntimeHooks.legacy&&m.getReturnType()==void.class&&Arrays.equals(a,new Class[]{char.class,int.class}))keyHandler=m;
        }
        if(keyHandler!=null){Class<?>[] a=keyHandler.getParameterTypes();String desc=Type.getMethodDescriptor(keyHandler);boolean bool=keyHandler.getReturnType()==boolean.class;mv=writer.visitMethod(ACC_PUBLIC,keyHandler.getName(),desc,null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);
            if(a.length==1){mv.visitVarInsn(ALOAD,1);mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeUi","eventKey","(Ljava/lang/Object;)I",false);}else mv.visitVarInsn(ILOAD,RuntimeHooks.legacy?2:1);
            mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeUi","capture","(Ljava/lang/Object;I)Z",false);org.objectweb.asm.Label normal=new org.objectweb.asm.Label();mv.visitJumpInsn(IFEQ,normal);if(bool){mv.visitInsn(ICONST_1);mv.visitInsn(IRETURN);}else mv.visitInsn(RETURN);mv.visitLabel(normal);mv.visitVarInsn(ALOAD,0);for(int i=0;i<a.length;i++)mv.visitVarInsn(a[i].isPrimitive()?ILOAD:ALOAD,i+1);mv.visitMethodInsn(INVOKESPECIAL,parent,keyHandler.getName(),desc,false);mv.visitInsn(bool?IRETURN:RETURN);mv.visitMaxs(0,0);mv.visitEnd();}
        if(!RuntimeHooks.legacy)for(Method scroll:base.getMethods())if(Arrays.asList("mouseScrolled","method_25401").contains(scroll.getName())&&Arrays.equals(scroll.getParameterTypes(),new Class[]{double.class,double.class,double.class,double.class})&&scroll.getReturnType()==boolean.class){
            String desc=Type.getMethodDescriptor(scroll);mv=writer.visitMethod(ACC_PUBLIC,scroll.getName(),desc,null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);mv.visitVarInsn(DLOAD,1);mv.visitVarInsn(DLOAD,3);mv.visitVarInsn(DLOAD,7);mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeWorkbench","scroll","(Ljava/lang/Object;DDD)Z",false);org.objectweb.asm.Label fallback=new org.objectweb.asm.Label();mv.visitJumpInsn(IFEQ,fallback);mv.visitInsn(ICONST_1);mv.visitInsn(IRETURN);mv.visitLabel(fallback);mv.visitVarInsn(ALOAD,0);for(int n=1;n<=7;n+=2)mv.visitVarInsn(DLOAD,n);mv.visitMethodInsn(INVOKESPECIAL,parent,scroll.getName(),desc,false);mv.visitInsn(IRETURN);mv.visitMaxs(0,0);mv.visitEnd();break;
        }
        writer.visitEnd();return new ScreenLoader(base.getClassLoader()).define(writer.toByteArray());
    }

    /** Paint the card surface; vanilla widgets still own input, focus and narration. */
    public static boolean paint(Object screen,Object graphics,int mouseX,int mouseY,float delta){
        try{
            if(graphics==null)return false;
            if(menu(screen).skin)return RuntimeSkinStudio.paint(screen,graphics,mouseX,mouseY);
            if(menu(screen).hud)return RuntimeHudEditor.paint(screen,graphics,mouseX,mouseY);
            if(menu(screen).updates)return paintUpdates(screen,graphics,mouseX,mouseY);
            if(menu(screen).mods)return paintMods(screen,graphics,mouseX,mouseY);
            if(!RuntimeHooks.legacy)return RuntimeWorkbench.paint(screen,graphics,mouseX,mouseY,delta);
            int w=((Number)RuntimeHooks.get(screen,"field_22789","field_1230","width")).intValue(),h=((Number)RuntimeHooks.get(screen,"field_22790","field_1231","height")).intValue();
            Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793","field_1229");
            if(font==null)font=RuntimeHooks.get(RuntimeHooks.client,"font","textRenderer","field_1772","field_3814");
            Painter p=PAINTERS.get(graphics.getClass());if(!p.valid()||font==null)return false;
            FeatureMenuLayout l=new FeatureMenuLayout(w,h);Object[] widgets=controls.get(screen);boolean tur=tr();MenuState state=menu(screen);
            p.fill(graphics,0,0,w,h,0xA5101419);p.fill(graphics,l.left+2,l.top+3,l.left+l.width+2,l.top+l.height+3,0x60000000);
            p.fill(graphics,l.left,l.top,l.left+l.width,l.top+l.height,0xF0181D23);p.fill(graphics,l.left,l.top,l.left+3,l.top+l.height,0xFFC3A878);
            p.text(graphics,font,"CENTURIA",l.left+14,l.top+12,0xFFC3A878);
            if(h>=260){p.text(graphics,font,state.bindings?(tur?"Tuş atamaları":"Keybinds"):(tur?"Client özellikleri":"Client Features"),l.left+14,l.top+28,0xFFF3F4F6);p.text(graphics,font,!state.message.isEmpty()?state.message:state.bindings?(state.waiting==null?(tur?"Bir özellik seç, ardından yeni tuşuna bas.":"Choose a feature, then press its new key."):(tur?"Yeni tuşa bas · Esc: iptal · Backspace: kaldır":"Press a key · Esc: cancel · Backspace: clear")):(tur?"Oyununu kendine göre ayarla.":"Make the game feel like yours."),l.left+14,l.top+43,0xFF929EAC);}
            else p.text(graphics,font,tur?"Özellikler":"Features",l.left+14,l.top+26,0xFFF3F4F6);
            for(int i=0;i<FLAGS.length;i++){
                int x=l.x(i),y=l.y(i);boolean on=enabled(FLAGS[i]),hover=mouseX>=x&&mouseX<x+l.cardWidth&&mouseY>=y&&mouseY<y+l.cardHeight;
                boolean focus=widgets!=null&&widgets[i]!=null&&Boolean.TRUE.equals(RuntimeHooks.callQuiet(widgets[i],new String[]{"isFocused","method_25370"}));
                p.fill(graphics,x,y,x+l.cardWidth,y+l.cardHeight,hover?0xFF303944:0xFF242C35);
                if(hover||focus||FLAGS[i].equals(state.waiting)){int color=focus||FLAGS[i].equals(state.waiting)?0xFFC3A878:0xFF687788;p.fill(graphics,x,y,x+l.cardWidth,y+1,color);p.fill(graphics,x,y,x+1,y+l.cardHeight,color);p.fill(graphics,x+l.cardWidth-1,y,x+l.cardWidth,y+l.cardHeight,color);p.fill(graphics,x,y+l.cardHeight-1,x+l.cardWidth,y+l.cardHeight,color);}
                p.fill(graphics,x+1,y+1,x+3,y+l.cardHeight-1,on?0xFFC3A878:0xFF465261);
                int ty=y+(l.cardHeight>=40?10:Math.max(3,(l.cardHeight-8)/2));
                p.text(graphics,font,p.fit(font,TITLES[i],l.cardWidth-50),x+10,ty,0xFFF0F3F6);
                if(l.cardHeight>=40)p.text(graphics,font,p.fit(font,state.bindings?(FLAGS[i].equals(state.waiting)?(tur?"Bir tuşa bas...":"Press a key..."):RuntimeBindings.label(FLAGS[i])):hint(i),l.cardWidth-18),x+10,y+28,0xFFA8B5C4);
                int tx=x+l.cardWidth-31,cy=ty+4;if(!state.bindings){p.fill(graphics,tx,cy-4,tx+21,cy+4,on?0xFFC3A878:0xFF4A5665);p.fill(graphics,on?tx+14:tx+2,cy-2,on?tx+19:tx+7,cy+2,on?0xFF1A2028:0xFFCDD6DF);}else p.text(graphics,font,FLAGS[i].equals(state.waiting)?"...":">",tx+10,ty,0xFFC3A878);
            }
            int hx=l.x(7),hy=l.y(7);boolean hudHover=mouseX>=hx&&mouseX<hx+l.cardWidth&&mouseY>=hy&&mouseY<hy+l.cardHeight;
            boolean hudFocus=widgets!=null&&Boolean.TRUE.equals(RuntimeHooks.callQuiet(widgets[10],new String[]{"isFocused","method_25370"}));
            p.fill(graphics,hx,hy,hx+l.cardWidth,hy+l.cardHeight,hudHover||hudFocus?0xB0434A54:0x90000000);
            if(hudFocus)RuntimeHud.outline(p,graphics,hx,hy,l.cardWidth,l.cardHeight,0xFFFFFFFF);
            p.text(graphics,font,p.fit(font,tur?"HUD düzenleyicisi":"HUD editor",l.cardWidth-20),hx+10,hy+Math.max(3,(l.cardHeight-8)/2),0xFFF4F6F8);
            int dx=l.left+l.width-104,dy=l.footerY;boolean over=mouseX>=dx&&mouseX<dx+92&&mouseY>=dy&&mouseY<dy+24;
            boolean focus=widgets!=null&&Boolean.TRUE.equals(RuntimeHooks.callQuiet(widgets[7],new String[]{"isFocused","method_25370"}));
            p.fill(graphics,dx,dy,dx+92,dy+24,over||focus?0xFFE1C491:0xFFC3A878);String done=tur?"Tamam":"Done";p.text(graphics,font,done,dx+(92-p.width(font,done))/2,dy+8,0xFF171C23);
            footer(p,graphics,font,l.left+12,dy,100,state.bindings?(tur?"Özellikler":"Features"):(tur?"Tuşlar":"Keybinds"),mouseX,mouseY);
            if(state.bindings)footer(p,graphics,font,l.left+118,dy,52,tur?"Sıfırla":"Reset",mouseX,mouseY);
            return true;
        }catch(Throwable failure){RuntimeHooks.warn("features-paint",failure);return false;}
    }
    private static final class ModEntry {final String name,version;ModEntry(String name,String version){this.name=name;this.version=version;}}
    private static int updateRows(int height){return Math.max(1,(height-116)/13);}
    private static void populateUpdates(final Object screen)throws Exception{
        int width=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),height=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
        final MenuState state=menu(screen);int left=(width-Math.min(520,width-24))/2,y=height-42;
        final WeakReference<Object> owner=new WeakReference<Object>(screen);
        button(screen,32500,left+12,y,64,24,tr()?"Önceki":"Previous",new Runnable(){public void run(){state.page=Math.max(0,state.page-1);}});
        button(screen,32501,left+82,y,64,24,tr()?"Sonraki":"Next",new Runnable(){public void run(){state.page++;}});
        button(screen,32502,width-left-84,y,72,24,tr()?"Geri":"Back",new Runnable(){public void run(){Object s=owner.get();if(s!=null)back(s);}});
    }
    private static boolean paintUpdates(Object screen,Object graphics,int mx,int my)throws Exception{
        int w=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),h=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
        Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");Painter p=PAINTERS.get(graphics.getClass());if(!p.valid()||font==null)return false;
        int pw=Math.min(520,w-24),left=(w-pw)/2,rows=updateRows(h);MenuState state=menu(screen);
        String[] source=tr()?new String[]{"Centuria · HUD ve hızlı panel","FPS, CPS, ping ve tuşlar için sürüklenebilir HUD.","Boyut, opaklık ve konum her paket için kaydedilir.","Sağ Shift: Client Features ve HUD düzenleyicisi.","","Centuria · Yeni duraklatma menüsü","Bulanıklık yerine yarı saydam siyah arka plan.","Üç ana işlem, beyaz Centuria logosu ve canlı karakter.","Skin Studio, etkin özellikler ve tuş bağlantıları.","","v1.0.3 · Arayüz ve performans","Play, Mods, Modpacks ve Features aynı grupta.","Account ve Settings alt bölüme taşındı.","GitHub ve güncelleme günlüğü kısayolları eklendi.","Tema geçişleri hafifletildi; azaltılmış hareket desteği.","","v1.0.2","Çevrimdışı güncelleme günlüğü ve saydam oyun menüsü.","","v1.0.1","İndirme doğrulama ve kaynak kullanımı iyileştirmeleri."}:new String[]{"Centuria · HUD and quick panel","Draggable FPS, CPS, ping and keystrokes widgets.","Per-pack position, size and opacity settings.","Right Shift: Client Features and HUD editor.","","Centuria · New pause menu","Crisp world with a translucent black background.","Three primary actions, white logo and live character.","Skin Studio, enabled features and keybinds.","","v1.0.3 · Interface and performance","Play, Mods, Modpacks and Features grouped together.","Account and Settings moved to the bottom.","GitHub and update-log shortcuts added.","Lighter theme transitions and reduced-motion support.","","v1.0.2","Offline update history and translucent game menus.","","v1.0.1","Download verification and resource-use improvements."};
        List<String> lines=new ArrayList<String>();
        for(String line:source){String remaining=line;while(p.width(font,remaining)>pw-36){int cut=remaining.lastIndexOf(' ');while(cut>0&&p.width(font,remaining.substring(0,cut))>pw-36)cut=remaining.lastIndexOf(' ',cut-1);if(cut<=0)break;lines.add(remaining.substring(0,cut));remaining=remaining.substring(cut+1);}lines.add(remaining);}
        int pages=Math.max(1,(lines.size()+rows-1)/rows);state.page=Math.min(state.page,pages-1);
        p.fill(graphics,0,0,w,h,0xA5000000);p.fill(graphics,left,14,left+pw,h-12,0xB5181B20);
        p.text(graphics,font,tr()?"GÜNCELLEME GÜNLÜĞÜ":"UPDATE LOG",left+16,29,0xFFFFFFFF);
        p.text(graphics,font,(state.page+1)+" / "+pages,left+pw-44,29,0xFF9CA4B0);
        for(int row=0;row<rows;row++){int index=state.page*rows+row;if(index>=lines.size())break;p.text(graphics,font,lines.get(index),left+16,55+row*13,0xFFDCE1E8);}
        footer(p,graphics,font,left+12,h-42,64,tr()?"Önceki":"Previous",mx,my);footer(p,graphics,font,left+82,h-42,64,tr()?"Sonraki":"Next",mx,my);footer(p,graphics,font,w-left-84,h-42,72,tr()?"Geri":"Back",mx,my);return true;
    }
    private static List<ModEntry> modEntries;
    private static List<ModEntry> installedMods(){
        if(modEntries!=null)return modEntries;
        List<ModEntry> mods=new ArrayList<ModEntry>();
        for(net.fabricmc.loader.api.ModContainer mod:net.fabricmc.loader.api.FabricLoader.getInstance().getAllMods())mods.add(new ModEntry(mod.getMetadata().getName(),mod.getMetadata().getVersion().getFriendlyString()));
        Collections.sort(mods,new Comparator<ModEntry>(){public int compare(ModEntry a,ModEntry b){return a.name.compareToIgnoreCase(b.name);}});modEntries=Collections.unmodifiableList(mods);return modEntries;
    }
    private static int modRows(int height){return Math.max(1,Math.min(7,(height-138)/30));}
    private static void populateMods(final Object screen)throws Exception{
        int width=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),height=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
        final MenuState state=menu(screen);final int pages=Math.max(1,(installedMods().size()+modRows(height)-1)/modRows(height));state.page=Math.min(state.page,pages-1);
        int panelWidth=Math.min(520,width-24),left=(width-panelWidth)/2,y=height-42;
        final WeakReference<Object> owner=new WeakReference<Object>(screen);
        Object[] widgets=new Object[3];controls.put(screen,widgets);
        widgets[0]=button(screen,32400,left+12,y,72,24,tr()?"Önceki":"Previous",new Runnable(){public void run(){state.page=Math.max(0,state.page-1);}});
        widgets[1]=button(screen,32401,left+90,y,72,24,tr()?"Sonraki":"Next",new Runnable(){public void run(){state.page=Math.min(pages-1,state.page+1);}});
        widgets[2]=button(screen,32402,left+panelWidth-104,y,92,24,tr()?"Geri":"Back",new Runnable(){public void run(){Object value=owner.get();if(value!=null)back(value);}});
    }
    private static boolean paintMods(Object screen,Object graphics,int mx,int my)throws Exception{
        int width=((Number)RuntimeHooks.get(screen,"width","field_22789")).intValue(),height=((Number)RuntimeHooks.get(screen,"height","field_22790")).intValue();
        Object font=RuntimeHooks.get(screen,"font","textRenderer","field_22793");Painter p=PAINTERS.get(graphics.getClass());if(!p.valid()||font==null)return false;
        int pw=Math.min(520,width-24),left=(width-pw)/2,rows=modRows(height);List<ModEntry> mods=installedMods();MenuState state=menu(screen);int pages=Math.max(1,(mods.size()+rows-1)/rows);
        p.fill(graphics,0,0,width,height,0xC010141A);p.fill(graphics,left,12,left+pw,height-12,0xF5191F27);p.fill(graphics,left,12,left+pw,14,0xFFC3A878);
        p.text(graphics,font,"CENTURIA",left+14,25,0xFFC3A878);p.text(graphics,font,(tr()?"Yüklü modlar":"Installed mods")+" · "+mods.size(),left+14,43,0xFFF4F5F7);
        p.text(graphics,font,(state.page+1)+" / "+pages,left+pw-58,43,0xFF9AA8B9);
        for(int row=0;row<rows;row++){int index=state.page*rows+row;if(index>=mods.size())break;ModEntry mod=mods.get(index);int y=66+row*30;p.fill(graphics,left+12,y,left+pw-12,y+26,0xFF293340);p.text(graphics,font,p.fit(font,mod.name,pw-40),left+21,y+4,0xFFE5EBF2);p.text(graphics,font,p.fit(font,mod.version,pw-40),left+21,y+15,0xFF9AA8B9);}
        footer(p,graphics,font,left+12,height-42,72,tr()?"Önceki":"Previous",mx,my);footer(p,graphics,font,left+90,height-42,72,tr()?"Sonraki":"Next",mx,my);footer(p,graphics,font,left+pw-104,height-42,92,tr()?"Geri":"Back",mx,my);return true;
    }
    private static void footer(Painter p,Object g,Object font,int x,int y,int width,String text,int mx,int my)throws Exception{p.fill(g,x,y,x+width,y+24,mx>=x&&mx<x+width&&my>=y&&my<y+24?0xFF3C4857:0xFF28323D);p.text(g,font,text,x+(width-p.width(font,text))/2,y+8,0xFFDBE2EB);}
    static void rebuild(Object screen){try{if(RuntimeHooks.legacy){Object list=RuntimeHooks.get(screen,"field_1232","buttons","buttonList");if(list instanceof List)((List<?>)list).clear();}else RuntimeHooks.call(screen,new String[]{"clearWidgets","clearChildren","method_37067"});populate(screen);}catch(Exception failure){RuntimeHooks.warn("features-rebuild",failure);}}
    public static int eventKey(Object event){Object value=RuntimeHooks.callQuiet(event,new String[]{"key","keyCode","getKey"});return value instanceof Number?((Number)value).intValue():-1;}
    public static boolean capture(Object screen,int raw){MenuState state=menu(screen);if(state.skin)return RuntimeSkinStudio.key(screen);if(state.hud)return RuntimeHudEditor.key(screen,raw);if(!RuntimeHooks.legacy&&RuntimeWorkbench.key(screen,raw))return true;if(state.waiting==null)return false;String key=RuntimeBindings.fromRaw(raw);if("KEY_ESCAPE".equals(key)){state.waiting=null;state.message="";return true;}if("KEY_BACKSPACE".equals(key)||"KEY_DELETE".equals(key))key="UNBOUND";if("zoom".equals(state.waiting)&&"KEY_LALT".equals(key)){state.message=tr()?"Sol Alt pencere değiştirmek için ayrıldı.":"Left Alt is reserved for switching windows.";return true;}if(key==null){state.message=tr()?"Bir klavye tuşu seç.":"Choose a keyboard key.";return true;}try{if(RuntimeBindings.bind(state.waiting,key)){state.waiting=null;state.message=tr()?"Tuş kaydedildi.":"Key saved.";}else state.message=tr()?"Bu tuş başka bir özelliğe atanmış.":"That key is already assigned.";}catch(Exception failure){state.message=tr()?"Tuş kaydedilemedi.":"Could not save keys.";}return true;}
    static final ClassValue<Painter> PAINTERS=new ClassValue<Painter>(){protected Painter computeValue(Class<?> type){return new Painter(type);}};
    static final class Painter {
        final Method fill,text;boolean shadows;private Method width;private Class<?> fontType;
        Painter(Class<?> type){fill=find(type,new String[]{"fill","method_25294"},new Class[]{int.class,int.class,int.class,int.class,int.class});Method found=null;
            for(Class<?> c=type;c!=null;c=c.getSuperclass())for(Method m:c.getDeclaredMethods()){Class<?>[] a=m.getParameterTypes();if(!Arrays.asList("text","drawString","drawText","method_51433").contains(m.getName())||a.length!=6||a[1]!=String.class||a[2]!=int.class||a[3]!=int.class||a[4]!=int.class||a[5]!=boolean.class)continue;m.setAccessible(true);found=m;}text=found;}
        boolean valid(){return fill!=null&&text!=null;}
        void fill(Object g,int x,int y,int right,int bottom,int color)throws Exception{fill.invoke(g,x,y,right,bottom,color);}
        void text(Object g,Object font,String text,int x,int y,int color)throws Exception{this.text.invoke(g,font,text,x,y,color,shadows);}
        int width(Object font,String value)throws Exception{if(fontType!=font.getClass()){fontType=font.getClass();width=find(fontType,new String[]{"width","getWidth","method_1727"},new Class[]{String.class});}return width==null?value.length()*6:((Number)width.invoke(font,value)).intValue();}
        String fit(Object font,String value,int available)throws Exception{if(available<=0)return "";if(width(font,value)<=available)return value;String cut=value;while(!cut.isEmpty()&&width(font,cut+"..")>available)cut=cut.substring(0,cut.length()-1);return cut.isEmpty()?"":cut+"..";}
        static Method find(Class<?> type,String[] names,Class<?>[] args){for(String name:names)for(Class<?> c=type;c!=null;c=c.getSuperclass())try{Method m=c.getDeclaredMethod(name,args);m.setAccessible(true);return m;}catch(NoSuchMethodException ignored){}return null;}
    }

    private static final class ScreenLoader extends ClassLoader{ScreenLoader(ClassLoader parent){super(parent);}Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}}
}
