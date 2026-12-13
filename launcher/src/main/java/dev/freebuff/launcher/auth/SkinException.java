package dev.freebuff.launcher.auth;
import java.io.IOException;
/** Stable, translated diagnostics only; no response bodies, file paths or credentials. */
public final class SkinException extends IOException {
 public enum Code { IMAGE, LEGACY, NETWORK, FORBIDDEN, RATE_LIMITED, SERVICE, PROFILE, TEXTURE, CONFIRMATION }
 private final Code code;
 public SkinException(Code code){super("studio.error."+code.name());this.code=code;}
 public Code code(){return code;}
}
