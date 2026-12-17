package dev.freebuff.launcher;

import dev.freebuff.launcher.auth.AccountStore;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.config.SettingsStore;
import dev.freebuff.launcher.game.MinecraftLaunchEngine;
import dev.freebuff.launcher.modpack.ModpackManager;
import dev.freebuff.launcher.modrinth.ModrinthService;
import dev.freebuff.launcher.ui.Lang;
import dev.freebuff.launcher.ui.MainShell;
import dev.freebuff.launcher.ui.Theme;
import dev.freebuff.launcher.ui.WindowsTitleBar;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Centuria Launcher entrypoint (verified Microsoft accounts). Owns the service
 * singletons and the primary window; all screens live under
 * {@link dev.freebuff.launcher.ui}.
 */
public final class LauncherApp extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(LauncherApp.class);
    private static final double WIDTH = 1080;
    private static final double HEIGHT = 680;

    private static volatile LauncherApp instance;
    /** The primary window, for launch-time minimize / game-exit restore. */
    private static volatile Stage primaryStage;
    private static SettingsStore windowSettings;
    private static boolean minimizedForGame;
    public static void windowPreferences(SettingsStore settings){windowSettings=settings;}

    private dev.freebuff.launcher.ui.SkinWarmup skinWarmup;
    public void warmSkins(dev.freebuff.launcher.auth.AccountStore store){if(skinWarmup!=null)skinWarmup.close();skinWarmup=new dev.freebuff.launcher.ui.SkinWarmup(store);}
    private ExecutorService workerPool;
    private dev.freebuff.launcher.ui.WindowPlacement windowPlacement;
    private dev.freebuff.launcher.ui.PresencePreferences presencePreferences;

    /** @return the shared background-task pool (daemon threads). */
    public ExecutorService workers() {
        return this.workerPool;
    }

    /**
     * Runs a background task on the shared pool from anywhere in the UI
     * (static convenience for dialogs that outlive their view references).
     */
    public static void invokeAsync(Runnable task) {
        LauncherApp current = instance;
        if (current != null && current.workerPool != null) {
            current.workerPool.submit(task);
        } else {
            java.util.concurrent.ForkJoinPool.commonPool().submit(task);
        }
    }

    public LauncherApp() { dev.freebuff.launcher.ui.DesktopIdentity.beforeWindow(); }

    public static void main(String[] args) {
        dev.freebuff.launcher.ui.DesktopIdentity.beforeToolkit();
        launch(args);
    }

    @Override
    public void init() {
        instance = this;
        this.workerPool = Executors.newFixedThreadPool(4, runnable -> {
            Thread thread = new Thread(runnable, "centuria-worker");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public void start(Stage stage) {
        try {
            LauncherPaths paths = new LauncherPaths();
            paths.createDefaults();
            redirectLogging(paths);

            SettingsStore settings = SettingsStore.load(paths.settingsFile());
            presencePreferences=new dev.freebuff.launcher.ui.PresencePreferences(settings,dev.freebuff.core.discord.DiscordRPC.get());
            dev.freebuff.core.discord.DiscordRPC.get().startLauncher();
            AccountStore accounts = new AccountStore(paths);
            ModpackManager modpacks = new ModpackManager(paths);
            try{dev.freebuff.launcher.modpack.BundledPacks.ensure(modpacks);}catch(java.io.IOException unavailable){org.slf4j.LoggerFactory.getLogger(LauncherApp.class).warn("Could not add suggested pack");}
            ModrinthService modrinth = new ModrinthService();
            MinecraftLaunchEngine engine = new MinecraftLaunchEngine(paths, settings, modpacks);

            // Restore the saved UI language before any view is built.
            Lang.setLanguageCode(settings.language());

            MainShell shell = new MainShell(this, paths, settings, accounts,
                    modpacks, modrinth, engine);
            Scene scene = new Scene(shell.root(), WIDTH, HEIGHT);
            if ("1".equals(System.getenv("CENTURIA_NIXOS_RUNTIME")))
                scene.getRoot().getStyleClass().add("nixos-runtime");
            scene.getStylesheets().add(getClass().getResource("/launcher.css").toExternalForm());
            Theme.apply(scene, settings);

            stage.setTitle(dev.freebuff.launcher.ui.DesktopIdentity.NAME);
            var darkMode = Theme.darkMode(settings);
            stage.getIcons().setAll(dev.freebuff.launcher.ui.DesktopIdentity.windowIcons(darkMode.get()));
            darkMode.addListener((obs, old, dark) -> {
                stage.getIcons().setAll(dev.freebuff.launcher.ui.DesktopIdentity.windowIcons(dark));
                WindowsTitleBar.apply(stage, dark);
            });
            stage.setMinWidth(900);
            stage.setMinHeight(600);
            stage.setScene(scene);
            windowPlacement=new dev.freebuff.launcher.ui.WindowPlacement(stage,settings);
            primaryStage = stage;
            stage.show();
            invokeAsync(dev.freebuff.launcher.ui.DesktopRegistration::registerPortable);

            // The native caption bar must follow the app theme too; otherwise
            // a white strip sits above the dark UI.
            WindowsTitleBar.apply(stage, darkMode.get());
            // A newly installed image acknowledges a rendered window before the helper keeps it.
            String ready=System.getenv("CENTURIA_UPDATE_READY");
            if(ready!=null&&!ready.isBlank()){
                var acknowledgement=new javafx.animation.PauseTransition(javafx.util.Duration.seconds(1));
                acknowledgement.setOnFinished(e->{
                    if(stage.isShowing())try{Files.writeString(java.nio.file.Path.of(ready),"ready",java.nio.file.StandardOpenOption.CREATE_NEW);}catch(IOException ignored){}
                });acknowledgement.play();
            }
        } catch (IOException e) {
            LOG.error("Launcher failed to start", e);
            System.exit(1);
        }
    }

    /**
     * Minimizes the launcher while Minecraft is running (it drops to the
     * taskbar — the process stays alive and restores itself when the game
     * exits). No-op when the window is not up yet.
     */
    public static void minimizeToBackground() {
        javafx.application.Platform.runLater(() -> {
            Stage stage = primaryStage;
            if (stage != null && stage.isShowing() && (windowSettings==null || windowSettings.minimizeOnLaunchProperty().get())) {
                minimizedForGame|=!stage.isIconified();
                stage.setIconified(true);
            }
        });
    }

    /** Brings the launcher back after the game exits. */
    public static void restoreFromBackground() {
        javafx.application.Platform.runLater(() -> {
            Stage stage = primaryStage;
            minimizedForGame=false;
            if (stage != null && stage.isShowing() && (windowSettings==null||windowSettings.restoreOnGameExitProperty().get())) {
                // Some Linux compositors ignore GTK's deiconify request. Remap
                // our minimized window so game-exit restoration is reliable.
                if (stage.isIconified() && System.getProperty("os.name", "").startsWith("Linux")) {
                    stage.hide();
                }
                stage.setIconified(false);
                stage.show();
                stage.toFront();
                stage.requestFocus();
            }
        });
    }

    /** Explicit in-game request, independent of the automatic restore-on-exit preference. */
    public void showForSkinStudio() {
        Stage stage=primaryStage;if(stage==null)return;
        minimizedForGame=false;
        if(stage.isIconified()&&System.getProperty("os.name","").startsWith("Linux"))stage.hide();
        stage.setIconified(false);stage.show();stage.toFront();stage.requestFocus();
    }

    @Override
    public void stop() {
        if(skinWarmup!=null)skinWarmup.close();
        if(windowPlacement!=null)windowPlacement.close();
        if(presencePreferences!=null)presencePreferences.close();
        dev.freebuff.core.discord.DiscordRPC.get().shutdown();
        if (this.workerPool != null) {
            this.workerPool.shutdownNow();
        }
    }

    /** Mirrors console output into logs/launcher.log as well. */
    private static void redirectLogging(LauncherPaths paths) {
        try {
            Files.createDirectories(paths.logsDir());
            java.io.PrintStream file = new java.io.PrintStream(
                    new dev.freebuff.launcher.auth.RedactingOutputStream(Files.newOutputStream(paths.logsDir().resolve("launcher.log"),
                            java.nio.file.StandardOpenOption.CREATE,
                            java.nio.file.StandardOpenOption.APPEND)),
                    true, java.nio.charset.StandardCharsets.UTF_8);
            System.setOut(file);
            System.setErr(file);
        } catch (Exception e) {
            // Logging to file is best-effort; console still works.
        }
    }
}
