package dev.freebuff.launcher.auth;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import net.lenni0451.commons.httpclient.*;
import net.lenni0451.commons.httpclient.requests.HttpRequest;
import net.lenni0451.commons.httpclient.retry.RetryConfig;

/** Authentication-only client. Redirects and transport overrides cannot widen the token destinations. */
final class AuthNetwork extends HttpClient {
    private static final Map<String,String> ENDPOINTS=Map.of(
        "login.microsoftonline.com/consumers/oauth2/v2.0/devicecode","POST",
        "login.microsoftonline.com/consumers/oauth2/v2.0/token","POST",
        "device.auth.xboxlive.com/device/authenticate","POST",
        "user.auth.xboxlive.com/user/authenticate","POST",
        "xsts.auth.xboxlive.com/xsts/authorize","POST",
        "api.minecraftservices.com/launcher/login","POST",
        "api.minecraftservices.com/entitlements/mcstore","GET",
        "api.minecraftservices.com/minecraft/profile","GET");
    private final MicrosoftAuthService.LoginAttempt attempt;
    AuthNetwork(MicrosoftAuthService.LoginAttempt attempt){
        this.attempt=attempt;setConnectTimeout(10_000);setReadTimeout(20_000);setCookieManager(null);
        setFollowRedirects(false);setIgnoreInvalidSSL(false);setRetryHandler(new RetryConfig(0,0));
        setHeader("User-Agent","CenturiaLauncher/1.0 MinecraftAuth/5.0.2");setHeader("Accept","application/json");
    }
    static void validate(URI uri,String method)throws AuthException{
        if(!"https".equals(uri.getScheme())||uri.getUserInfo()!=null||uri.getFragment()!=null||uri.getRawQuery()!=null
            ||(uri.getPort()!=-1&&uri.getPort()!=443)||!method.equals(ENDPOINTS.get(uri.getHost()+uri.getRawPath())))
            throw new AuthException(AuthException.Code.UNSAFE_ENDPOINT);
    }
    static URI verificationUri(String text)throws AuthException{
        try{
            URI uri=URI.create(text);String host=uri.getHost();
            if(!"https".equals(uri.getScheme())||uri.getUserInfo()!=null||uri.getFragment()!=null||uri.getRawQuery()!=null||(uri.getPort()!=-1&&uri.getPort()!=443)
                ||!("microsoft.com".equals(host)||"www.microsoft.com".equals(host)||"login.microsoftonline.com".equals(host)||"login.live.com".equals(host)))
                throw new AuthException(AuthException.Code.UNSAFE_ENDPOINT);
            return uri;
        }catch(IllegalArgumentException ex){throw new AuthException(AuthException.Code.UNSAFE_ENDPOINT);}
    }
    @Override public HttpResponse execute(HttpRequest request)throws IOException{
        attempt.check();try{validate(request.getURL().toURI(),request.getMethod());}catch(java.net.URISyntaxException ex){throw new AuthException(AuthException.Code.UNSAFE_ENDPOINT);}
        request.setFollowRedirects(false);request.setIgnoreInvalidSSL(false);request.setCookieManager(null);
        HttpResponse response=super.execute(request);attempt.check();
        if(response.getStatusCode()/100==3)throw new AuthException(AuthException.Code.UNSAFE_ENDPOINT);
        return response;
    }
}
