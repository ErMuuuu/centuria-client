package dev.freebuff.launcher.auth;

/**
 * Shared identity contract. Only a verified Microsoft session can authorize
 * launching; OfflineAccount remains a legacy data/skin model, not a login path.
 */
public interface Account {

    /** @return the in-game username (exactly what Minecraft displays). */
    String username();

    /** @return the account UUID string passed as {@code --uuid}. */
    String uuid();

    /** @return the access token passed as {@code --accessToken} ("0" offline). */
    String accessToken();

    /**
     * @return an optional custom skin texture: a local file path or an https
     *         URL of a 64x64 (or legacy 64x32) Minecraft skin, or null to use
     *         the default Steve/Alex texture.
     */
    String skinPathOrUrl();
}
