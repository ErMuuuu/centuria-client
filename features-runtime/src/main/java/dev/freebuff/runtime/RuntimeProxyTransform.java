package dev.freebuff.runtime;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Adapt Netty calls rather than relying on JVM SOCKS properties (NIO ignores those). */
public final class RuntimeProxyTransform implements Opcodes {
    private RuntimeProxyTransform() { }
    public static int apply(ClassNode node) {
        int count=0;
        for(MethodNode method:node.methods)for(AbstractInsnNode ins:method.instructions.toArray()){
            if(!(ins instanceof MethodInsnNode))continue;
            MethodInsnNode call=(MethodInsnNode)ins;
            if(!call.owner.equals("io/netty/bootstrap/Bootstrap")||!call.name.equals("connect"))continue;
            String ret="Lio/netty/channel/ChannelFuture;";
            InsnList code=new InsnList();
            if(call.desc.equals("(Ljava/net/SocketAddress;)"+ret)){
                code.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeProxy","route","(Ljava/net/SocketAddress;)Ljava/net/SocketAddress;",false));
            }else if(call.desc.equals("(Ljava/net/InetAddress;I)"+ret)||call.desc.equals("(Ljava/lang/String;I)"+ret)){
                boolean byName=call.desc.startsWith("(Ljava/lang/String;");
                int port=method.maxLocals++,address=method.maxLocals++;
                code.add(new VarInsnNode(ISTORE,port));code.add(new VarInsnNode(ASTORE,address));
                if(byName){
                    code.add(new VarInsnNode(ALOAD,address));code.add(new VarInsnNode(ILOAD,port));
                    code.add(new MethodInsnNode(INVOKESTATIC,"java/net/InetSocketAddress","createUnresolved","(Ljava/lang/String;I)Ljava/net/InetSocketAddress;",false));
                }else{
                    code.add(new TypeInsnNode(NEW,"java/net/InetSocketAddress"));code.add(new InsnNode(DUP));code.add(new VarInsnNode(ALOAD,address));code.add(new VarInsnNode(ILOAD,port));
                    code.add(new MethodInsnNode(INVOKESPECIAL,"java/net/InetSocketAddress","<init>","(Ljava/net/InetAddress;I)V",false));
                }
                code.add(new MethodInsnNode(INVOKESTATIC,"dev/freebuff/runtime/RuntimeProxy","route","(Ljava/net/SocketAddress;)Ljava/net/SocketAddress;",false));
                code.add(new TypeInsnNode(CHECKCAST,"java/net/InetSocketAddress"));code.add(new InsnNode(DUP));
                code.add(new MethodInsnNode(INVOKEVIRTUAL,"java/net/InetSocketAddress",byName?"getHostString":"getAddress",byName?"()Ljava/lang/String;":"()Ljava/net/InetAddress;",false));
                code.add(new InsnNode(SWAP));code.add(new MethodInsnNode(INVOKEVIRTUAL,"java/net/InetSocketAddress","getPort","()I",false));
                // Preserve the original invoke descriptor: late @WrapOperation injectors (e4mc)
                // still match it after our postApply callback has run.

            }else continue;
            method.instructions.insertBefore(call,code);method.maxStack=Math.max(method.maxStack+4,8);count++;
        }
        if(count>0&&!node.fields.stream().anyMatch(f->f.name.equals("centuria$proxyHook")))
            node.fields.add(new FieldNode(ACC_PRIVATE|ACC_STATIC|ACC_FINAL|ACC_SYNTHETIC,"centuria$proxyHook","Z",null,Integer.valueOf(1)));
        return count;
    }
}
