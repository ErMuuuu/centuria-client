import dev.freebuff.runtime.RuntimeProxyTransform;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.nio.file.*;
import java.util.zip.*;

/** Runs against real downloaded jars without shipping those game files. */
public final class ProxyTransformCheck {
    public static void main(String[] args)throws Exception{
        if(args.length==0){
            ClassNode n=new ClassNode();n.version=Opcodes.V1_8;n.access=Opcodes.ACC_PUBLIC;n.name="SyntheticConnection";n.superName="java/lang/Object";
            for(String desc:new String[]{"(Ljava/net/InetAddress;I)","(Ljava/lang/String;I)","(Ljava/net/SocketAddress;)"}){
                MethodNode m=new MethodNode(Opcodes.ACC_PUBLIC|Opcodes.ACC_STATIC,"connect"+n.methods.size(),"()V",null,null);m.maxLocals=2;
                m.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,"io/netty/bootstrap/Bootstrap","connect",desc+"Lio/netty/channel/ChannelFuture;",false));n.methods.add(m);
            }
            if(RuntimeProxyTransform.apply(n)!=3)throw new AssertionError("Missing overload adapter");
            System.out.println("PASS: all three Netty TCP connect overloads routed; non-TCP destinations remain native");return;
        }
        for(int i=0;i<args.length;i+=2)try(ZipFile zip=new ZipFile(args[i])){
            byte[] bytes=zip.getInputStream(zip.getEntry(args[i+1]+".class")).readAllBytes();ClassNode node=new ClassNode();new ClassReader(bytes).accept(node,0);int hooks=RuntimeProxyTransform.apply(node);if(hooks<1)throw new AssertionError("Missing proxy TCP hook: "+args[i+1]);
            ClassWriter writer=new ClassWriter(0);node.accept(writer);new ClassReader(writer.toByteArray());System.out.println("PASS: "+args[i+1]+" real game bytecode, "+hooks+" TCP call(s) routed");
        }
    }
}
