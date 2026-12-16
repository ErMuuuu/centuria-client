package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.config.SettingsStore;
import javafx.application.Platform;
import javafx.scene.Scene;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Live theme application: toggles the scene's {@code light} style class and
 * injects the user's colors as <em>looked-up color tokens</em> on the root
 * pane — {@code -accent}/{@code -accent-soft} (buttons, rings, badges,
 * glows) and {@code -grad-a}/{@code -grad-b} (the page background gradient,
 * top-left → bottom-right). Because the whole stylesheet derives from these
 * tokens, one assignment re-tints the entire UI at runtime.
 *
 * <p>A tiny generated stylesheet (temp file, one per color combination, so
 * JavaFX's URL cache never serves stale rules) covers the few places that
 * hardcode the default accent as an rgba glow shadow and cannot use
 * {@code derive()}.</p>
 */
public final class Theme {

    private static final javafx.beans.property.BooleanProperty SYSTEM_DARK =
            new javafx.beans.property.SimpleBooleanProperty(detectSystemDark());

    private static boolean detectSystemDark() {
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) { return true; }
        try {
            return com.sun.jna.platform.win32.Advapi32Util.registryGetIntValue(
                    com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER,
                    "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "AppsUseLightTheme") == 0;
        } catch (RuntimeException | LinkageError unavailable) {
            return true;
        }
    }

    public static boolean isDark(String mode) {
        return "dark".equals(mode) || (!"light".equals(mode) && SYSTEM_DARK.get());
    }

    public static javafx.beans.binding.BooleanBinding darkMode(SettingsStore settings) {
        return javafx.beans.binding.Bindings.createBooleanBinding(
                () -> isDark(settings.theme()), settings.themeProperty(), SYSTEM_DARK);
    }

    private Theme() {
    }

    /** Applies the current settings and subscribes to future changes. */
    private static final Object BINDING_KEY=new Object();
    /** One coalesced subscription per scene; weak setting listeners do not retain closed windows. */
    public static void apply(Scene scene, SettingsStore settings) {
        Object existing=scene.getProperties().get(BINDING_KEY);
        if(existing instanceof ThemeBinding binding){
            if(binding.settings==settings){binding.request();return;}
            binding.dispose();
        }
        SYSTEM_DARK.set(detectSystemDark());
        ThemeBinding binding=new ThemeBinding(scene,settings);
        scene.getProperties().put(BINDING_KEY,binding);
    }
    private static final class ThemeBinding {
        final Scene scene;final SettingsStore settings;
        final javafx.animation.Timeline monitor;
        final javafx.beans.InvalidationListener changed=o->request();
        final javafx.beans.WeakInvalidationListener weak=new javafx.beans.WeakInvalidationListener(changed);
        final javafx.beans.value.ChangeListener<Boolean> showing=(o,old,value)->{updateMonitor();if(value)request();};
        final javafx.beans.value.ChangeListener<javafx.stage.Window> windowChanged=(o,old,next)->attach(next);
        final javafx.beans.value.ChangeListener<javafx.scene.Parent> rootChanged=(o,old,next)->request();
        javafx.stage.Window window;boolean pending,disposed;String applied;javafx.scene.Parent appliedRoot;
        ThemeBinding(Scene scene,SettingsStore settings){
            this.scene=scene;this.settings=settings;
            monitor=new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(3),e->SYSTEM_DARK.set(detectSystemDark())));
            monitor.setCycleCount(javafx.animation.Animation.INDEFINITE);
            settings.themeProperty().addListener(weak);settings.accentColorProperty().addListener(weak);
            settings.gradientFromProperty().addListener(weak);settings.gradientToProperty().addListener(weak);SYSTEM_DARK.addListener(weak);
            scene.windowProperty().addListener(windowChanged);
            scene.rootProperty().addListener(rootChanged);
            attach(scene.getWindow());apply();
        }
        void attach(javafx.stage.Window next){
            if(window!=null)window.showingProperty().removeListener(showing);
            window=next;if(window!=null)window.showingProperty().addListener(showing);updateMonitor();
        }
        void updateMonitor(){
            if(window!=null&&window.isShowing()&&"system".equals(settings.theme())){
                if(monitor.getStatus()!=javafx.animation.Animation.Status.RUNNING)monitor.play();
            }else monitor.stop();
        }
        void request(){
            if(disposed||pending)return;pending=true;
            Platform.runLater(()->{pending=false;if(disposed)return;updateMonitor();if(window==null||window.isShowing())apply();});
        }
        void dispose(){
            disposed=true;monitor.stop();
            ThemeDissolve.cancel(scene);
            if(window!=null)window.showingProperty().removeListener(showing);
            scene.windowProperty().removeListener(windowChanged);scene.rootProperty().removeListener(rootChanged);
            settings.themeProperty().removeListener(weak);settings.accentColorProperty().removeListener(weak);
            settings.gradientFromProperty().removeListener(weak);settings.gradientToProperty().removeListener(weak);SYSTEM_DARK.removeListener(weak);
        }
        void apply(){
            String key=isDark(settings.theme())+"|"+settings.accentColor()+"|"+settings.gradientFrom()+"|"+settings.gradientTo();
            if(key.equals(applied)&&scene.getRoot()==appliedRoot)return;
            boolean themeChanged=applied!=null&&scene.getRoot()==appliedRoot
                    &&!applied.substring(0,applied.indexOf('|')).equals(Boolean.toString(isDark(settings.theme())));
            Runnable restyle=()->applyNow(scene,settings.theme(),settings.accentColor(),settings.gradientFrom(),settings.gradientTo());
            if(themeChanged)ThemeDissolve.play(scene,settings,restyle);
            else {ThemeDissolve.cancel(scene);restyle.run();}
            applied=key;appliedRoot=scene.getRoot();
        }
    }

    /**
     * Makes an OS dialog look like part of the app: the main stylesheet is
     * attached to its pane and the live accent/theme tokens are copied from
     * the owner window's root. Without this, JavaFX dialogs render as plain
     * white system panels inside the dark launcher.
     */
    public static void styleDialog(javafx.scene.control.DialogPane pane, Scene owner) {
        if (pane == null || owner == null) {
            return;
        }
        pane.getStylesheets().setAll(owner.getStylesheets());
        if (owner.getRoot() != null) {
            pane.setStyle(owner.getRoot().getStyle());
            pane.getStyleClass().remove("light");
            if (owner.getRoot().getStyleClass().contains("light")) {
                pane.getStyleClass().add("light");
            }
        }
    }

    private static void applyNow(Scene scene, String theme, String accent,
                                 String gradientFrom, String gradientTo) {
        // --- dark / light ---------------------------------------------------
        if (scene.getRoot() != null) {
            boolean light=!isDark(theme);
            if(light&&!scene.getRoot().getStyleClass().contains("light"))scene.getRoot().getStyleClass().add("light");
            else if(!light)scene.getRoot().getStyleClass().remove("light");
        }
        // --- colors -----------------------------------------------------------
        if (accent != null && accent.matches("#[0-9a-fA-F]{6}")
                && gradientFrom != null && gradientFrom.matches("#[0-9a-fA-F]{6}")
                && gradientTo != null && gradientTo.matches("#[0-9a-fA-F]{6}")) {
            applyColors(scene, accent, gradientFrom, gradientTo);
        }
    }

    /**
     * Publishes all four tokens on the root and installs the small glow
     * sheet. The inline style wins the cascade for looked-up colors; the
     * sheet handles only rgba() glows that {@code derive()} cannot express.
     */
    private static final java.util.Map<String,String> glowSheets=new java.util.LinkedHashMap<>(16,0.75f,true){protected boolean removeEldestEntry(java.util.Map.Entry<String,String> e){return size()>64;}};
    private static void applyColors(Scene scene, String accent,
                                    String gradientFrom, String gradientTo) {
        String a = accent.toLowerCase();
        if (scene.getRoot() != null) {
            scene.getRoot().setStyle(
                    "-accent: " + a + ";"
                            + " -accent-soft: " + a + "2E;"
                            + " -grad-a: " + gradientFrom.toLowerCase() + ";"
                            + " -grad-b: " + gradientTo.toLowerCase() + ";");
        }

        int r = rgb(a, 0);
        int g = rgb(a, 1);
        int b = rgb(a, 2);
        String css = String.format(
                ".account-card.active-card { -fx-border-color: rgba(%d, %d, %d, 0.9); }",
                r, g, b);

        try {
            String url=glowSheets.get(a);
            if(url==null){
                Path file=Path.of(System.getProperty("java.io.tmpdir"),"centuria-theme-v2-"+a.substring(1)+".css");
                if(!Files.isRegularFile(file)||!Files.readString(file,StandardCharsets.UTF_8).equals(css))Files.writeString(file,css,StandardCharsets.UTF_8);
                url=file.toUri().toString();glowSheets.put(a,url);
            }
            if(!scene.getStylesheets().contains(url)){
                List<String> keep=new ArrayList<>(scene.getStylesheets());
                keep.removeIf(sheet->sheet.contains("centuria-theme-")||sheet.contains("centuria-accent-"));
                keep.add(url);scene.getStylesheets().setAll(keep);
            }
        } catch (IOException e) {
            // Theme restyle is cosmetic; the base theme still works.
        }
    }

    /** Hex pair at {@code index} parsed to an int (e.g. "#7c6cff", 0 → 0x7c). */
    private static int rgb(String hex, int index) {
        return Integer.parseInt(hex.substring(1 + index * 2, 3 + index * 2), 16);
    }
}
