package dev.freebuff.core;

import dev.freebuff.core.config.ConfigManager;
import dev.freebuff.core.event.EventManager;
import dev.freebuff.core.event.EventShutdown;
import dev.freebuff.core.hud.HudManager;
import dev.freebuff.core.hud.impl.ArmorStatusHud;
import dev.freebuff.core.hud.impl.ArrayListHud;
import dev.freebuff.core.hud.impl.CpsHud;
import dev.freebuff.core.hud.impl.FpsHud;
import dev.freebuff.core.hud.impl.KeystrokesHud;
import dev.freebuff.core.module.ClickGuiModule;
import dev.freebuff.core.module.FullbrightModule;
import dev.freebuff.core.module.Module;
import dev.freebuff.core.module.ModuleManager;
import dev.freebuff.core.module.SprintModule;
import dev.freebuff.core.ui.ClickGuiScreen;
import dev.freebuff.core.version.MinecraftAdapter;
import dev.freebuff.core.version.VersionProvider;

import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Single boot entry point for the Centuria core.
 *
 * <p>Adapters call {@link #start(MinecraftAdapter)} as early as possible
 * (before any render). The bootstrap sequence:</p>
 * <ol>
 *   <li>Install the {@link MinecraftAdapter} (version bridges).</li>
 *   <li>Register modules and HUD elements.</li>
 *   <li>Load the JSON config (applies binds/settings/enabled states).</li>
 *   <li>Attach lifecycle listeners (shutdown auto-save, HUD coordination).</li>
 * </ol>
 */
public final class ClientBootstrap {

    private static ClientBootstrap instance;

    /** @return the running client. */
    public static ClientBootstrap get() {
        if (instance == null) {
            throw new IllegalStateException("Centuria not started yet");
        }
        return instance;
    }

    private final MinecraftAdapter adapter;
    private final ConfigManager config;
    private final ClickGuiModule clickGuiModule = new ClickGuiModule();
    private final HudManager hudManager = HudManager.get();
    private ClickGuiScreen activeScreen;
    private Consumer<ClickGuiScreen> screenOpener;
    private Runnable nativeScreenCloser;

    private ClientBootstrap(MinecraftAdapter adapter, Path configFile) {
        this.adapter = adapter;
        this.config = ConfigManager.at(configFile);
    }

    /**
     * Boots the client. Idempotent: repeated calls are no-ops.
     *
     * @param adapter     version adapter provided by the target subproject
     * @param screenOpener hook the adapter provides to display the ClickGUI
     *                    (receives the constructed screen wrapper input)
     */
    public static synchronized void start(MinecraftAdapter adapter,
                                          Consumer<ClickGuiScreen> screenOpener) {
        if (instance != null) {
            return;
        }
        VersionProvider.install(adapter);
        instance = new ClientBootstrap(adapter, adapter.configDirectory().resolve("config.json"));

        ModuleManager modules = ModuleManager.get();
        modules.register(new SprintModule());
        modules.register(new FullbrightModule());
        modules.register(instance.clickGuiModule);
        modules.register(new FpsHud());
        modules.register(new CpsHud());
        modules.register(new KeystrokesHud());
        modules.register(new ArmorStatusHud());
        modules.register(new ArrayListHud());

        instance.config.attachLifecycle();
        instance.config.load();

        instance.hudManager.initialize();
        instance.screenOpener = screenOpener;

        System.out.println("[Centuria] started on " + adapter.gameVersion()
                + " (" + adapter.version().getFriendlyName() + ")");
    }

    /** @return the active adapter. */
    public MinecraftAdapter adapter() {
        return this.adapter;
    }

    /** @return the config manager. */
    public ConfigManager config() {
        return this.config;
    }

    /** @return the HUD manager. */
    public HudManager hud() {
        return this.hudManager;
    }

    /** @return the UI subsystem facade. */
    public Ui ui() {
        return new Ui();
    }

    /** UI facade used by modules (e.g. ClickGuiModule opening the GUI). */
    public final class Ui {
        /** Opens the ClickGUI through the adapter's screen opener. */
        public void openClickGui() {
            if (ClientBootstrap.this.screenOpener != null) {
                ClickGuiScreen screen = new ClickGuiScreen(
                        ClientBootstrap.this.clickGuiModule,
                        ClientBootstrap.this::onCoreGuiClosed);
                ClientBootstrap.this.activeScreen = screen;
                ClientBootstrap.this.screenOpener.accept(screen);
            }
        }
    }

    /** Called by the core screen when it wants to close. */
    private void onCoreGuiClosed() {
        this.activeScreen = null;
        if (this.nativeScreenCloser != null) {
            this.nativeScreenCloser.run();
        }
    }

    /** Adapter hook: registers how to close the native screen hosting the GUI. */
    public void setNativeScreenCloser(Runnable closer) {
        this.nativeScreenCloser = closer;
    }

    /** @return the open ClickGUI screen, or null. */
    public ClickGuiScreen activeScreen() {
        return this.activeScreen;
    }

    /**
     * Dispatches a GLFW key press through bind handling.
     *
     * <p>Ignored while any vanilla screen is open (chat, inventory) so binds
     * never fire mid-typing; the ClickGUI itself routes ESC through the
     * wrapper screens instead of this path.</p>
     */
    public void handleKeyPress(int glfwKey) {
        if (this.adapter.isScreenOpen()) {
            return;
        }
        if (glfwKey == this.clickGuiModule.openBind()) {
            try {
                Class<?> runtime=Class.forName("dev.freebuff.runtime.RuntimeUi");
                if(Boolean.TRUE.equals(runtime.getMethod("openQuick").invoke(null)))return;
            } catch (ReflectiveOperationException unavailable) { /* Standalone legacy adapters keep their original GUI. */ }
            this.ui().openClickGui();
            return;
        }
        ModuleManager.get().handleKeyPress(glfwKey);
    }

    /** @return the module that owns the ClickGUI (for scale/blur settings). */
    public ClickGuiModule clickGuiModule() {
        return this.clickGuiModule;
    }

    /** Forces a config save (debug keybind target). */
    public void saveConfigNow() {
        this.config.save();
    }

    /** Shut-down hook: dispatches EventShutdown (config auto-save happens there). */
    public void shutdown() {
        dev.freebuff.core.discord.DiscordRPC.get().shutdown();
        EventManager.post(EventShutdown.class);
    }
}
