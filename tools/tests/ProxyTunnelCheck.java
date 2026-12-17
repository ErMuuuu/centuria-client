import dev.freebuff.runtime.RuntimeProxy;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Local fake proxies prove framing, full-duplex payloads, denial handling and no direct fallback. */
public final class ProxyTunnelCheck {
    static int checks;
    public static void main(String[] args)throws Exception{
        for(String type:List.of("SOCKS5","SOCKS4","HTTP")){roundTrip(type,false);roundTrip(type,true);}
        try{RuntimeProxy.relay(new InetSocketAddress("127.0.0.1",1),"INVALID","127.0.0.1",1);throw new AssertionError("Invalid type accepted");}catch(IOException expected){checks++;}
        InetSocketAddress unresolved=InetSocketAddress.createUnresolved("minecraft.invalid",25565);
        require(RuntimeProxy.route(unresolved)==unresolved,"Disabled proxy retains original address");
        System.out.println("PASS: "+checks+" proxy protocol/tunnel/denial checks (SOCKS5, SOCKS4a, HTTP CONNECT); no external server");
    }
    static void roundTrip(String type,boolean deny)throws Exception{
        try(ServerSocket proxy=new ServerSocket(0,2,InetAddress.getByName("127.0.0.1"));ExecutorService tasks=Executors.newSingleThreadExecutor()){
            Future<?> handler=tasks.submit(()->{try(Socket s=proxy.accept()){
                s.setSoTimeout(5000);InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();
                if(type.equals("SOCKS5")){
                    require(Arrays.equals(in.readNBytes(3),new byte[]{5,1,0}),"Anonymous SOCKS5 greeting");out.write(new byte[]{5,0});out.flush();
                    require(Arrays.equals(in.readNBytes(4),new byte[]{5,1,0,3}),"Domain address framing");int length=in.read();require(new String(in.readNBytes(length),StandardCharsets.US_ASCII).equals("minecraft.invalid"),"Remote DNS hostname");require(in.read()==99&&in.read()==221,"Destination port");
                    out.write(new byte[]{5,(byte)(deny?5:0),0,1,0,0,0,0,0,0});
                }else if(type.equals("SOCKS4")){
                    require(Arrays.equals(in.readNBytes(9),new byte[]{4,1,99,(byte)221,0,0,0,1,0}),"SOCKS4a framing and empty username");
                    ByteArrayOutputStream host=new ByteArrayOutputStream();int b;while((b=in.read())>0)host.write(b);require(host.toString(StandardCharsets.US_ASCII).equals("minecraft.invalid"),"SOCKS4a remote DNS");out.write(new byte[]{0,(byte)(deny?91:90),0,0,0,0,0,0});
                }else{
                    ByteArrayOutputStream h=new ByteArrayOutputStream();int tail=0;while(h.size()<4096){int b=in.read();if(b<0)throw new EOFException();h.write(b);tail=(tail<<8)|b;if(tail==0x0d0a0d0a)break;}
                    require(h.toString(StandardCharsets.US_ASCII).equals("CONNECT minecraft.invalid:25565 HTTP/1.1\r\nHost: minecraft.invalid:25565\r\n\r\n"),"HTTP CONNECT target and framing");
                    out.write((deny?"HTTP/1.1 407 Proxy Authentication Required\r\n\r\n":"HTTP/1.1 200 Connection established\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                }
                out.flush();if(deny)return;
                byte[] payload=in.readNBytes(256*1024);require(payload.length==256*1024,"Large outgoing payload");out.write(payload);out.flush();
                require(in.read()==-1,"Client half-close forwarded");
            }catch(Exception e){throw new CompletionException(e);}});
            InetSocketAddress address=RuntimeProxy.relay(InetSocketAddress.createUnresolved("minecraft.invalid",25565),type,"127.0.0.1",proxy.getLocalPort());
            require(address.getAddress().isLoopbackAddress(),"Relay only listens on loopback");
            try(Socket game=new Socket(address.getAddress(),address.getPort())){
                game.setSoTimeout(6000);
                if(deny)require(game.getInputStream().read()==-1,"Denied proxy closes connection without direct fallback");
                else{byte[] payload=new byte[256*1024];new Random(17).nextBytes(payload);game.getOutputStream().write(payload);game.shutdownOutput();require(Arrays.equals(payload,game.getInputStream().readAllBytes()),"Binary payload and server half-close preserved");}
            }
            handler.get(8,TimeUnit.SECONDS);
        }
    }
    static synchronized void require(boolean condition,String message){if(!condition)throw new AssertionError(message);checks++;}
}
