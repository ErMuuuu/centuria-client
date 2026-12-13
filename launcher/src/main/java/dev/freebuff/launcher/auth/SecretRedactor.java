package dev.freebuff.launcher.auth;

import java.util.regex.Pattern;

/** Defence in depth: compiled once, applied before diagnostics enter the UI queue. */
public final class SecretRedactor {
    private SecretRedactor(){}
    private static final Pattern BEARER=Pattern.compile("(?i)(Bearer\\s+)[^\\s\"'<>]+");
    private static final String QUOTED_VALUE="(?:\"(?:\\\\.|[^\"\\\\])*+\"|'(?:\\\\.|[^'\\\\])*+')";
    private static final Pattern ARGUMENT=Pattern.compile("(?i)(--(?:accessToken|refreshToken|token|session|password|clientSecret|device_code|user_code)(?:=|\\s+))(?:"+QUOTED_VALUE+"|[^\\s]+)");
    private static final String KEYS="access_token|refresh_token|accessToken|refreshToken|device_code|user_code|authorization_code|client_secret|password|identityToken|id_token|idToken|session_token|sessionToken|RpsTicket|authorization|token";
    private static final String JSON_KEY="(?:\"|')(?:"+KEYS+")(?:\"|')\\s*:\\s*";
    private static final Pattern QUOTED_DOUBLE=Pattern.compile("(?i)("+JSON_KEY+"\")(?:\\\\.|[^\"\\\\])*+");
    private static final Pattern QUOTED_SINGLE=Pattern.compile("(?i)("+JSON_KEY+"')(?:\\\\.|[^'\\\\])*+");
    private static final Pattern AUTHORIZATION=Pattern.compile("(?im)((?<![A-Za-z0-9_\"'])(?:Authorization|Proxy-Authorization)\\s*[:=]\\s*)[^\\r\\n]*");
    private static final Pattern IDENTITY=Pattern.compile("(?i)(identityToken\\s*[:=]\\s*)[^,}\\r\\n]+");
    private static final Pattern ASSIGNMENT=Pattern.compile("(?i)((?<![A-Za-z0-9_])(?:"+KEYS+")\\s*[=:]\\s*)(?:"+QUOTED_VALUE+"|\\[REDACTED\\]|[^\\s&;,\\}\\]]+)");
    private static final Pattern ENCODED=Pattern.compile("(?i)((?:"+KEYS+")(?:%22)?(?:%3A|%3D)(?:%20|%22)*)(?:(?!%26|%22)[^\\s&])+");
    private static final Pattern SESSION=Pattern.compile("(?i)(Session ID is\\s+).*");
    private static final Pattern JWT=Pattern.compile("(?<![A-Za-z0-9_-])[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}(?![A-Za-z0-9_-])");
    public static final class Scope implements AutoCloseable {
        private String token;
        public Scope(String token){this.token=token;}
        public String clean(String text){String value=token;return redact(text==null?null:value==null||value.isEmpty()?text:text.replace(value,"[REDACTED]"));}
        @Override public void close(){token=null;}
        @Override public String toString(){return "Redaction scope [REDACTED]";}
    }
    private static boolean possibleJwt(String text){
        int run=0,components=0;
        for(int i=0;i<text.length();i++){
            char ch=text.charAt(i);boolean word=(ch>='A'&&ch<='Z')||(ch>='a'&&ch<='z')||(ch>='0'&&ch<='9')||ch=='_'||ch=='-';
            if(word){run++;if(components==2&&run>=10)return true;}
            else if(ch=='.'&&run>=10){components++;run=0;}else{components=0;run=0;}
        }
        return false;
    }
    public static String redact(String text){
        if(text==null)return "";
        String lower=text.toLowerCase(java.util.Locale.ROOT),safe=text;
        if(lower.contains("bearer"))safe=BEARER.matcher(safe).replaceAll("$1[REDACTED]");
        if(lower.contains("--"))safe=ARGUMENT.matcher(safe).replaceAll("$1[REDACTED]");
        if(lower.contains("token")||lower.contains("device_code")||lower.contains("user_code")||lower.contains("authorization_code")||lower.contains("secret")||lower.contains("password")||lower.contains("rpsticket")||lower.contains("authorization")){
            safe=QUOTED_DOUBLE.matcher(safe).replaceAll("$1[REDACTED]");
            safe=QUOTED_SINGLE.matcher(safe).replaceAll("$1[REDACTED]");
            if(lower.contains("authorization"))safe=AUTHORIZATION.matcher(safe).replaceAll("$1[REDACTED]");
            if(lower.contains("identitytoken"))safe=IDENTITY.matcher(safe).replaceAll("$1[REDACTED]");
            safe=ASSIGNMENT.matcher(safe).replaceAll("$1[REDACTED]");
            if(lower.indexOf('%')>=0)safe=ENCODED.matcher(safe).replaceAll("$1[REDACTED]");
        }
        if(lower.contains("session id is"))safe=SESSION.matcher(safe).replaceAll("$1[REDACTED]");
        return possibleJwt(safe)?JWT.matcher(safe).replaceAll("[REDACTED]"):safe;
    }
}
