package dev.freebuff.runtime;

import com.google.gson.*;
import java.nio.file.*;

/** Native multiplayer identity and the per-pack local profile router. */
public final class RuntimeServerProfiles {
    private static final ServerProfileSession session=new ServerProfileSession();
    private static String status="";
    private static long nextTick;
    private static boolean recovered;
    private static Path returnFile(){return RuntimeProfiles.directory().resolve("centuria-server-return.json");}
    private RuntimeServerProfiles(){}
    static ServerProfileStore links()throws Exception{return new ServerProfileStore(RuntimeProfiles.directory().resolve("centuria-server-profiles.json"));}
    static String current(){
        if(RuntimeHooks.player==null||RuntimeHooks.callQuiet(RuntimeHooks.client,new String[]{"getServer","getSingleplayerServer","method_1576"})!=null)return null;
        Object server=RuntimeHooks.callQuiet(RuntimeHooks.client,new String[]{"getCurrentServerEntry","getCurrentServer","getCurrentServerInfo","method_1558"});
        if(server==null)server=RuntimeHooks.get(RuntimeHooks.client,"currentServer","serverData","currentServerInfo","field_3763");
        Object address=RuntimeHooks.get(server,"address","ip","field_3761");
        try{return address instanceof String?ServerProfileStore.normalize((String)address):null;}catch(IllegalArgumentException invalid){return null;}
    }
    static String linkedName(){try{String address=current();if(address==null)return RuntimeUi.tr()?"Bir sunucuya bağlan":"Join a multiplayer server";String id=links().profile(address);if(id==null)return RuntimeUi.tr()?"Bu sunucuya profil bağlı değil":"No profile linked here";for(JsonObject p:RuntimeProfiles.store().list())if(id.equals(p.get("id").getAsString()))return p.get("name").getAsString();return RuntimeUi.tr()?"Bağlı profil silinmiş":"Linked profile was deleted";}catch(Exception invalid){return RuntimeUi.tr()?"Sunucu eşlemesi okunamadı":"Server links could not be read";}}
    static void bind(String id)throws Exception{String address=current();if(address==null)throw new IllegalStateException(RuntimeUi.tr()?"Önce çok oyunculu sunucuya bağlan":"Join a multiplayer server first");links().bind(address,id);status=RuntimeUi.tr()?"Sunucu profili bağlandı; sonraki girişte otomatik uygulanır":"Server profile linked; applies automatically on next join";}
    static void unbind()throws Exception{String address=current();if(address==null)throw new IllegalStateException(RuntimeUi.tr()?"Önce bir sunucuya bağlan":"Join a multiplayer server first");ServerProfileStore store=links();Files.deleteIfExists(returnFile());store.unbind(address);session.unlinked(address);status=RuntimeUi.tr()?"Sunucu profil bağlantısı kaldırıldı":"Server profile link removed";}
    static String status(){return status;}
    static void tick(){
        if(RuntimeHooks.legacy||System.currentTimeMillis()<nextTick)return;nextTick=System.currentTimeMillis()+500;
        try{
            boolean editing=RuntimeUi.hudEditing()||RuntimeHud.screen()!=null&&RuntimeWorkbench.open(RuntimeHud.screen());
            if(!recovered){if(editing)return;if(Files.exists(returnFile(),LinkOption.NOFOLLOW_LINKS)){RuntimeProfiles.apply(WorkshopFiles.read(returnFile(),65536));Files.delete(returnFile());}recovered=true;}
            session.update(current(),editing,new ServerProfileSession.Adapter(){
            public JsonObject linked(String address)throws Exception{String id=links().profile(address);if(id!=null)for(JsonObject p:RuntimeProfiles.store().list())if(id.equals(p.get("id").getAsString()))return p;return null;}
            public void checkpoint(JsonObject profile)throws Exception{if(profile==null)Files.deleteIfExists(returnFile());else WorkshopFiles.write(returnFile(),ProfileStore.validate(profile));}
            public JsonObject snapshot()throws Exception{return RuntimeProfiles.snapshot("Before server join");}
            public void apply(JsonObject profile)throws Exception{RuntimeProfiles.apply(profile);status=(RuntimeUi.tr()?"Profil uygulandı: ":"Profile applied: ")+profile.get("name").getAsString();}
        });}catch(Exception failure){status=RuntimeUi.tr()?"Otomatik profil uygulanamadı; mevcut ayarlar korundu":"Automatic profile failed; current settings kept";RuntimeHooks.warn("server-profile",failure);}
    }
}
