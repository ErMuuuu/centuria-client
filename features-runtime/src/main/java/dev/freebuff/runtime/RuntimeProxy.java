package dev.freebuff.runtime;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Semaphore;

/** Bounded TCP tunnels for Minecraft's Netty connections; no JVM-wide proxy or direct fallback. */
public final class RuntimeProxy {
    private static final Semaphore SLOTS=new Semaphore(32);
    private RuntimeProxy() { }
    public static void requireHook() {
        String type=System.getenv("CENTURIA_PROXY_TYPE");if(type==null||type.equals("OFF"))return;
        if(hasHook(new String[]{"net.minecraft.network.Connection","net.minecraft.network.ClientConnection","net.minecraft.class_2535","net.minecraft.class_1957"})
                &&hasHook(new String[]{"net.minecraft.client.multiplayer.ServerStatusPinger","net.minecraft.client.network.MultiplayerServerListPinger","net.minecraft.class_644","net.minecraft.class_1848"}))return;
        throw new IllegalStateException("This game cannot apply the Centuria server proxy; direct connection refused");
    }
    private static boolean hasHook(String[] names){
        for(String name:names)try{Class<?> c=Class.forName(name,false,RuntimeProxy.class.getClassLoader());if(c.getDeclaredField("centuria$proxyHook").getType()==Boolean.TYPE)return true;}catch(ClassNotFoundException ignored){}catch(NoSuchFieldException ignored){}
        return false;
    }
    public static SocketAddress route(SocketAddress destination) {
        String type=System.getenv("CENTURIA_PROXY_TYPE");
        if(type==null||type.equals("OFF")||!(destination instanceof InetSocketAddress))return destination;
        try {
            return relay((InetSocketAddress)destination,type,System.getenv("CENTURIA_PROXY_HOST"),Integer.parseInt(System.getenv("CENTURIA_PROXY_PORT")));
        } catch(Exception e) { throw new IllegalStateException("Centuria proxy is unavailable; direct connection refused",e); }
    }
    /** Public for synthetic loopback protocol tests, not exposed as a game command. */
    public static InetSocketAddress relay(final InetSocketAddress target,final String type,final String host,final int port)throws IOException {
        if(!("SOCKS5".equals(type)||"SOCKS4".equals(type)||"HTTP".equals(type))||host==null||host.isEmpty()||port<1||port>65535)throw new IOException("Invalid proxy");
        if(!SLOTS.tryAcquire())throw new IOException("Too many proxy connections");
        final ServerSocket listener;
        try {listener=new ServerSocket();listener.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),0),1);listener.setSoTimeout(15000);}
        catch(IOException e){SLOTS.release();throw e;}
        Thread thread=new Thread(new Runnable(){public void run(){
            try(ServerSocket server=listener;final Socket local=server.accept();final Socket upstream=new Socket(java.net.Proxy.NO_PROXY)){
                listener.close();
                upstream.connect(new InetSocketAddress(host,port),10000);upstream.setSoTimeout(10000);upstream.setTcpNoDelay(true);local.setTcpNoDelay(true);
                handshake(upstream,type,target);upstream.setSoTimeout(0);
                Thread outbound=new Thread(new Runnable(){public void run(){try{copy(local.getInputStream(),upstream.getOutputStream());upstream.shutdownOutput();}catch(IOException e){close(upstream);close(local);}}},"centuria-proxy-out");
                outbound.setDaemon(true);outbound.start();
                try{copy(upstream.getInputStream(),local.getOutputStream());local.shutdownOutput();}finally{close(local);close(upstream);}
            }catch(IOException ignored){/* Closing the local channel reports a normal Minecraft connection failure. */}finally{SLOTS.release();}
        }},"centuria-proxy");thread.setDaemon(true);thread.start();
        return new InetSocketAddress("127.0.0.1",listener.getLocalPort());
    }
    private static void close(Socket socket){try{socket.close();}catch(IOException ignored){}}
    private static void copy(InputStream in,OutputStream out)throws IOException{byte[] bytes=new byte[16384];int count;while((count=in.read(bytes))!=-1)out.write(bytes,0,count);out.flush();}
    private static int octet(InputStream in)throws IOException{int b=in.read();if(b<0)throw new EOFException("Proxy closed handshake");return b;}
    private static void discard(InputStream in,int count)throws IOException{for(int i=0;i<count;i++)octet(in);}
    private static void handshake(Socket socket,String type,InetSocketAddress target)throws IOException{
        InputStream in=socket.getInputStream();OutputStream out=socket.getOutputStream();String host=target.getHostString();int port=target.getPort();
        if(host.startsWith("[")&&host.endsWith("]"))host=host.substring(1,host.length()-1);
        if(host.length()>253||host.chars().anyMatch(c->c<=32||c==127))throw new IOException("Invalid destination");
        if("SOCKS5".equals(type)){
            out.write(new byte[]{5,1,0});out.flush();if(octet(in)!=5||octet(in)!=0)throw new IOException("Proxy requires unsupported authentication");
            byte[] name=(host.indexOf(':')>=0?"":IDN.toASCII(host)).getBytes(StandardCharsets.US_ASCII);
            if(host.indexOf(':')>=0){byte[] ip=InetAddress.getByName(host).getAddress();out.write(new byte[]{5,1,0,4});out.write(ip);}
            else{if(name.length==0||name.length>255)throw new IOException("Invalid destination");out.write(new byte[]{5,1,0,3,(byte)name.length});out.write(name);}
            out.write(port>>>8);out.write(port);out.flush();if(octet(in)!=5||octet(in)!=0||octet(in)!=0)throw new IOException("SOCKS connection refused");
            int address=octet(in);if(address==1)discard(in,4);else if(address==4)discard(in,16);else if(address==3)discard(in,octet(in));else throw new IOException("Invalid SOCKS response");discard(in,2);
        }else if("SOCKS4".equals(type)){
            // SOCKS4a keeps hostname resolution at the proxy.
            if(host.indexOf(':')>=0)throw new IOException("SOCKS4 does not support IPv6");
            out.write(new byte[]{4,1,(byte)(port>>>8),(byte)port,0,0,0,1,0});out.write(IDN.toASCII(host).getBytes(StandardCharsets.US_ASCII));out.write(0);out.flush();
            if(octet(in)!=0||octet(in)!=90)throw new IOException("SOCKS4 connection refused");discard(in,6);
        }else{
            String authority=(host.indexOf(':')>=0?"["+host+"]":IDN.toASCII(host))+":"+port;
            out.write(("CONNECT "+authority+" HTTP/1.1\r\nHost: "+authority+"\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.flush();
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();int tail=0;
            while(bytes.size()<16384){int b=octet(in);bytes.write(b);tail=(tail<<8)|b;if(tail==0x0d0a0d0a)break;}
            String response=new String(bytes.toByteArray(),StandardCharsets.US_ASCII);if(!response.endsWith("\r\n\r\n")||!response.matches("(?s)HTTP/1\\.[01] 200(?: |\\r).*"))throw new IOException("HTTP CONNECT refused");
        }
    }
}
