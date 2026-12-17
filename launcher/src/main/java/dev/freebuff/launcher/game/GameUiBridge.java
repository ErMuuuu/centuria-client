package dev.freebuff.launcher.game;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

/** Per-game, loopback-only command channel. Carries no Microsoft session or file paths. */
public final class GameUiBridge implements AutoCloseable {
    private final ServerSocket server;
    private final String token;
    private volatile boolean closed;
    public GameUiBridge(Runnable openStudio) throws IOException {
        server=new ServerSocket(0,4,InetAddress.getByName("127.0.0.1"));
        byte[] secret=new byte[32];new SecureRandom().nextBytes(secret);token=HexFormat.of().formatHex(secret);
        Thread thread=new Thread(()->serve(openStudio),"centuria-game-ui");thread.setDaemon(true);thread.start();
    }
    public void configure(ProcessBuilder builder){
        builder.environment().put("CENTURIA_UI_PORT",Integer.toString(server.getLocalPort()));
        builder.environment().put("CENTURIA_UI_TOKEN",token);
    }
    private void serve(Runnable action){
        long next=0;
        while(!closed)try(Socket socket=server.accept()){
            socket.setSoTimeout(1000);
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            for(int i=0;i<100;i++){int b=socket.getInputStream().read();if(b<0||b=='\n')break;bytes.write(b);}
            String request=bytes.toString(StandardCharsets.UTF_8);
            boolean valid=MessageDigest.isEqual((token+" skin-studio").getBytes(StandardCharsets.UTF_8),request.getBytes(StandardCharsets.UTF_8));
            if(valid&&System.nanoTime()>=next){next=System.nanoTime()+1_000_000_000L;action.run();socket.getOutputStream().write(1);}
        }catch(IOException|RuntimeException unavailable){/* A closed/malformed game connection cannot affect the launcher. */}
    }
    @Override public void close(){closed=true;try{server.close();}catch(IOException ignored){}}
}
