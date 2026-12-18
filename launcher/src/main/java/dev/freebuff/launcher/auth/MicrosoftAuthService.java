package dev.freebuff.launcher.auth;

import com.google.gson.*;
import dev.freebuff.launcher.config.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.*;
import java.security.MessageDigest;

/** Owns session lifetimes; disk metadata alone never authorizes launching the game. */
public final class MicrosoftAuthService {
    private static final Map<Path,MicrosoftAuthService> INSTANCES=new ConcurrentHashMap<>();
    private final MinecraftSkinService skins;
    public MinecraftSkinService skins(){return skins;}
    private final Supplier<String> clientId;private final SessionTokenStore vault;private final AuthBackend backend;
    private final Map<String,Long> generations=new HashMap<>();private long epoch;
    private final Set<String> revoked=new HashSet<>();
    public static MicrosoftAuthService forPaths(LauncherPaths paths){return INSTANCES.computeIfAbsent(paths.root(),key->{
        try{
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.toString().getBytes(StandardCharsets.UTF_8))).substring(0,24);
            SecureTokenStore store;
            if(dev.freebuff.launcher.util.Os.current()==dev.freebuff.launcher.util.Os.LINUX){
                store=new SecretServiceTokenStore(hash);
            }else{
                String local=System.getenv("LOCALAPPDATA");Path base=local==null?Path.of(System.getProperty("user.home"),"AppData","Local"):Path.of(local);
                store=new DpapiTokenStore(base.resolve("Centuria/auth-sessions").resolve(hash));
            }
            return new MicrosoftAuthService(()->LauncherSettings.load(paths.settingsFile()).microsoftClientId(),store,new MinecraftAuthBackend());
        }catch(Exception ex){throw new IllegalStateException("Unable to initialize authentication storage");}
    });}
    MicrosoftAuthService(Supplier<String> clientId,SecureTokenStore vault,AuthBackend backend){this.clientId=clientId;this.vault=new SessionTokenStore(vault);this.backend=backend;this.skins=new MinecraftSkinService(this,backend.skinTransport(this));}
    public static final class LoginAttempt {
        private volatile boolean cancelled,completed;private volatile Thread worker;
        public synchronized boolean cancel(){if(completed)return false;cancelled=true;if(worker!=null)worker.interrupt();return true;}
        public boolean completed(){return completed;}
        void check()throws AuthException{if(cancelled||Thread.currentThread().isInterrupted())throw new AuthException(AuthException.Code.CANCELLED);}
        @Override public String toString(){return "Microsoft login attempt";}
    }
    public record DeviceCode(String userCode,java.net.URI verificationUri,long expiresAt){
        @Override public String toString(){return "Microsoft device prompt [REDACTED]";}
    }
    private String configuredId()throws AuthException{
        String id=clientId.get();try{if(id==null||!UUID.fromString(id.trim()).toString().equalsIgnoreCase(id.trim()))throw new IllegalArgumentException();return id.trim();}
        catch(IllegalArgumentException ex){throw new AuthException(AuthException.Code.CONFIGURATION);}
    }
    public MicrosoftAccount signIn(LoginAttempt attempt,Consumer<DeviceCode> prompt,Consumer<String> stage)throws AuthException{
        long start; synchronized(this){start=epoch;}attempt.worker=Thread.currentThread();
        try{
            String id=configuredId();
            var result=backend.login(id,attempt,code->prompt.accept(new DeviceCode(code.userCode(),code.verificationUri(),code.expiresAt())),stage);
            synchronized(attempt){attempt.check();synchronized(this){if(start!=epoch||!id.equals(configuredId()))throw new AuthException(AuthException.Code.CANCELLED);save(result);revoked.remove(result.profile.uuid);attempt.completed=true;return result.profile;}}
        }finally{attempt.worker=null;}
    }
    private void save(AuthBackend.Result result)throws AuthException{
        byte[] bytes=result.state.toString().getBytes(StandardCharsets.UTF_8);try{vault.write(result.profile.uuid,bytes);}finally{Arrays.fill(bytes,(byte)0);}
    }
    public ValidatedSession requireSession(Account account)throws AuthException{
        if(!(account instanceof MicrosoftAccount official))throw new AuthException(AuthException.Code.OFFLINE_DISABLED);
        String id=configuredId();long generation;byte[] bytes;
        synchronized(this){if(revoked.contains(official.uuid))throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);generation=generations.getOrDefault(official.uuid,0L);bytes=vault.read(official.uuid);}
        if(bytes==null)throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);
        JsonObject state;try{state=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();}catch(Exception ex){throw new AuthException(AuthException.Code.STORAGE);}finally{Arrays.fill(bytes,(byte)0);}
        var attempt=new LoginAttempt();attempt.worker=Thread.currentThread();AuthBackend.Result result;
        try{result=backend.refresh(id,state,attempt);}finally{attempt.worker=null;}
        if(!official.uuid.equals(result.profile.uuid))throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);
        synchronized(this){if(generation!=generations.getOrDefault(official.uuid,0L)||!id.equals(configuredId()))throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);save(result);return new ValidatedSession(this,result,generation,id);}
    }
    synchronized long previewGeneration(String uuid)throws AuthException{if(revoked.contains(uuid))throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);return generations.getOrDefault(uuid,0L);}
    synchronized <T>T withPreviewPermission(String uuid,long generation,java.util.concurrent.Callable<T> work)throws Exception{if(revoked.contains(uuid)||generation!=generations.getOrDefault(uuid,0L))throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);return work.call();}
    public boolean temporarySession(String uuid){return vault.temporary(uuid);}
    public synchronized void signOut(String uuid)throws AuthException{revoke(uuid);vault.endSession(uuid);}
    public synchronized void forget(String uuid)throws AuthException{revoke(uuid);vault.delete(uuid);}
    private void revoke(String uuid){epoch++;generations.merge(uuid,1L,Long::sum);revoked.add(uuid);skins.forget(uuid);}
    public synchronized <T> T withLaunchPermission(ValidatedSession session,java.util.concurrent.Callable<T> action)throws Exception{
        if(session.owner!=this||session.closed||!session.clientId.equals(configuredId())||session.generation!=generations.getOrDefault(session.uuid(),0L)||session.expiresAt<=System.currentTimeMillis()+5_000)throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);
        return action.call();
    }
    public static final class ValidatedSession implements Account,AutoCloseable {
        private final MicrosoftAuthService owner;private final MicrosoftAccount profile;private final long generation,expiresAt;private final String clientId,xuid;private String token;private boolean closed;
        private ValidatedSession(MicrosoftAuthService owner,AuthBackend.Result result,long generation,String clientId){this.owner=owner;this.profile=result.profile;this.token=result.gameToken;this.expiresAt=result.expiresAt;this.generation=generation;this.clientId=clientId;this.xuid=result.xuid;}
        public String clientId(){return clientId;}
        public String xuid(){return xuid;}
        @Override public String username(){return profile.username;}
        @Override public String uuid(){return profile.uuid;}
        @Override public String accessToken(){if(closed)throw new IllegalStateException("Session closed");return token;}
        @Override public String skinPathOrUrl(){return "";}
        @Override public void close(){closed=true;token=null;}
        @Override public String toString(){return "Validated Minecraft session [REDACTED]";}
    }
}
