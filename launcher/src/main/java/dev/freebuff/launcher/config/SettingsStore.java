package dev.freebuff.launcher.config;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.util.function.LongSupplier;
import java.nio.file.Path;

/**
 * Observable facade over {@link LauncherSettings}: JavaFX properties for
 * every setting plus transparent persistence — mutating any property
 * rewrites {@code settings.json} on a background-safe best-effort basis.
 * The Play tab and the launch engine read {@link #maxMemoryMb()},
 * {@link #minMemoryMb()} for JVM flags; the Settings tab binds the sliders;
 * the shell listens for theme/language changes.
 */
public final class SettingsStore {

    /** Smallest heap the sliders allow (spec: 1024 MB floor). */
    public static final int MIN_RAM_MB = MemoryPolicy.MINIMUM_MB;

    private final Path file;
    private final LauncherSettings backing;
    private final LongSupplier systemMemoryBytes;
    private final javafx.beans.property.BooleanProperty automaticMemory=new javafx.beans.property.SimpleBooleanProperty();
    private final javafx.beans.property.BooleanProperty minimizeOnLaunch=new javafx.beans.property.SimpleBooleanProperty(true);
    public javafx.beans.property.BooleanProperty automaticMemoryProperty(){return automaticMemory;}
    public javafx.beans.property.BooleanProperty minimizeOnLaunchProperty(){return minimizeOnLaunch;}
    public int recommendedMemoryMb(){return MemoryPolicy.recommendedMemoryMb(systemMemoryBytes.getAsLong());}
    public long detectedSystemMemoryBytes(){return Math.max(0,systemMemoryBytes.getAsLong());}
    public record HeapMemory(int minimumMb,int maximumMb){}
    /** Read fresh hardware capacity for each game launch without mutating FX properties from a worker. */
    public HeapMemory memoryForLaunch(){return automaticMemory.get()?new HeapMemory(MIN_RAM_MB,recommendedMemoryMb()):new HeapMemory(minMemoryMb(),maxMemoryMb());}
    public void useAutomaticMemory(){batch(()->{setMemory(MIN_RAM_MB,recommendedMemoryMb());automaticMemory.set(true);});}
    private final javafx.beans.property.BooleanProperty discordPresence=new javafx.beans.property.SimpleBooleanProperty(true);
    private final javafx.beans.property.BooleanProperty discordShowPackName=new javafx.beans.property.SimpleBooleanProperty(false);
    private final javafx.beans.property.BooleanProperty rememberWindow=new javafx.beans.property.SimpleBooleanProperty(true);
    private final javafx.beans.property.BooleanProperty restoreOnGameExit=new javafx.beans.property.SimpleBooleanProperty(true);
    public javafx.beans.property.BooleanProperty discordPresenceProperty(){return discordPresence;}
    public javafx.beans.property.BooleanProperty discordShowPackNameProperty(){return discordShowPackName;}
    public javafx.beans.property.BooleanProperty rememberWindowProperty(){return rememberWindow;}
    public javafx.beans.property.BooleanProperty restoreOnGameExitProperty(){return restoreOnGameExit;}
    public LauncherSettings.WindowState windowState(){return backing.windowState();}
    public void saveWindowState(LauncherSettings.WindowState state){
        if(rememberWindow.get()&&state!=null&&state.valid()&&!state.equals(backing.windowState())){backing.setWindowState(state);persist();}
    }
    private int batchDepth;
    private boolean pendingPersist;
    private final javafx.beans.property.BooleanProperty reducedMotion=new javafx.beans.property.SimpleBooleanProperty();
    public javafx.beans.property.BooleanProperty reducedMotionProperty(){return reducedMotion;}
    public boolean reducedMotion(){return reducedMotion.get();}

    private final IntegerProperty minMemory = new SimpleIntegerProperty();
    private final IntegerProperty maxMemory = new SimpleIntegerProperty();
    /** Holds {@link dev.freebuff.launcher.ui.Lang} language codes. */
    private final ObjectProperty<String> language = new SimpleObjectProperty<>("en");
    private final ObjectProperty<String> theme = new SimpleObjectProperty<>("system");
    private final ObjectProperty<String> accent = new SimpleObjectProperty<>("#c6a77a");
    private final ObjectProperty<String> gradientFrom = new SimpleObjectProperty<>("#16181c");
    private final ObjectProperty<String> gradientTo = new SimpleObjectProperty<>("#101215");
    private final ObjectProperty<String> microsoftClientId = new SimpleObjectProperty<>();
    public ObjectProperty<String> microsoftClientIdProperty(){return microsoftClientId;}
    public String microsoftClientId(){return microsoftClientId.get();}

    private SettingsStore(Path file, LauncherSettings backing,LongSupplier systemMemoryBytes) {
        this.file = file;
        this.backing = backing;
        this.systemMemoryBytes=systemMemoryBytes;
        this.discordPresence.set(backing.discordPresence());
        this.discordShowPackName.set(backing.discordShowPackName());
        this.rememberWindow.set(backing.rememberWindow());
        this.restoreOnGameExit.set(backing.restoreOnGameExit());
        this.automaticMemory.set(backing.automaticMemory());
        this.minimizeOnLaunch.set(backing.minimizeOnLaunch());
        this.reducedMotion.set(backing.reducedMotion());
        this.microsoftClientId.set(backing.microsoftClientId());
        this.minMemory.set(backing.minMemoryMb());
        this.maxMemory.set(backing.maxMemoryMb());
        this.language.set(backing.language());
        this.theme.set(backing.theme());
        // Older installs still store the pre-Modrinth purple palette; remap
        // those legacy defaults once so the new green theme actually shows.
        String accentValue = legacy(legacy(backing.accentColor(), "#7c6cff", "#c6a77a"), "#1bd96a", "#c6a77a");
        String fromValue = legacy(backing.gradientFrom(), "#120826", "#16181c");
        String toValue = legacy(backing.gradientTo(), "#05050a", "#101215");
        this.accent.set(accentValue);
        this.gradientFrom.set(fromValue);
        this.gradientTo.set(toValue);
        if (!accentValue.equalsIgnoreCase(backing.accentColor())
                || !fromValue.equalsIgnoreCase(backing.gradientFrom())
                || !toValue.equalsIgnoreCase(backing.gradientTo())) {
            persist();
        }

        if(automaticMemory.get())setMemory(MIN_RAM_MB,recommendedMemoryMb());
        this.discordPresence.addListener((o,a,b)->persist());
        this.discordShowPackName.addListener((o,a,b)->persist());
        this.rememberWindow.addListener((o,a,b)->persist());
        this.restoreOnGameExit.addListener((o,a,b)->persist());
        this.automaticMemory.addListener((obs,old,value)->persist());
        this.minimizeOnLaunch.addListener((obs,old,value)->persist());
        this.reducedMotion.addListener((obs,old,value)->persist());
        this.minMemory.addListener((obs, old, val) -> persist());
        this.maxMemory.addListener((obs, old, val) -> persist());
        this.language.addListener((obs, old, val) -> persist());
        this.theme.addListener((obs, old, val) -> persist());
        this.accent.addListener((obs, old, val) -> persist());
        this.gradientFrom.addListener((obs, old, val) -> persist());
        this.gradientTo.addListener((obs, old, val) -> persist());
        this.microsoftClientId.addListener((obs, old, val) -> persist());
    }

    /** Loads settings from {@code file} (or defaults) and wraps them. */
    public static SettingsStore load(Path file) {
        return load(file,MemoryPolicy::systemMemoryBytes);
    }

    static SettingsStore load(Path file,LongSupplier systemMemoryBytes){
        LauncherSettings settings=LauncherSettings.load(file);
        // Existing files retain their explicit/manual choice; new installs start proportional.
        if(!java.nio.file.Files.exists(file))settings.setAutomaticMemory(true);
        return new SettingsStore(file,settings,systemMemoryBytes);
    }

    /** Swaps a legacy factory default for its replacement; others pass through. */
    private static String legacy(String value, String oldDefault, String newDefault) {
        return value != null && value.equalsIgnoreCase(oldDefault) ? newDefault : value;
    }

    private void persist() {
        if(batchDepth>0){pendingPersist=true;return;}
        this.backing.setDiscordPresence(discordPresence.get());
        this.backing.setDiscordShowPackName(discordShowPackName.get());
        this.backing.setRememberWindow(rememberWindow.get());
        this.backing.setRestoreOnGameExit(restoreOnGameExit.get());
        this.backing.setAutomaticMemory(automaticMemory.get());
        this.backing.setMinimizeOnLaunch(minimizeOnLaunch.get());
        this.backing.setReducedMotion(reducedMotion.get());
        this.backing.setMicrosoftClientId(this.microsoftClientId.get());
        this.backing.setMemory(this.minMemory.get(), this.maxMemory.get());
        this.backing.setLanguage(this.language.get());
        this.backing.setTheme(this.theme.get());
        this.backing.setAccentColor(this.accent.get());
        this.backing.setGradient(this.gradientFrom.get(), this.gradientTo.get());
        try {
            this.backing.save(this.file);
        } catch (Exception e) {
            // Persistence failures must never break the UI; settings simply
            // revert on next start.
        }
    }

    // ------------------------------------------------------------------
    // Property accessors
    // ------------------------------------------------------------------

    /** Related UI changes commit one complete settings snapshot; ordinary properties still persist synchronously. */
    public void batch(Runnable action){
        batchDepth++;
        try{action.run();}finally{if(--batchDepth==0&&pendingPersist){pendingPersist=false;persist();}}
    }
    public void setMemory(int minimum,int maximum){
        int low=Math.min(minimum,maximum),high=Math.max(minimum,maximum);
        batch(()->{minMemory.set(low);maxMemory.set(high);});
    }
    public IntegerProperty minMemoryMbProperty() {
        return this.minMemory;
    }

    public IntegerProperty maxMemoryMbProperty() {
        return this.maxMemory;
    }

    public ObjectProperty<String> languageProperty() {
        return this.language;
    }

    public ObjectProperty<String> themeProperty() {
        return this.theme;
    }

    public ObjectProperty<String> accentColorProperty() {
        return this.accent;
    }

    public String gradientFrom() {
        return this.gradientFrom.get();
    }

    public String gradientTo() {
        return this.gradientTo.get();
    }

    /**
     * Restores every appearance setting to the factory defaults and
     * persists. Used by the Settings tab's "Reset to default" button.
     *
     * @return true if anything actually changed
     */
    public boolean resetAppearance() {
        final boolean[] result={false};
        batch(()->result[0]=resetAppearanceValues());
        return result[0];
    }
    private boolean resetAppearanceValues() {
        boolean changed = false;
        if (!"system".equals(this.theme.get())) {
            this.theme.set("system");
            changed = true;
        }
        if (!"#c6a77a".equalsIgnoreCase(this.accent.get())) {
            this.accent.set("#c6a77a");
            changed = true;
        }
        if (!"#16181c".equalsIgnoreCase(this.gradientFrom.get())) {
            this.gradientFrom.set("#16181c");
            changed = true;
        }
        if (!"#101215".equalsIgnoreCase(this.gradientTo.get())) {
            this.gradientTo.set("#101215");
            changed = true;
        }
        return changed;
    }

    public ObjectProperty<String> gradientFromProperty() {
        return this.gradientFrom;
    }

    public ObjectProperty<String> gradientToProperty() {
        return this.gradientTo;
    }

    public int minMemoryMb() {
        return this.minMemory.get();
    }

    public int maxMemoryMb() {
        return this.maxMemory.get();
    }

    public String language() {
        return this.language.get();
    }

    public String theme() {
        return this.theme.get();
    }

    public String accentColor() {
        return this.accent.get();
    }

    /** @return the largest -Xmx the sliders should offer (system RAM, GB-rounded). */
    public static int systemMaxMemoryMb() {
        return MemoryPolicy.maximumMemoryMb(MemoryPolicy.systemMemoryBytes());
    }
}
