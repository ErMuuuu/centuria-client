package dev.freebuff.runtime;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import org.objectweb.asm.*;

/** Real Minecraft slider input, keyboard adjustment and narration across mapped/official APIs. */
final class WorkshopSlider implements Opcodes {
    private static Class<?> generated;
    static Object create(Object screen,Object owner,String key,int x,int y,int w,int h,double value)throws Exception{
        if(generated==null)generated=generate();
        Object widget=generated.getConstructor(Object.class,String.class,int.class,int.class,int.class,int.class,Object.class,double.class).newInstance(owner,key,x,y,w,h,RuntimeUi.text(key),value);
        RuntimeHooks.call(screen,new String[]{"addDrawableChild","addRenderableWidget","method_37063"},widget);RuntimeWorkbench.sliderMessage(widget);return widget;
    }
    static double value(Object widget){Object v=RuntimeHooks.get(widget,"value","field_22753");return v instanceof Number?((Number)v).doubleValue():0;}
    private static Class<?> generate()throws Exception{
        Class<?> base=RuntimeHooks.type("net.minecraft.class_357","net.minecraft.client.gui.widget.SliderWidget","net.minecraft.client.gui.components.AbstractSliderButton");
        Constructor<?> constructor=null;for(Constructor<?> c:base.getDeclaredConstructors()){Class<?>[] a=c.getParameterTypes();if(a.length==6&&a[0]==int.class&&a[4]!=int.class&&a[5]==double.class){constructor=c;break;}}
        if(constructor==null)throw new NoSuchMethodException("Minecraft slider constructor");
        String parent=Type.getInternalName(base),name="dev/freebuff/runtime/generated/WorkshopSlider";ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS|ClassWriter.COMPUTE_FRAMES);writer.visit(V1_8,ACC_PUBLIC,name,null,parent,null);
        writer.visitField(ACC_PUBLIC,"centuriaOwner","Ljava/lang/Object;",null,null).visitEnd();writer.visitField(ACC_PUBLIC,"centuriaSetting","Ljava/lang/String;",null,null).visitEnd();
        MethodVisitor mv=writer.visitMethod(ACC_PUBLIC,"<init>","(Ljava/lang/Object;Ljava/lang/String;IIIILjava/lang/Object;D)V",null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);for(int n=3;n<=6;n++)mv.visitVarInsn(ILOAD,n);mv.visitVarInsn(ALOAD,7);mv.visitTypeInsn(CHECKCAST,Type.getInternalName(constructor.getParameterTypes()[4]));mv.visitVarInsn(DLOAD,8);mv.visitMethodInsn(INVOKESPECIAL,parent,"<init>",Type.getConstructorDescriptor(constructor),false);
        mv.visitVarInsn(ALOAD,0);mv.visitVarInsn(ALOAD,1);mv.visitFieldInsn(PUTFIELD,name,"centuriaOwner","Ljava/lang/Object;");mv.visitVarInsn(ALOAD,0);mv.visitVarInsn(ALOAD,2);mv.visitFieldInsn(PUTFIELD,name,"centuriaSetting","Ljava/lang/String;");mv.visitInsn(RETURN);mv.visitMaxs(0,0);mv.visitEnd();
        for(String[] pair:new String[][]{{"applyValue","method_25344","sliderApplied"},{"updateMessage","method_25346","sliderMessage"}}){Method found=null;for(Class<?> c=base;c!=null&&found==null;c=c.getSuperclass())for(Method m:c.getDeclaredMethods())if((m.getName().equals(pair[0])||m.getName().equals(pair[1]))&&m.getParameterTypes().length==0)found=m;
            if(found==null)throw new NoSuchMethodException(pair[0]);mv=writer.visitMethod(ACC_PUBLIC,found.getName(),"()V",null,null);mv.visitCode();mv.visitVarInsn(ALOAD,0);mv.visitMethodInsn(INVOKESTATIC,"dev/freebuff/runtime/RuntimeWorkbench",pair[2],"(Ljava/lang/Object;)V",false);mv.visitInsn(RETURN);mv.visitMaxs(0,0);mv.visitEnd();}
        writer.visitEnd();final byte[] bytes=writer.toByteArray();return new ClassLoader(base.getClassLoader()){Class<?> define(){return defineClass(null,bytes,0,bytes.length);}}.define();
    }
}
