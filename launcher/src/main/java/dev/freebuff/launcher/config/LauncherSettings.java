package dev.freebuff.launcher.config;

import dev.freebuff.launcher.util.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Launcher-wide settings persisted to {@code settings.json}: RAM bounds,
 * UI language, theme and accent color. {@link LauncherSettings} is the Gson
 * POJO; the nested {@code Store} adds JavaFX-friendly accessors with change
 * notification so the shell can restyle live.
 */
public final class LauncherSettings {
    /** Centuria's public application ID, never a client secret. */
    private String microsoftClientId = "0b0a84c6-4185-4fb0-81e8-a45cb2e96e21";
    public String microsoftClientId(){return microsoftClientId;}
    void setMicrosoftClientId(String value){microsoftClientId=value==null?"":value.trim();}

    /** JVM initial heap in MB ({@code -Xms}). */
    private int minMemoryMb = 1024;
    /** JVM max heap in MB ({@code -Xmx}). */
    private int maxMemoryMb = 4096;
    /** UI language key ({@link dev.freebuff.launcher.ui.Lang} codes). */
    private String language = "en";
    /** {@code dark} or {@code light}. */
    private String theme = "system";
    private int themeModeVersion;
    private boolean reducedMotion;
    private boolean automaticMemory;
    private boolean minimizeOnLaunch = true;
    private boolean discordPresence = false;
    private boolean discordShowPackName;
    private boolean rememberWindow = true;
    private boolean restoreOnGameExit = true;
    private WindowState windowState;
    public record WindowState(double x,double y,double width,double height,boolean maximized){
        public boolean valid(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(width)&&Double.isFinite(height)&&width>0&&height>0&&width<=100000&&height<=100000;}
    }
    public boolean discordPresence(){return discordPresence;}
    void setDiscordPresence(boolean value){discordPresence=value;}
    public boolean discordShowPackName(){return discordShowPackName;}
    void setDiscordShowPackName(boolean value){discordShowPackName=value;}
    public boolean rememberWindow(){return rememberWindow;}
    void setRememberWindow(boolean value){rememberWindow=value;}
    public boolean restoreOnGameExit(){return restoreOnGameExit;}
    void setRestoreOnGameExit(boolean value){restoreOnGameExit=value;}
    public WindowState windowState(){return windowState;}
    void setWindowState(WindowState value){windowState=value!=null&&value.valid()?value:null;}
    public boolean automaticMemory(){return automaticMemory;}
    void setAutomaticMemory(boolean value){automaticMemory=value;}
    public boolean minimizeOnLaunch(){return minimizeOnLaunch;}
    void setMinimizeOnLaunch(boolean value){minimizeOnLaunch=value;}
    public boolean reducedMotion(){return reducedMotion;}
    void setReducedMotion(boolean value){reducedMotion=value;}
    /** Accent color as {@code #rrggbb}. */
    private String accentColor = "#c6a77a";
    /** Background gradient start (top-left) as {@code #rrggbb}. */
    private String gradientFrom = "#16181c";
    /** Background gradient end (bottom-right) as {@code #rrggbb}. */
    private String gradientTo = "#101215";

    public int minMemoryMb() {
        return this.minMemoryMb;
    }

    public int maxMemoryMb() {
        return this.maxMemoryMb;
    }

    public String language() {
        return this.language;
    }

    public String theme() {
        return this.theme;
    }

    public String accentColor() {
        return this.accentColor;
    }

    public String gradientFrom() {
        return this.gradientFrom;
    }

    public String gradientTo() {
        return this.gradientTo;
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    /** Loads settings from disk, falling back to defaults. */
    public static LauncherSettings load(Path file) {
        if (Files.exists(file)) {
            try {
                LauncherSettings loaded = Json.readFile(file, LauncherSettings.class);
                if (loaded != null) {
                    loaded.clamp();
                    return loaded;
                }
            } catch (IOException e) {
                // Corrupt file: defaults are fine.
            }
        }
        return new LauncherSettings();
    }

    /** Persists to disk (pretty JSON). */
    public void save(Path file) throws IOException {
        Path target=file.toAbsolutePath();Files.createDirectories(target.getParent());
        Path temporary=Files.createTempFile(target.getParent(),"centuria-settings-",".tmp");
        try{
            Json.writeFile(temporary,this);
            try{Files.move(temporary,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);}
            catch(java.nio.file.AtomicMoveNotSupportedException unsupported){Files.move(temporary,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temporary);}
    }

    /** Guards against nonsense values from hand-edited files. */
    private void clamp() {
        if(windowState!=null&&!windowState.valid())windowState=null;
        if (this.minMemoryMb < 256) {
            this.minMemoryMb = 256;
        }
        if (this.maxMemoryMb < this.minMemoryMb) {
            this.maxMemoryMb = this.minMemoryMb;
        }
        if (this.language == null || this.language.isBlank()) {
            this.language = "en";
        }
        if (this.themeModeVersion < 1) {
            this.theme = "system";
            this.themeModeVersion = 1;
        }
        if (!"system".equals(this.theme) && !"dark".equals(this.theme) && !"light".equals(this.theme)) {
            this.theme = "system";
        }
        if (this.accentColor == null || !this.accentColor.matches("#[0-9a-fA-F]{6}")) {
            this.accentColor = "#c6a77a";
        }
        if (this.gradientFrom == null || !this.gradientFrom.matches("#[0-9a-fA-F]{6}")) {
            this.gradientFrom = "#16181c";
        }
        if (this.gradientTo == null || !this.gradientTo.matches("#[0-9a-fA-F]{6}")) {
            this.gradientTo = "#101215";
        }
    }

    // ------------------------------------------------------------------
    // Mutators (package-private state machine lives in SettingsStore)
    // ------------------------------------------------------------------

    void setMemory(int minMb, int maxMb) {
        this.minMemoryMb = Math.min(minMb, maxMb);
        this.maxMemoryMb = Math.max(minMb, maxMb);
    }

    void setLanguage(String language) {
        this.language = language;
    }

    void setTheme(String theme) {
        if ("system".equals(theme) || "dark".equals(theme) || "light".equals(theme)) {
            this.themeModeVersion = 1;
            this.theme = theme;
        }
    }

    void setAccentColor(String accentColor) {
        if (accentColor != null && accentColor.matches("#[0-9a-fA-F]{6}")) {
            this.accentColor = accentColor;
        }
    }

    void setGradient(String from, String to) {
        if (from != null && from.matches("#[0-9a-fA-F]{6}")) {
            this.gradientFrom = from;
        }
        if (to != null && to.matches("#[0-9a-fA-F]{6}")) {
            this.gradientTo = to;
        }
    }
}
