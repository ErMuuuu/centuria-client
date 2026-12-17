import dev.freebuff.launcher.game.GameUiBridge;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** The game can request its Skin Studio; malformed or unauthenticated commands do nothing. */
public final class GameUiBridgeCheck {
    public static void main(String[] args)throws Exception{
        AtomicInteger calls=new AtomicInteger();CountDownLatch called=new CountDownLatch(1);
        ProcessBuilder game=new ProcessBuilder("unused");int port;
        try(GameUiBridge bridge=new GameUiBridge(()->{calls.incrementAndGet();called.countDown();})){
            bridge.configure(game);port=Integer.parseInt(game.environment().get("CENTURIA_UI_PORT"));
            String token=game.environment().get("CENTURIA_UI_TOKEN");
            require(token.matches("[0-9a-f]{64}"),"Random per-process capability");
            require(send(port,"incorrect skin-studio")==-1,"Reject invalid capability");
            require(send(port,token+" upload-skin")==-1,"Reject unknown commands");
            require(calls.get()==0,"Invalid requests do not open the studio");
            require(send(port,token+" skin-studio")==1,"Acknowledge valid command");
            require(called.await(2,TimeUnit.SECONDS)&&calls.get()==1,"Valid request reaches the launcher once");
            require(send(port,token+" skin-studio")==-1&&calls.get()==1,"Coalesce repeated requests");
        }
        try(Socket ignored=new Socket("127.0.0.1",port)){throw new AssertionError("Bridge still open");}
        catch(ConnectException expected){}
        System.out.println("PASS: loopback Skin Studio channel, authorization, command bounds, debounce and shutdown");
    }
    static int send(int port,String line)throws Exception{
        try(Socket socket=new Socket("127.0.0.1",port)){
            socket.setSoTimeout(2000);socket.getOutputStream().write((line+"\n").getBytes(StandardCharsets.UTF_8));return socket.getInputStream().read();
        }
    }
    static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
