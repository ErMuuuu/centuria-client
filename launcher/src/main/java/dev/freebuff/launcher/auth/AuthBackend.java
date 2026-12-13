package dev.freebuff.launcher.auth;

import com.google.gson.JsonObject;
import java.net.URI;
import java.util.function.Consumer;

interface AuthBackend {
    default SkinTransport skinTransport(MicrosoftAuthService auth){return SkinTransport.unavailable();}
    record DevicePrompt(String userCode,URI verificationUri,long expiresAt) {
        @Override public String toString(){return "Microsoft device prompt [REDACTED]";}
    }
    final class Result {
        final MicrosoftAccount profile;final JsonObject state;final String gameToken;final long expiresAt;final String xuid;
        Result(MicrosoftAccount profile,JsonObject state,String gameToken,long expiresAt,String xuid){this.profile=profile;this.state=state;this.gameToken=gameToken;this.expiresAt=expiresAt;this.xuid=xuid;}
        @Override public String toString(){return "Authentication result [REDACTED]";}
    }
    Result login(String clientId,MicrosoftAuthService.LoginAttempt attempt,Consumer<DevicePrompt> prompt,Consumer<String> stage)throws AuthException;
    Result refresh(String clientId,JsonObject state,MicrosoftAuthService.LoginAttempt attempt)throws AuthException;
}
