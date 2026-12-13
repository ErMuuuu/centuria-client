package dev.freebuff.launcher.auth;

import com.google.gson.*;
import dev.freebuff.launcher.config.LauncherPaths;
import javafx.beans.property.*;
import javafx.collections.*;
import java.nio.file.*;
import java.util.*;

/** Official metadata only. The original offline accounts.json is never modified or used to authorize play. */
public final class AccountStore {
    private final LauncherPaths paths;private final MicrosoftAuthService auth;
    private final SkinHistory history;
    public SkinHistory skinHistory(){return history;}
    private final ObservableList<MicrosoftAccount> accounts=FXCollections.observableArrayList();
    private final ObjectProperty<MicrosoftAccount> active=new SimpleObjectProperty<>();
    private final javafx.beans.property.ReadOnlyIntegerWrapper skinRevision=new javafx.beans.property.ReadOnlyIntegerWrapper();
    public javafx.beans.property.ReadOnlyIntegerProperty skinRevisionProperty(){return skinRevision.getReadOnlyProperty();}
    public void skinChanged(){skinRevision.set(skinRevision.get()+1);}
    private int legacyCount;private boolean corruptMetadata;
    public AccountStore(LauncherPaths paths){this(paths,MicrosoftAuthService.forPaths(paths));}
    AccountStore(LauncherPaths paths,MicrosoftAuthService auth){this.paths=paths;this.auth=auth;this.history=new SkinHistory(paths.root().resolve("skin-history"));load();}
    private Path metadata(){return paths.root().resolve("microsoft-accounts.json");}
    private void load(){
        try{if(Files.isRegularFile(paths.accountsFile())){
            var old=JsonParser.parseString(Files.readString(paths.accountsFile())).getAsJsonObject();
            if(old.has("accounts")&&old.get("accounts").isJsonArray())legacyCount=old.getAsJsonArray("accounts").size();
        }}catch(Exception ignored){}
        if(!Files.isRegularFile(metadata()))return;
        try{
            JsonObject json=JsonParser.parseString(Files.readString(metadata())).getAsJsonObject();
            for(var entry:json.getAsJsonArray("accounts")){
                JsonObject item=entry.getAsJsonObject();if(!"microsoft".equals(item.get("type").getAsString()))continue;
                var account=new MicrosoftAccount(item.get("username").getAsString(),item.get("uuid").getAsString());if(!accounts.contains(account))accounts.add(account);
            }
            String id=json.has("activeUuid")&&!json.get("activeUuid").isJsonNull()?json.get("activeUuid").getAsString():"";
            active.set(accounts.stream().filter(a->a.uuid.equals(id)).findFirst().orElse(accounts.isEmpty()?null:accounts.get(0)));
        }catch(Exception ex){accounts.clear();active.set(null);corruptMetadata=true;}
    }
    public MicrosoftAuthService auth(){return auth;}
    public int legacyAccountCount(){return legacyCount;}
    public ObservableList<MicrosoftAccount> accounts(){return FXCollections.unmodifiableObservableList(accounts);}
    public ObjectProperty<MicrosoftAccount> activeProperty(){return active;}
    public MicrosoftAccount active(){return active.get();}
    public void register(MicrosoftAccount account){history.allowAccount(account.uuid);int index=accounts.indexOf(account);if(index>=0)accounts.set(index,account);else accounts.add(account);active.set(account);save();}
    public void setActive(MicrosoftAccount account){if(account!=null&&!accounts.contains(account))throw new IllegalArgumentException("Unregistered account");active.set(account);save();}
    public void signOut(MicrosoftAccount account)throws AuthException{auth.signOut(account.uuid);accounts.remove(account);if(account.equals(active.get()))active.set(accounts.isEmpty()?null:accounts.get(0));save();}
    /** Worker-side revocation/erasure followed by an FX-thread metadata commit. */
    public Runnable prepareForget(MicrosoftAccount account)throws java.io.IOException{
        auth.signOut(account.uuid);history.clearAccount(account.uuid);
        return ()->{accounts.remove(account);if(account.equals(active.get()))active.set(accounts.isEmpty()?null:accounts.getFirst());save();skinChanged();};
    }
    public void save(){
        JsonObject json=new JsonObject();json.addProperty("version",1);JsonArray entries=new JsonArray();
        for(var account:accounts){JsonObject item=new JsonObject();item.addProperty("type","microsoft");item.addProperty("username",account.username);item.addProperty("uuid",account.uuid);entries.add(item);}
        json.add("accounts",entries);json.addProperty("activeUuid",active.get()==null?null:active.get().uuid);
        Path temp=null;try{
            Files.createDirectories(paths.root());if(corruptMetadata){Files.copy(metadata(),metadata().resolveSibling("microsoft-accounts-before-recovery-"+System.currentTimeMillis()+".json"));corruptMetadata=false;}
            temp=Files.createTempFile(paths.root(),"account-metadata-",".tmp");Files.writeString(temp,new GsonBuilder().setPrettyPrinting().create().toJson(json));Files.move(temp,metadata(),StandardCopyOption.REPLACE_EXISTING);
        }catch(Exception ex){throw new IllegalStateException("Unable to save account metadata");}
        finally{if(temp!=null)try{Files.deleteIfExists(temp);}catch(Exception ignored){}}
    }
}
