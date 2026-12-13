package dev.freebuff.launcher.modpack;

import java.util.ArrayList;
import java.util.List;

/**
 * A playable modpack: one Minecraft version + Fabric loader, its own mods
 * directory and game directory. Serialized to {@code modpacks.json} via
 * Gson (public fields, same convention as the rest of the launcher).
 */
public final class Modpack {
    public String id=java.util.UUID.randomUUID().toString();
    public String storageId(){
        if(id==null||!id.matches("[0-9a-fA-F\\-]{36}"))id=java.util.UUID.randomUUID().toString();
        return id;
    }

    /** Unique pack name — also the directory name (sanitized) under modpacks/. */
    public String name;
    /** Minecraft version this pack launches (e.g. "1.21.1"). */
    public String mcVersion;
    /** Mod loader — "fabric" (the engine reserves other loaders). */
    public String loader = "fabric";
    /** Fabric Loader version to inject (e.g. "0.16.10"). */
    public String loaderVersion = "0.16.10";
    /** Epoch millis when the pack was created. */
    public long createdAt;
    /** Epoch millis of the last launch (0 = never played). */
    public long lastPlayed;
    /** Hash of local source profile path; used only to avoid repeat migration. */
    public String importSourceId="";
    public String importSourceLauncher="";
    public String presetId="";
    public boolean presetVisited,presetReady;
    public int presetRevision;
    public boolean pinned;
    public boolean preferred;
    /** Cumulative milliseconds the game has run for this pack. */
    public long playtimeMs;
    /** Optional absolute path to a custom banner/cover image (png/jpg). */
    public String bannerPath = "";
    /** Epoch millis the current (or last) session started; 0 = not running. */
    public transient long sessionStart;
    public transient volatile boolean busy;
    public transient final java.util.concurrent.atomic.AtomicBoolean operation = new java.util.concurrent.atomic.AtomicBoolean();
    /**
     * Per-mod install metadata keyed by lowercase jar filename: ISO-8601
     * install timestamp. Plain map so Gson round-trips it losslessly.
     */
    public java.util.Map<String, Long> modInstalledAt = new java.util.HashMap<>();

    /** Filenames of installed mods (mirror of the pack's mods directory). */
    public List<String> mods = new ArrayList<>();

    /**
     * Feature-toggle state: feature id (see {@code FeatureCatalog}) → the
     * jar filename installed for it in this pack's {@code mods/} directory.
     * Toggle-off moves that jar to {@code disabled_mods/} (never deletes).
     */
    public java.util.Map<String, String> featureJars = new java.util.HashMap<>();

    /** Gson requires the no-arg constructor. */
    public Modpack() {
    }

    public Modpack(String name, String mcVersion, String loaderVersion) {
        this.name = name;
        this.mcVersion = mcVersion;
        this.loaderVersion = loaderVersion;
        this.createdAt = System.currentTimeMillis();
    }

    /** @return human-readable label used across the UI. */
    public String displayName() {
        return this.name;
    }

    /** Starts (or restarts) the playtime clock. */
    public void sessionBegin() {
        this.sessionStart = System.currentTimeMillis();
    }

    /**
     * Folds the open session into {@link #playtimeMs} and stops the clock.
     *
     * @return the session duration that was added
     */
    public long sessionEnd() {
        if (this.sessionStart <= 0) {
            return 0;
        }
        long delta = System.currentTimeMillis() - this.sessionStart;
        this.playtimeMs += delta;
        this.sessionStart = 0;
        return delta;
    }

    /** @return total accumulated playtime in milliseconds (live when playing). */
    public long playtimeMs() {
        return this.playtimeMs + (this.sessionStart > 0
                ? System.currentTimeMillis() - this.sessionStart : 0);
    }
}
