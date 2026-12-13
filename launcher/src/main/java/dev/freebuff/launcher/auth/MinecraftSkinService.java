package dev.freebuff.launcher.auth;
import com.google.gson.*;import java.io.*;import java.net.URI;import java.util.*;import java.util.concurrent.ConcurrentHashMap;
/** Memory-only public skin cache; each mutation obtains a fresh validated, owned Minecraft session. */
public final class MinecraftSkinService {
 public enum Model { CLASSIC, SLIM;public String api(){return name().toLowerCase(Locale.ROOT);} }
 public static final class Skin {
  private final SkinFile image;private final Model model;private final boolean custom;
  Skin(SkinFile image,Model model,boolean custom){this.image=image;this.model=model;this.custom=custom;}
  public byte[] preview(){return image.preview();}public SkinFile file(){return image;}public Model model(){return model;}public boolean custom(){return custom;}
  @Override public String toString(){return "Minecraft skin (public image only)";}
 }
 private record Cached(Skin skin,long expires){}
 private final MicrosoftAuthService auth;private final SkinTransport transport;
 private final Map<String,Cached> cache=new ConcurrentHashMap<>();private final Map<String,Object> locks=new ConcurrentHashMap<>();
 MinecraftSkinService(MicrosoftAuthService auth,SkinTransport transport){this.auth=auth;this.transport=transport;}
 public Skin cached(MicrosoftAccount account){var value=account==null?null:cache.get(account.uuid);return value==null?null:value.skin;}
 void forget(String uuid){cache.remove(uuid);}
 private Object lock(MicrosoftAccount account){return locks.computeIfAbsent(account.uuid,k->new Object());}
 /** Anonymous public-profile read: never unlocks the keyring or refreshes an access token. */
 public Skin publicPreview(MicrosoftAccount account)throws IOException{synchronized(lock(account)){var cached=cache.get(account.uuid);if(cached!=null&&cached.expires>System.currentTimeMillis())return cached.skin;long generation=auth.previewGeneration(account.uuid);Skin skin=read(transport.publicProfile(account.uuid),account);try{return auth.withPreviewPermission(account.uuid,generation,()->{cache.put(account.uuid,new Cached(skin,System.currentTimeMillis()+300_000));return skin;});}catch(AuthException ex){throw ex;}catch(Exception ex){throw new SkinException(SkinException.Code.PROFILE);}}}
 public Skin current(MicrosoftAccount account,boolean force)throws IOException{synchronized(lock(account)){var cached=cache.get(account.uuid);if(!force&&cached!=null&&cached.expires>System.currentTimeMillis())return cached.skin;try(var session=auth.requireSession(account)){var skin=read(transport.profile(session),account);return remember(account,session,skin);}}}
 public Skin apply(MicrosoftAccount account,SkinFile file,Model model)throws IOException{synchronized(lock(account)){Objects.requireNonNull(file);Objects.requireNonNull(model);if(file.legacy()&&model==Model.SLIM)throw new SkinException(SkinException.Code.LEGACY);try(var session=auth.requireSession(account)){var json=transport.upload(session,file.png(),model.api());try{validateIdentity(json,account);}catch(IOException ex){cache.remove(account.uuid);throw new SkinException(SkinException.Code.CONFIRMATION);}return remember(account,session,new Skin(file,model,true));}}}
 public Skin reset(MicrosoftAccount account)throws IOException{synchronized(lock(account)){try(var session=auth.requireSession(account)){transport.reset(session);cache.remove(account.uuid);try{return remember(account,session,read(transport.profile(session),account));}catch(IOException ex){throw new SkinException(SkinException.Code.CONFIRMATION);}}}}
 private Skin remember(MicrosoftAccount account,MicrosoftAuthService.ValidatedSession session,Skin skin)throws IOException{try{return auth.withLaunchPermission(session,()->{cache.put(account.uuid,new Cached(skin,System.currentTimeMillis()+300_000));return skin;});}catch(AuthException ex){throw ex;}catch(Exception ex){throw new SkinException(SkinException.Code.PROFILE);}}
 private static void validateIdentity(JsonObject json,MicrosoftAccount account)throws SkinException{try{String id=json.get("id").getAsString().replace("-","");if(!id.equalsIgnoreCase(account.uuid.replace("-","")))throw new IllegalArgumentException();}catch(Exception ex){throw new SkinException(SkinException.Code.PROFILE);}}
 private Skin read(JsonObject json,MicrosoftAccount account)throws IOException{validateIdentity(json,account);try{var skins=json.getAsJsonArray("skins");if(skins!=null)for(var item:skins){var value=item.getAsJsonObject();if(!"ACTIVE".equals(value.get("state").getAsString()))continue;Model model=Model.valueOf(value.get("variant").getAsString().toUpperCase(Locale.ROOT));URI url=OfficialSkinTransport.textureUri(value.get("url").getAsString());return new Skin(SkinFile.decode(transport.texture(url)),model,true);}return new Skin(defaultImage(),Model.CLASSIC,false);}catch(SkinException ex){throw ex;}catch(Exception ex){throw new SkinException(SkinException.Code.PROFILE);}}
 public static SkinFile defaultImage()throws SkinException{try(var input=MinecraftSkinService.class.getResourceAsStream("/images/skins/centuria-default.png")){if(input==null)throw new IOException();return SkinFile.decode(input.readNBytes(SkinFile.LIMIT+1));}catch(Exception ex){throw new SkinException(SkinException.Code.IMAGE);}}
}
