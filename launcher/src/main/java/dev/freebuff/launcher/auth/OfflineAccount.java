package dev.freebuff.launcher.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * An offline ("cracked") account: a username with a deterministic offline
 * UUID. This mirrors exactly what the vanilla launcher and AuthLib compute
 * in offline mode, so the game shows the correct name and skin silhouette.
 *
 * <p>The UUID is {@code UUID.nameUUIDFromBytes("OfflinePlayer:" + username)}
 * — the identical algorithm Mojang's server uses to identify offline
 * players, so worlds created through this launcher match any other offline
 * session with the same username.</p>
 *
 * <p>Instances are serialized to {@code accounts.json} via Gson; fields are
 * public package-style by design (the same convention {@link
 * dev.freebuff.launcher.profile.Profile} uses).</p>
 */
public final class OfflineAccount implements Account {

    /** In-game username (3–16 chars, [A-Za-z0-9_]). */
    public String username;
    /** Deterministic offline UUID string; derived from {@link #username}. */
    public String uuid;
    /**
     * Optional custom skin: a local file path or an https URL of a Minecraft
     * skin texture. Empty string means "use the default Steve/Alex skin".
     */
    public String skinPathOrUrl = "";

    /**
     * Cached decoded skin for the 3D preview: written by
     * {@link #decodeSkin()} on a worker thread, polled by the render loop.
     * Both fields are volatile so the cross-thread handoff is safe.
     * {@link #decodedSkinFrom} records the source the cache was built from,
     * giving pollers a loop-free change signal (source != decoded → needs
     * decode) instead of a revision counter that the decode itself bumps.
     */
    private transient volatile javafx.scene.image.Image skinImage;
    private transient volatile String decodedSkinFrom;
    private transient volatile long skinRevision;

    /** Gson requires the no-arg constructor. */
    public OfflineAccount() {
    }

    public OfflineAccount(String username) {
        this(username, "");
    }

    public OfflineAccount(String username, String skinPathOrUrl) {
        this.username = username;
        this.uuid = offlineUuid(username);
        this.skinPathOrUrl = skinPathOrUrl == null ? "" : skinPathOrUrl;
    }

    /**
     * Computes the offline UUID Mojang uses for players without a session:
     * an MD5-based name UUID over {@code "OfflinePlayer:<name>"}.
     */
    public static String offlineUuid(String username) {
        return UUID.nameUUIDFromBytes(
                ("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8)).toString();
    }

    @Override
    public String username() {
        return this.username;
    }

    @Override
    public String uuid() {
        return this.uuid;
    }

    /** Offline sessions carry no real token; Minecraft accepts a dummy. */
    @Override
    public String accessToken() {
        return "0";
    }

    @Override
    public String skinPathOrUrl() {
        return this.skinPathOrUrl == null ? "" : this.skinPathOrUrl;
    }

    /** Renaming re-derives the UUID (identity follows the name offline). */
    public void rename(String newUsername) {
        this.username = newUsername;
        this.uuid = offlineUuid(newUsername);
    }

    /**
     * @return the current decoded skin image for 3D preview, or null when
     *         no custom skin is set (the caller falls back to Steve).
     */
    public javafx.scene.image.Image skinImage() {
        return this.skinImage;
    }

    /**
     * @return a monotonically increasing counter bumped whenever the skin
     *         cache is (re)built or cleared, for diagnostics.
     */
    public long skinRevision() {
        return this.skinRevision;
    }

    /**
     * Drops the cached skin (the 3D preview falls back to the default
     * texture until the next {@link #decodeSkin()} run).
     */
    public void invalidateSkin() {
        this.skinImage = null;
        this.skinRevision++;
    }

    /**
     * Decodes the skin texture from {@link #skinPathOrUrl} into the cache.
     * <b>Blocking</b> (network fetch for URLs) — call from a worker thread.
     * Never throws: an unreadable source leaves the cache cleared.
     */
    public void decodeSkin() {
        String source = this.skinPathOrUrl == null ? "" : this.skinPathOrUrl.trim();
        if (source.isEmpty()) {
            this.skinImage = null;
            this.decodedSkinFrom = "";
            return;
        }
        try {
            String uri = source.contains("://")
                    ? source
                    : java.nio.file.Path.of(source).toAbsolutePath().toUri().toString();
            javafx.scene.image.Image image = new javafx.scene.image.Image(uri, false);
            // A valid skin is 64x64 (or legacy 64x32); anything narrower
            // cannot carry the box-UV layout the 3D preview samples.
            if (image.isError() || image.getWidth() < 64 || image.getHeight() < 16) {
                this.skinImage = null;
            } else {
                this.skinImage = image;
            }
            this.decodedSkinFrom = source;
            this.skinRevision++;
        } catch (Exception e) {
            this.skinImage = null;
            this.decodedSkinFrom = source;
            this.skinRevision++;
        }
    }

    /** @return the source string the current skin cache was decoded from. */
    public String decodedSkinFrom() {
        return this.decodedSkinFrom;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof OfflineAccount account
                && this.username.equalsIgnoreCase(account.username);
    }

    @Override
    public int hashCode() {
        return this.username.toLowerCase().hashCode();
    }

    @Override
    public String toString() {
        return this.username;
    }
}
