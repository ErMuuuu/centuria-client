import dev.freebuff.runtime.RuntimeProxyTransform;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.net.*;
import java.util.*;
import java.util.zip.*;

/** Preserve third-party late-injection signatures, then execute transformed bytecode in the JVM. */
public final class ProxyTransformCheck implements Opcodes {
    static final String BOOT="io/netty/bootstrap/Bootstrap", FUTURE="Lio/netty/channel/ChannelFuture;";
    static final String[] ARGS={"(Ljava/net/InetAddress;I)","(Ljava/lang/String;I)","(Ljava/net/SocketAddress;)"};
    static class Loader extends ClassLoader {Loader(){super(ProxyTransformCheck.class.getClassLoader());}Class<?> define(String name,byte[] bytes){return defineClass(name,bytes,0,bytes.length);}}
    public static void main(String[] args)throws Exception{
        if(args.length==0){executableFixture();return;}
        for(int i=0;i<args.length;i+=2)try(ZipFile zip=new ZipFile(args[i])){
            ClassNode node=new ClassNode();new ClassReader(zip.getInputStream(zip.getEntry(args[i+1]+".class")).readAllBytes()).accept(node,0);
            Map<MethodInsnNode,String> calls=originalCalls(node);int hooks=RuntimeProxyTransform.apply(node);if(hooks<1)throw new AssertionError("Missing TCP hook: "+args[i+1]);preserved(calls);
            ClassWriter writer=new ClassWriter(0);node.accept(writer);new ClassReader(writer.toByteArray());System.out.println("PASS "+args[i+1]+": "+hooks+" proxy hook(s), original third-party injection descriptors preserved");
        }
    }
    static Map<MethodInsnNode,String> originalCalls(ClassNode n){Map<MethodInsnNode,String> calls=new IdentityHashMap<>();for(MethodNode m:n.methods)for(AbstractInsnNode ins:m.instructions)if(ins instanceof MethodInsnNode call&&call.owner.equals(BOOT)&&call.name.equals("connect"))calls.put(call,call.desc);return calls;}
    static void preserved(Map<MethodInsnNode,String> calls){for(var entry:calls.entrySet())if(!entry.getKey().desc.equals(entry.getValue()))throw new AssertionError("Late e4mc @WrapOperation signature broken: "+entry.getValue()+" -> "+entry.getKey().desc);}
    static byte[] bytes(ClassNode n){ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);n.accept(w);return w.toByteArray();}
    static ClassNode type(String name){ClassNode n=new ClassNode();n.version=V1_8;n.access=ACC_PUBLIC;n.name=name;n.superName="java/lang/Object";MethodNode init=new MethodNode(ACC_PUBLIC,"<init>","()V",null,null);init.instructions.add(new VarInsnNode(ALOAD,0));init.instructions.add(new MethodInsnNode(INVOKESPECIAL,"java/lang/Object","<init>","()V",false));init.instructions.add(new InsnNode(RETURN));n.methods.add(init);return n;}
    static void executableFixture()throws Exception{
        Loader loader=new Loader();loader.define("io.netty.channel.ChannelFuture",bytes(type("io/netty/channel/ChannelFuture")));
        ClassNode bootstrap=type(BOOT);bootstrap.fields.add(new FieldNode(ACC_PUBLIC,"address","Ljava/lang/Object;",null,null));bootstrap.fields.add(new FieldNode(ACC_PUBLIC,"port","I",null,null));
        for(String desc:ARGS){MethodNode m=new MethodNode(ACC_PUBLIC,"connect",desc+FUTURE,null,null);m.instructions.add(new VarInsnNode(ALOAD,0));m.instructions.add(new VarInsnNode(ALOAD,1));m.instructions.add(new FieldInsnNode(PUTFIELD,BOOT,"address","Ljava/lang/Object;"));if(!desc.equals(ARGS[2])){m.instructions.add(new VarInsnNode(ALOAD,0));m.instructions.add(new VarInsnNode(ILOAD,2));m.instructions.add(new FieldInsnNode(PUTFIELD,BOOT,"port","I"));}m.instructions.add(new TypeInsnNode(NEW,"io/netty/channel/ChannelFuture"));m.instructions.add(new InsnNode(DUP));m.instructions.add(new MethodInsnNode(INVOKESPECIAL,"io/netty/channel/ChannelFuture","<init>","()V",false));m.instructions.add(new InsnNode(ARETURN));bootstrap.methods.add(m);}
        Class<?> boot=loader.define("io.netty.bootstrap.Bootstrap",bytes(bootstrap));Object instance=boot.getConstructor().newInstance();ClassNode fixture=type("SyntheticConnection");
        for(int i=0;i<ARGS.length;i++){String desc=ARGS[i];MethodNode m=new MethodNode(ACC_PUBLIC|ACC_STATIC,"connect"+i,"(L"+BOOT+";"+desc.substring(1)+FUTURE,null,null);m.instructions.add(new VarInsnNode(ALOAD,0));m.instructions.add(new VarInsnNode(ALOAD,1));if(i<2)m.instructions.add(new VarInsnNode(ILOAD,2));m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL,BOOT,"connect",desc+FUTURE,false));m.instructions.add(new InsnNode(ARETURN));m.maxLocals=i<2?3:2;fixture.methods.add(m);}
        Map<MethodInsnNode,String> calls=originalCalls(fixture);if(RuntimeProxyTransform.apply(fixture)!=3)throw new AssertionError("Missing overload adapter");preserved(calls);Class<?> transformed=loader.define("SyntheticConnection",bytes(fixture));
        InetAddress ip=InetAddress.getByAddress(new byte[]{127,0,0,2});transformed.getMethod("connect0",boot,InetAddress.class,int.class).invoke(null,instance,ip,25565);if(boot.getField("address").get(instance)!=ip||boot.getField("port").getInt(instance)!=25565)throw new AssertionError("InetAddress/port changed while proxy off");
        String host="no-network-lookup.invalid";transformed.getMethod("connect1",boot,String.class,int.class).invoke(null,instance,host,25566);if(!host.equals(boot.getField("address").get(instance))||boot.getField("port").getInt(instance)!=25566)throw new AssertionError("Unresolved hostname changed");
        SocketAddress address=InetSocketAddress.createUnresolved(host,25567);transformed.getMethod("connect2",boot,SocketAddress.class).invoke(null,instance,address);if(boot.getField("address").get(instance)!=address)throw new AssertionError("SocketAddress identity changed");
        System.out.println("PASS: all three transformed TCP overloads execute with JVM verification; original e4mc-compatible invoke signatures, disabled-proxy arguments and unresolved hostname preserved");
    }
}
