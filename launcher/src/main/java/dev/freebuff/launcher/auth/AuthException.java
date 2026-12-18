package dev.freebuff.launcher.auth;

import java.io.IOException;

/** Public errors contain only stable codes, fixed service labels and HTTP status, never server bodies or nested exceptions. */
public final class AuthException extends IOException {
    public enum Code { CONFIGURATION, CANCELLED, EXPIRED_CODE, SIGN_IN_REQUIRED, SESSION_SIGN_IN_REQUIRED, NETWORK, CHILD_ACCOUNT,
        XBOX_PROFILE, APP_NOT_APPROVED, FORBIDDEN, NO_OWNERSHIP, NO_PROFILE, STORAGE, UNSUPPORTED_OS,
        UNSAFE_ENDPOINT, OFFLINE_DISABLED, INVALID_RESPONSE, RATE_LIMITED, SERVICE_UNAVAILABLE }
    public enum Stage { MICROSOFT, XBOX_DEVICE, XBOX, XSTS, MINECRAFT, OWNERSHIP, PROFILE, UNKNOWN;
        static Stage from(String value) { try { return valueOf(value); } catch (IllegalArgumentException | NullPointerException ignored) { return UNKNOWN; } }
    }
    private final Stage stage;
    private final int httpStatus;
    private final Code code;
    public AuthException(Code code) { this(code, Stage.UNKNOWN, 0); }
    private AuthException(Code code, Stage stage, int httpStatus) {
        super("auth.error." + code.name() + (httpStatus == 403 ? " [HTTP 403; stage=" + stage.name() + "]" : ""));
        this.code=code; this.stage=stage; this.httpStatus=httpStatus;
    }
    AuthException at403Stage(String stage) { return new AuthException(code, Stage.from(stage), 403); }
    public Stage stage() { return stage; }
    public int httpStatus() { return httpStatus; }
    public Code code() { return code; }
    public String messageKey() { return "auth.error." + code.name(); }
}
