package dev.freebuff.launcher.auth;

import com.google.gson.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;
import java.net.URI;

/** Verified Microsoft sessions must remain usable when secure persistence is unavailable. */
public final class SessionOnlyAuthCheck {
 static int checks;
 static final String ID="00000000-0000-0000-0000-000000000010",UUID="00000000-0000-0000-0000-000000000001";
 static void require(boolean b,String message){checks++;if(!b)throw new AssertionError(message);}
 interface Checked{void run()throws Exception;}
 static void rejects(AuthException.Code code,Checked action)throws Exception{try{action.run();throw new AssertionError("Expected "+code);}catch(AuthException e){require(e.code()==code,"Error "+e.code()+" expected "+code);}}
 static final class Vault implements SecureTokenStore{
  byte[] data;boolean broken;int writes,reads,deletes;AuthException.Code error=AuthException.Code.STORAGE;
  void check()throws AuthException{if(broken)throw new AuthException(error);}
  public byte[] read(String id)throws AuthException{reads++;check();return data==null?null:data.clone();}
  public void write(String id,byte[] b)throws AuthException{writes++;check();data=b.clone();}
  public void delete(String id)throws AuthException{deletes++;check();data=null;}
 }
 static final class Backend implements AuthBackend{
  int logins,refreshes;AuthException.Code reject;boolean wrong;CountDownLatch entered,release;
  Result result(String id){JsonObject state=new JsonObject();state.addProperty("app",id);state.addProperty("secret","SYNTHETIC_REFRESH");return new Result(new MicrosoftAccount("CenturiaTest",wrong?"00000000-0000-0000-0000-000000000002":UUID),state,"SYNTHETIC_GAME",System.currentTimeMillis()+600000,"synthetic");}
  public Result login(String id,MicrosoftAuthService.LoginAttempt a,Consumer<DevicePrompt> p,Consumer<String> s)throws AuthException{logins++;a.check();if(reject!=null)throw new AuthException(reject);p.accept(new DevicePrompt("TEST",URI.create("https://microsoft.com/link"),System.currentTimeMillis()+60000));return result(id);}
  public Result refresh(String id,JsonObject state,MicrosoftAuthService.LoginAttempt a)throws AuthException{refreshes++;if(entered!=null){entered.countDown();try{if(!release.await(5,TimeUnit.SECONDS))throw new AssertionError("Timed out");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new AuthException(AuthException.Code.CANCELLED);}}a.check();if(reject!=null)throw new AuthException(reject);if(!id.equals(state.get("app").getAsString()))throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);return result(id);}
 }
 static MicrosoftAccount login(MicrosoftAuthService auth)throws Exception{return auth.signIn(new MicrosoftAuthService.LoginAttempt(),c->{},s->{});}
 public static void main(String[] args)throws Exception{
  Vault vault=new Vault();vault.broken=true;Backend backend=new Backend();MicrosoftAuthService auth=new MicrosoftAuthService(()->ID,vault,backend);MicrosoftAccount account=login(auth);
  require(auth.temporarySession(account.uuid),"Storage failure gives a visibly temporary verified session");require(vault.data==null,"No persistent credential fallback");
  try(var session=auth.requireSession(account)){require(session.username().equals("CenturiaTest"),"Verified identity retained");require(auth.withLaunchPermission(session,()->true),"Launch authorized without keyring");require(!session.toString().contains("SYNTHETIC_GAME"),"No token in debug description");auth.signOut(account.uuid);rejects(AuthException.Code.SIGN_IN_REQUIRED,()->auth.withLaunchPermission(session,()->true));}
  require(backend.refreshes==1,"Game access still verified on launch");rejects(AuthException.Code.SIGN_IN_REQUIRED,()->auth.requireSession(new MicrosoftAccount("CenturiaTest",UUID)));
  account=login(auth);auth.requireSession(account).close();auth.requireSession(account).close();require(vault.writes==2,"Memory-only refresh does not repeatedly prompt the locked keyring");require(backend.refreshes==3,"Every launch re-verifies access");
  MicrosoftAuthService restarted=new MicrosoftAuthService(()->ID,vault,new Backend());MicrosoftAccount same=account;rejects(AuthException.Code.SESSION_SIGN_IN_REQUIRED,()->restarted.requireSession(same));
  rejects(AuthException.Code.OFFLINE_DISABLED,()->auth.requireSession(new OfflineAccount("CenturiaTest")));
  backend.reject=AuthException.Code.NO_OWNERSHIP;rejects(AuthException.Code.NO_OWNERSHIP,()->auth.requireSession(same));backend.reject=null;backend.wrong=true;rejects(AuthException.Code.SIGN_IN_REQUIRED,()->auth.requireSession(same));backend.wrong=false;
  rejects(AuthException.Code.STORAGE,()->auth.forget(UUID));rejects(AuthException.Code.SIGN_IN_REQUIRED,()->auth.requireSession(same));
  for(AuthException.Code fail:new AuthException.Code[]{AuthException.Code.NO_OWNERSHIP,AuthException.Code.NO_PROFILE,AuthException.Code.FORBIDDEN,AuthException.Code.CANCELLED}){Backend denied=new Backend();denied.reject=fail;Vault unused=new Vault();MicrosoftAuthService a=new MicrosoftAuthService(()->ID,unused,denied);rejects(fail,()->login(a));require(unused.writes==0,"Failed auth never saved");}
  Vault works=new Vault();Backend verified=new Backend();AtomicReference<String> app=new AtomicReference<>(ID);MicrosoftAuthService persisted=new MicrosoftAuthService(app::get,works,verified);MicrosoftAccount p=login(persisted);require(!persisted.temporarySession(p.uuid)&&works.data!=null,"Secure storage preferred when available");works.broken=true;persisted.requireSession(p).close();require(persisted.temporarySession(p.uuid),"Secure storage becoming unavailable does not block a verified refresh");app.set("00000000-0000-0000-0000-000000000011");rejects(AuthException.Code.SIGN_IN_REQUIRED,()->persisted.requireSession(p));
  Vault invalid=new Vault();invalid.broken=true;invalid.error=AuthException.Code.INVALID_RESPONSE;MicrosoftAuthService noFallback=new MicrosoftAuthService(()->ID,invalid,new Backend());rejects(AuthException.Code.INVALID_RESPONSE,()->login(noFallback));
  Vault copies=new Vault();copies.broken=true;SessionTokenStore store=new SessionTokenStore(copies);byte[] bytes={1,2,3};store.write(UUID,bytes);bytes[0]=9;byte[] read=store.read(UUID);require(read[0]==1,"Write defensively copies");read[0]=8;require(store.read(UUID)[0]==1,"Read defensively copies");store.endSession(UUID);rejects(AuthException.Code.SESSION_SIGN_IN_REQUIRED,()->store.read(UUID));
  Vault raceVault=new Vault();Backend raceBackend=new Backend();MicrosoftAuthService race=new MicrosoftAuthService(()->ID,raceVault,raceBackend);MicrosoftAccount r=login(race);raceBackend.entered=new CountDownLatch(1);raceBackend.release=new CountDownLatch(1);AtomicReference<Throwable> result=new AtomicReference<>();Thread worker=new Thread(()->{try{race.requireSession(r);result.set(new AssertionError("Revoked refresh succeeded"));}catch(Throwable e){result.set(e);}});worker.start();require(raceBackend.entered.await(5,TimeUnit.SECONDS),"Refresh started");race.signOut(r.uuid);raceBackend.release.countDown();worker.join(5000);require(!worker.isAlive()&&result.get() instanceof AuthException e&&e.code()==AuthException.Code.SIGN_IN_REQUIRED,"Sign-out wins over in-flight refresh");require(raceVault.data==null,"Revoked refresh never repersisted");
  for(String lang:new String[]{"en","tr","de","es","pt","fr","ru","zh","ja"}){java.util.Properties strings=new java.util.Properties();try(var in=SessionOnlyAuthCheck.class.getResourceAsStream("/i18n/centuria_"+lang+".properties")){strings.load(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8));}require(strings.getProperty("play.status.noAccount").contains("Microsoft"),"Launch entry never advertises offline accounts");require(strings.getProperty("accounts.addHint").contains("Microsoft"),"Add account text uses official provider");}
  Vault unsupported=new Vault();unsupported.broken=true;unsupported.error=AuthException.Code.UNSUPPORTED_OS;MicrosoftAuthService portable=new MicrosoftAuthService(()->ID,unsupported,new Backend());MicrosoftAccount portableAccount=login(portable);require(portable.temporarySession(portableAccount.uuid),"Unavailable OS vault uses memory only");portable.requireSession(portableAccount).close();
  System.out.println("PASS: "+checks+" session-only Microsoft auth, ownership gates, refresh, sign-out, strict erasure and race checks");
 }
}
