package dev.freebuff.core.discord;

import dev.firstdark.rpc.DiscordRpc;
import dev.firstdark.rpc.enums.ActivityType;
import dev.firstdark.rpc.enums.ErrorCode;
import dev.firstdark.rpc.handlers.DiscordEventHandler;
import dev.firstdark.rpc.models.*;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/** A single owner handles IPC. Disabled presence neither connects nor pumps callbacks. */
public final class DiscordRPC {
    public static final String APPLICATION_ID="1574015426130874479";
    interface Transport extends AutoCloseable {
        void pump()throws Exception;
        void publish(String state,long started)throws Exception;
        void close();
        default boolean connected(){return true;}
    }
    interface Factory {Transport open(Runnable ready)throws Exception;}
    private static final class Activity{
        final String state,pack;Activity(String state,String pack){this.state=state;this.pack=pack;}
    }
    private static final DiscordRPC INSTANCE=new DiscordRPC(nativeFactory(),"true".equalsIgnoreCase(System.getenv("CENTURIA_DISCORD_MANAGED")));
    private final Factory factory;private final boolean managedElsewhere;
    private final Object signal=new Object();
    private final AtomicBoolean dirty=new AtomicBoolean(true);
    private volatile Activity activity=new Activity("In the main menu","");
    private volatile boolean enabled,showPackName,running,connected;
    private volatile long generation,retryAt;
    private boolean requested;
    private Thread worker;
    DiscordRPC(Factory factory,boolean managedElsewhere){this.factory=factory;this.managedElsewhere=managedElsewhere;enabled=!managedElsewhere;}
    public static DiscordRPC get(){return INSTANCE;}
    public boolean isConnected(){return connected;}

    public synchronized void configure(boolean enabled,boolean showPackName){
        boolean next=enabled&&!managedElsewhere;
        if(this.enabled!=next||this.showPackName!=showPackName){
            this.enabled=next;this.showPackName=showPackName;dirty.set(true);retryAt=0;
        }
        ensureWorker();wake();
    }
    public synchronized void start(){requested=true;ensureWorker();}
    private void ensureWorker(){
        if(!requested||!enabled||(worker!=null&&worker.isAlive()))return;
        running=true;worker=new Thread(this::run,"centuria-discord");worker.setDaemon(true);worker.start();
    }
    public void startLauncher(){setLauncherState("In the launcher");start();}
    public void setLauncherState(String state){setLauncherState(state,null);}
    public void setLauncherState(String state,String pack){
        String value=state==null?"In the launcher":state;
        String name=pack==null?"":pack;
        Activity old=activity;if(value.equals(old.state)&&name.equals(old.pack))return;
        activity=new Activity(clean(value),clean(name));dirty.set(true);wake();
    }
    public void setInGame(boolean inGame){setLauncherState(inGame?"In game":"In the main menu");}
    public String activityState(){
        if(!enabled)return null;Activity value=activity;
        return limit(value.state+(showPackName&&!value.pack.isEmpty()?" · "+value.pack:""));
    }
    private static String clean(String value){return value.replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();}
    private static String limit(String value){
        StringBuilder text=new StringBuilder();int bytes=0;
        for(int i=0;i<value.length();){
            int point=value.codePointAt(i);String character=new String(Character.toChars(point));int length=character.getBytes(StandardCharsets.UTF_8).length;
            if(bytes+length>128)break;text.append(character);bytes+=length;i+=Character.charCount(point);
        }return text.toString();
    }
    private void wake(){synchronized(signal){signal.notifyAll();}}
    private void await(long millis)throws InterruptedException{
        synchronized(signal){if(!running)return;if(millis==0){if(!enabled)signal.wait();}else signal.wait(millis);}
    }
    private void disconnect(Transport transport){
        generation++;connected=false;
        if(transport!=null)try{transport.close();}catch(Exception|LinkageError ignored){}
    }
    private void run(){
        Transport transport=null;long lastSent=0,started=System.currentTimeMillis()/1000L;
        try{
            while(running){
                if(!enabled){disconnect(transport);transport=null;retryAt=0;await(0);continue;}
                try{
                    if(transport==null){
                        long wait=retryAt-System.currentTimeMillis();
                        if(wait>0){await(Math.min(wait,1000));continue;}
                        final long session=++generation;connected=false;
                        transport=factory.open(()->{if(running&&enabled&&generation==session){connected=true;dirty.set(true);wake();}});
                        if(!running||!enabled){disconnect(transport);transport=null;continue;}
                    }
                    transport.pump();if(!transport.connected())connected=false;long now=System.currentTimeMillis();
                    if(connected&&(dirty.getAndSet(false)||now-lastSent>=15000)){
                        String state=activityState();
                        if(state!=null&&enabled){transport.publish(state,started);transport.pump();lastSent=now;}
                    }
                    await(250);
                }catch(InterruptedException interrupted){throw interrupted;}
                catch(Exception|LinkageError unavailable){
                    disconnect(transport);transport=null;retryAt=System.currentTimeMillis()+15000;
                    System.err.println("[Discord] Connection unavailable; will retry.");
                }
            }
        }catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
        finally{
            disconnect(transport);
            synchronized(this){worker=null;running=false;ensureWorker();}
        }
    }
    public synchronized void shutdown(){
        requested=false;running=false;connected=false;wake();if(worker!=null)worker.interrupt();
    }
    private static Factory nativeFactory(){return ready->{
        final DiscordRpc rpc=new DiscordRpc(true);rpc.setDebugMode(false);
        final AtomicBoolean connectionReady=new AtomicBoolean();
        try{rpc.init(APPLICATION_ID,new DiscordEventHandler(){
            public void ready(User user){connectionReady.set(true);ready.run();}
            public void disconnected(ErrorCode code,String message){connectionReady.set(false);}
            public void errored(ErrorCode code,String message){connectionReady.set(false);}
            public void joinGame(String secret){}
            public void spectateGame(String secret){}
            public void joinRequest(DiscordJoinRequest request){}
        },false);}catch(Exception|LinkageError failure){try{rpc.shutdown();}catch(Exception|LinkageError ignored){}throw failure;}
        return new Transport(){
            public boolean connected(){return connectionReady.get();}
            public void pump()throws Exception{rpc.updateConnection();rpc.runCallbacks();}
            public void publish(String state,long started){rpc.updatePresence(DiscordRichPresence.builder().activityType(ActivityType.PLAYING).details("Centuria Client").state(state).startTimestamp(started).instance(true).build());}
            // Closing the owning IPC connection removes its Discord activity; an empty activity would still appear.
            public void close(){rpc.shutdown();}
        };
    };}
}
