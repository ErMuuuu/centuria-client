package dev.freebuff.launcher.auth;

import com.google.gson.JsonObject;
import java.util.function.Consumer;
import java.util.Set;
import java.util.Locale;
import net.lenni0451.commons.httpclient.HttpClient;
import net.lenni0451.commons.httpclient.exceptions.HttpRequestException;
import net.raphimc.minecraftauth.java.JavaAuthManager;
import net.raphimc.minecraftauth.msa.data.MsaEnvironment;
import net.raphimc.minecraftauth.msa.model.*;
import net.raphimc.minecraftauth.msa.service.impl.DeviceCodeMsaAuthService;
import net.raphimc.minecraftauth.msa.request.MsaDeviceCodeTokenRequest;
import net.raphimc.minecraftauth.msa.exception.MsaRequestException;
import net.raphimc.minecraftauth.xbl.exception.XblRequestException;
import net.raphimc.minecraftauth.util.http.exception.ApiHttpRequestException;

/** All Microsoft/Xbox/Minecraft protocol operations use pinned MinecraftAuth. */
final class MinecraftAuthBackend implements AuthBackend {
    @Override public SkinTransport skinTransport(MicrosoftAuthService auth){return officialTransport?new OfficialSkinTransport(auth):SkinTransport.unavailable();}
    /** MinecraftAuth's token model omits the optional Xbox user ID, so retain only that verified claim. */
    private static final class ClaimsClient extends HttpClient {
        private final HttpClient delegate;private String xuid;private String requestStage="UNKNOWN";
        ClaimsClient(HttpClient delegate,String xuid){this.delegate=delegate;this.xuid=validXuid(xuid);}
        static String validXuid(String value){return value!=null&&value.matches("[0-9]{1,20}")?value:"";}
        @Override public net.lenni0451.commons.httpclient.HttpResponse execute(net.lenni0451.commons.httpclient.requests.HttpRequest request)throws java.io.IOException{
            // Retain fixed service labels only, never URLs, headers or bodies.
            requestStage=switch(request.getURL().getHost()) {
                case "login.microsoftonline.com" -> "MICROSOFT";
                case "device.auth.xboxlive.com" -> "XBOX_DEVICE";
                case "user.auth.xboxlive.com" -> "XBOX";
                case "xsts.auth.xboxlive.com" -> "XSTS";
                case "api.minecraftservices.com" -> switch(request.getURL().getPath()) {
                    case "/launcher/login" -> "MINECRAFT";
                    case "/entitlements/mcstore" -> "OWNERSHIP";
                    case "/minecraft/profile" -> "PROFILE";
                    default -> "UNKNOWN";
                };
                default -> "UNKNOWN";
            };
            var response=delegate.execute(request);
            if(response.getStatusCode()/100==2&&request.getURL().getHost().equals("xsts.auth.xboxlive.com"))try{
                var json=com.google.gson.JsonParser.parseString(response.getDecodedContent().getAsString()).getAsJsonObject();
                var claim=json.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject();
                if(claim.has("xid"))xuid=validXuid(claim.get("xid").getAsString());
            }catch(RuntimeException ignored){}
            return response;
        }
    }
    private final java.util.function.Function<MicrosoftAuthService.LoginAttempt,HttpClient> clients;
    private final boolean officialTransport;
    MinecraftAuthBackend(){this.clients=AuthNetwork::new;this.officialTransport=true;}
    MinecraftAuthBackend(java.util.function.Function<MicrosoftAuthService.LoginAttempt,HttpClient> clients){this.clients=clients;this.officialTransport=false;}
    private MsaApplicationConfig config(String id){return new MsaApplicationConfig(id,"XboxLive.signin offline_access",null,null,MsaEnvironment.MICROSOFT_ONLINE_CONSUMERS);}
    @Override public Result login(String id,MicrosoftAuthService.LoginAttempt attempt,Consumer<DevicePrompt> prompt,Consumer<String> stages)throws AuthException{
        String stage="MICROSOFT";
        try{
            attempt.check();stages.accept(stage);ClaimsClient http=new ClaimsClient(clients.apply(attempt),"");
            DeviceCodeMsaAuthService flow=new DeviceCodeMsaAuthService(http,config(id),code->{});
            MsaDeviceCode code=flow.requestDeviceCode();attempt.check();
            prompt.accept(new DevicePrompt(code.getUserCode(),AuthNetwork.verificationUri(code.getVerificationUri()),code.getExpireTimeMs()));
            MsaToken token=poll(http,config(id),code,attempt);
            JavaAuthManager manager=JavaAuthManager.create(http).msaApplicationConfig(config(id)).login(token);
            return verify(manager,attempt,stages,http);
        }catch(Exception ex){throw safe(ex,stage);}
    }
    private MsaToken poll(HttpClient http,MsaApplicationConfig config,MsaDeviceCode code,MicrosoftAuthService.LoginAttempt attempt)throws Exception{
        long interval=Math.max(1000,code.getIntervalMs());
        while(System.currentTimeMillis()<code.getExpireTimeMs()){
            attempt.check();
            try{
                var request=new MsaDeviceCodeTokenRequest(config,code);
                request.setContent(new net.lenni0451.commons.httpclient.content.impl.URLEncodedFormContent(java.util.Map.of(
                    "client_id",config.getClientId(),"grant_type","urn:ietf:params:oauth:grant-type:device_code","device_code",code.getDeviceCode())));
                return http.executeAndHandle(request);
            }
            catch(MsaRequestException ex){
                if("slow_down".equals(ex.getError()))interval+=5000;
                else if(!"authorization_pending".equals(ex.getError()))throw ex;
            }
            Thread.sleep(Math.min(interval,Math.max(1,code.getExpireTimeMs()-System.currentTimeMillis())));
        }throw new AuthException(AuthException.Code.EXPIRED_CODE);
    }
    @Override public Result refresh(String id,JsonObject state,MicrosoftAuthService.LoginAttempt attempt)throws AuthException{
        try{
            if(!state.has("msaApplicationConfig"))throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);
            JsonObject saved=state.getAsJsonObject("msaApplicationConfig");
            if(!id.equals(saved.get("clientId").getAsString()))throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);
            // Never trust endpoint, scope, secret, or tenant values loaded from disk.
            state.add("msaApplicationConfig",MsaApplicationConfig.toJson(config(id)));
            ClaimsClient http=new ClaimsClient(clients.apply(attempt),state.has("centuriaXuid")?state.get("centuriaXuid").getAsString():"");
            JavaAuthManager manager=JavaAuthManager.fromJson(http,state);
            return verify(manager,attempt,s->{},http);
        }catch(Exception ex){throw safe(ex,"MICROSOFT");}
    }
    private Result verify(JavaAuthManager manager,MicrosoftAuthService.LoginAttempt attempt,Consumer<String> stages,ClaimsClient http)throws AuthException{
        String stage="XBOX";
        try{
            attempt.check();stages.accept(stage);manager.getXblUserToken().getUpToDate();
            stage="XSTS";stages.accept(stage);manager.getJavaXstsToken().getUpToDate();
            stage="MINECRAFT";stages.accept(stage);var token=manager.getMinecraftToken().getUpToDate();
            if(token.getExpireTimeMs()<=System.currentTimeMillis()+30_000){manager.getMinecraftToken().refresh();token=manager.getMinecraftToken().getCached();}
            stage="OWNERSHIP";stages.accept(stage);
            // These holders otherwise have infinite cache lifetimes. Recheck rights on every launch.
            manager.getMinecraftEntitlements().refresh();Set<String> rights=manager.getMinecraftEntitlements().getCached().getItems();
            if(!rights.contains("game_minecraft")&&!rights.contains("product_minecraft"))throw new AuthException(AuthException.Code.NO_OWNERSHIP);
            stage="PROFILE";stages.accept(stage);manager.getMinecraftProfile().refresh();var profile=manager.getMinecraftProfile().getCached();
            if(profile==null||profile.getId()==null||profile.getName()==null)throw new AuthException(AuthException.Code.NO_PROFILE);
            if(token.getToken()==null||token.getToken().isBlank()||token.getExpireTimeMs()<=System.currentTimeMillis()+30_000)throw new AuthException(AuthException.Code.SIGN_IN_REQUIRED);
            attempt.check();JsonObject saved=JavaAuthManager.toJson(manager);saved.addProperty("centuriaXuid",http.xuid);
            return new Result(new MicrosoftAccount(profile.getName(),profile.getId().toString()),saved,token.getToken(),token.getExpireTimeMs(),http.xuid);
        }catch(Exception ex){throw safe(ex,http.requestStage);}
    }
    static AuthException safe(Throwable failure,String stage){
        if(failure instanceof AuthException ex)return ex;
        AuthException result=classify(failure,stage);
        return failure instanceof HttpRequestException http && http.getResponse().getStatusCode()==403
            ? result.at403Stage(stage) : result;
    }
    private static AuthException classify(Throwable failure,String stage){
        if(failure instanceof InterruptedException||Thread.currentThread().isInterrupted())return new AuthException(AuthException.Code.CANCELLED);
        if(failure instanceof XblRequestException ex){
            long code=ex.getErrorCode();
            if(code==XblRequestException.XO_E_ACCOUNT_PARENTALLY_RESTRICTED||code==XblRequestException.XO_E_ACCOUNT_CHILD_NOT_IN_FAMILY||code==XblRequestException.XO_E_ACCOUNT_AGE_VERIFICATION_REQUIRED||code==XblRequestException.XO_E_ACCOUNT_CURFEW)return new AuthException(AuthException.Code.CHILD_ACCOUNT);
            if(code==XblRequestException.XO_E_ACCOUNT_CREATION_REQUIRED)return new AuthException(AuthException.Code.XBOX_PROFILE);
        }
        if(failure instanceof MsaRequestException ex){
            return new AuthException(switch(ex.getError()){
                case "authorization_declined","access_denied"->AuthException.Code.CANCELLED;
                case "expired_token","code_expired"->AuthException.Code.EXPIRED_CODE;
                case "invalid_grant","interaction_required"->AuthException.Code.SIGN_IN_REQUIRED;
                case "invalid_client","unauthorized_client","invalid_scope"->AuthException.Code.CONFIGURATION;
                default->ex.getResponse().getStatusCode()==403?AuthException.Code.FORBIDDEN:
                    ex.getResponse().getStatusCode()==429?AuthException.Code.RATE_LIMITED:
                    ex.getResponse().getStatusCode()>=500?AuthException.Code.SERVICE_UNAVAILABLE:AuthException.Code.INVALID_RESPONSE;
            });
        }
        if(failure instanceof HttpRequestException ex){
            int status=ex.getResponse().getStatusCode();
            if(status==403){
                String detail=failure instanceof ApiHttpRequestException api?api.getErrorMessage():"";
                // Minecraft can also return only errorMessage, which the library wraps in a different exception.
                try{String body=ex.getResponse().getDecodedContent().getAsString();if(body.length()<8192){var json=com.google.gson.JsonParser.parseString(body).getAsJsonObject();if(json.has("errorMessage"))detail=json.get("errorMessage").getAsString();}}catch(Exception ignored){}
                if("MINECRAFT".equals(stage)&&detail!=null&&detail.toLowerCase(Locale.ROOT).contains("invalid app registration"))return new AuthException(AuthException.Code.APP_NOT_APPROVED);
                return new AuthException(AuthException.Code.FORBIDDEN);
            }
            if(status==401)return new AuthException(AuthException.Code.SIGN_IN_REQUIRED);
            if(status==404&&"PROFILE".equals(stage))return new AuthException(AuthException.Code.NO_PROFILE);
            if(status==429)return new AuthException(AuthException.Code.RATE_LIMITED);
            if(status>=500)return new AuthException(AuthException.Code.SERVICE_UNAVAILABLE);
            return new AuthException(AuthException.Code.INVALID_RESPONSE);
        }
        if(failure instanceof java.io.IOException)return new AuthException(AuthException.Code.NETWORK);
        return new AuthException(AuthException.Code.INVALID_RESPONSE);
    }
}
