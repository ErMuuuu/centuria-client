package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.auth.AccountStore;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.config.SettingsStore;
import dev.freebuff.launcher.game.MinecraftLaunchEngine;
import dev.freebuff.launcher.modpack.ModpackManager;
import dev.freebuff.launcher.modrinth.ModrinthService;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Root layout modelled on the Modrinth app: a fixed left sidebar with the
 * product mark and primary navigation, a slim breadcrumb top bar carrying
 * the account widget, and the active view filling the rest of the window.
 *
 * <p>Navigation state lives in two maps keyed by view: the sidebar button
 * (highlighted with the {@code active} style class) and the localization key
 * shown in the breadcrumb. View swaps keep the short crossfade.</p>
 */
public final class MainShell {

    /** Wraps the BorderPane so in-app modal overlays can cover the full window. */
    private final StackPane layerRoot = new StackPane();
    private final BorderPane root = new BorderPane();
    /** Hosts the active view; also the crossfade animation stage. */
    private final StackPane centerHost = new StackPane();
    private final PlayView playView;
    private final LauncherApp app;private final LauncherPaths paths;private final SettingsStore settings;
    private final AccountStore accounts;private final ModpackManager modpacks;private final ModrinthService modrinth;private final LaunchService launches;
    private ModsView modsView;
    private ModpacksView modpacksView;
    private final ModrinthMigration migration;
    private AccountView accountView;
    private FeaturesView featuresView;
    private SettingsView settingsView;
    private UpdateLogView updateLogView;
    private SupportView supportView;

    /** The view currently on stage (a re-show must not re-animate it). */
    private Region currentView;
    private ParallelTransition viewTransition;
    private final Label breadcrumb = new Label();
    private final Map<String, Button> navItems = new LinkedHashMap<>();
    private final Map<Region, String> titleKeys = new LinkedHashMap<>();

    public MainShell(LauncherApp app, LauncherPaths paths, SettingsStore settings,
                     AccountStore accounts, ModpackManager modpacks,
                     ModrinthService modrinth, MinecraftLaunchEngine engine) {
        this.app=app;this.paths=paths;this.settings=settings;this.accounts=accounts;this.modpacks=modpacks;this.modrinth=modrinth;
        engine.skinStudio(uuid -> javafx.application.Platform.runLater(() -> {
            var account=accounts.accounts().stream().filter(a -> a.uuid.equals(uuid)).findFirst().orElse(null);
            if(account==null)return;
            accounts.setActive(account);
            showAccountTab();
            app.showForSkinStudio();
        }));
        LauncherApp.windowPreferences(settings);
        LaunchService launches = new LaunchService(app, engine, accounts, modpacks);this.launches=launches;

        // The launch picker and other modals float over this layer root.
        this.playView = new PlayView(modpacks, launches, settings, this.layerRoot, this::showMods,
                this::showModpacks, this::showFeatures, this::showAccountTab, this::showPerformanceSettings);
        // Secondary pages are constructed once, on first navigation.
        UiMotion.install(this.layerRoot,settings);
        launches.navigation(this::showSettings,this::showAccountTab);
        launches.supportNavigation(this::showSupport);

        // --- sidebar ---------------------------------------------------------
        VBox sidebar = buildSidebar(settings, accounts);

        // --- top bar: breadcrumb + account widget ----------------------------
        this.breadcrumb.getStyleClass().add("breadcrumb");
        Region topSpring = new Region();
        HBox.setHgrow(topSpring, Priority.ALWAYS);
        AccountWidget accountWidget = new AccountWidget(accounts, this::showAccountTab);
        HBox topBar = new HBox(12, this.breadcrumb, topSpring, accountWidget);
        topBar.getStyleClass().add("top-bar");
        topBar.setPadding(new Insets(10, 20, 10, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);

        BorderPane content = new BorderPane();
        content.setMinSize(0, 0);
        this.root.setMinSize(0, 0);
        this.centerHost.setMinSize(0, 0);
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
        clip.widthProperty().bind(this.centerHost.widthProperty());
        clip.heightProperty().bind(this.centerHost.heightProperty());
        this.centerHost.setClip(clip);
        content.setTop(topBar);
        content.setCenter(this.centerHost);

        // StackPane only stretches a child up to its max size; let the views
        // fill the stage instead of floating in the middle of the window.


        this.layerRoot.getChildren().add(this.root);
        // The page background paints on the MAIN WINDOW's root only — popup
        // windows share this stylesheet through their CSS bridge.
        this.layerRoot.getStyleClass().add("app-background");
        this.root.setLeft(sidebar);
        this.root.setCenter(content);
        this.root.setBottom(LegalInfo.footer());
        migration=new ModrinthMigration(app,modpacks,layerRoot,()->{if(modpacksView!=null)modpacksView.onShown();playView.onShown();});
        javafx.application.Platform.runLater(migration::automatic);
        app.warmSkins(accounts);
        showPlay(); // initial view (also syncs the sidebar + breadcrumb)
        Lang.languageProperty().addListener((obs,old,value)->{if(currentView!=null)syncChrome(currentView);});
    }

    // ------------------------------------------------------------------
    // Sidebar
    // ------------------------------------------------------------------

    private VBox buildSidebar(SettingsStore settings, AccountStore accounts) {
        VBox sidebar = new VBox(4);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setMinHeight(0);
        sidebar.setPrefWidth(228);
        sidebar.setMinWidth(228);
        sidebar.setMaxWidth(228);

        BrandLogo logo = new BrandLogo(settings, 64);
        Label name = new Label("Centuria");
        name.getStyleClass().add("sidebar-brand-name");
        Label tagline = Lang.label("brand.sub");
        tagline.getStyleClass().add("sidebar-brand-sub");
        VBox nameBox = new VBox(1, name, tagline);
        nameBox.setAlignment(Pos.CENTER_LEFT);

        HBox brand = new HBox(10, logo, nameBox);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPadding(new Insets(4, 8, 16, 8));

        VBox navigation = new VBox(4,
                nav(this.playView, "nav.play", this::showPlay),
                nav(this.modsView, "nav.mods", this::showMods),
                nav(this.modpacksView, "nav.modpacks", this::showModpacks),
                nav(this.featuresView, "nav.features", this::showFeatures));
        javafx.scene.control.ScrollPane navigationScroll = new javafx.scene.control.ScrollPane(navigation);
        navigationScroll.setFitToWidth(true);
        navigationScroll.setMinSize(0, 0);
        navigationScroll.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
        navigationScroll.setVbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.AS_NEEDED);
        navigationScroll.getStyleClass().add("sidebar-scroll");
        VBox.setVgrow(navigationScroll, Priority.ALWAYS);
        Button updates = nav(this.updateLogView, "nav.updates", this::showUpdates);
        updates.setId("update-log-button");
        updates.setContentDisplay(javafx.scene.control.ContentDisplay.GRAPHIC_ONLY);
        updates.accessibleTextProperty().bind(Lang.bindingText("nav.updates"));
        javafx.scene.control.Tooltip updatesTip = new javafx.scene.control.Tooltip();
        updatesTip.textProperty().bind(Lang.bindingText("nav.updates"));
        updates.setTooltip(updatesTip);
        updates.getStyleClass().add("sidebar-icon-button");
        updates.setAlignment(Pos.CENTER);
        updates.setMinSize(44, 44);
        updates.setPrefSize(44, 44);
        updates.setMaxSize(44, 44);
        HBox shortcuts = new HBox(8, ProjectLinks.profileButton(), updates);
        shortcuts.setId("sidebar-shortcuts");
        shortcuts.setAlignment(Pos.CENTER_LEFT);
        shortcuts.setPadding(new Insets(0, 8, 6, 8));
        VBox bottom = new VBox(4, new UpdateControl(paths,()->modpacks.modpacks().stream().anyMatch(p->p.operation.get()||p.busy),locked->this.root.setDisable(locked)), ProxyControl.button(paths,layerRoot), shortcuts,
                nav(this.accountView, "nav.account", this::showAccountTab),
                nav(this.settingsView, "nav.settings", this::showSettings),
                nav(this.supportView, "nav.support", this::showSupport));
        bottom.setId("sidebar-bottom");
        sidebar.getChildren().setAll(brand, navigationScroll, bottom);
        return sidebar;
    }

    /** One sidebar row: glyph + localized label, registered for active state. */
    private Button nav(Region view, String langKey, Runnable action) {
        Button item = new Button();
        Lang.bind(item, langKey);
        item.getStyleClass().add("sidebar-item");
        item.setMaxWidth(Double.MAX_VALUE);
        item.setMinHeight(44);
        item.setPrefHeight(44);
        var icon = UiIcon.of(langKey.substring(4),22);
        icon.getStyleClass().add("sidebar-item-icon");
        item.setGraphic(icon);
        item.setAlignment(Pos.CENTER_LEFT);
        item.setOnAction(e -> action.run());
        this.navItems.put(langKey, item);
        if(view!=null)this.titleKeys.put(view, langKey);
        return item;
    }

    // ------------------------------------------------------------------
    // Navigation
    // ------------------------------------------------------------------

    private void showPerformanceSettings(){showSettings();settingsView.showPerformance();}

    private void showPlay() {
        if(this.currentView!=null)this.playView.onShown();
        showView(this.playView,"nav.play");
    }

    private void ensureMods(){if(modsView==null)modsView=new ModsView(app,paths,modpacks,modrinth,layerRoot,this::showModpacks);}
    private void showMods() {
        ensureMods();
        this.modsView.onShown();
        showView(this.modsView,"nav.mods");
    }

    private void showModpacks() {
        if(modpacksView==null)modpacksView=new ModpacksView(app,paths,modpacks,launches,layerRoot,pack->{ensureMods();modsView.focusPack(pack);showMods();},modrinth);
        this.modpacksView.migrationAction(migration::open);
        this.modpacksView.onShown();
        showView(this.modpacksView,"nav.modpacks");
    }

    private void showFeatures() {
        if(featuresView==null)featuresView=new FeaturesView(app,paths,modpacks,modrinth,this::showModpacks);
        this.featuresView.onShown();
        showView(this.featuresView,"nav.features");
    }

    private void showSettings() {
        if(settingsView==null)settingsView=new SettingsView(settings,paths);
        showView(this.settingsView,"nav.settings");
    }

    private void showSupport(){if(supportView==null)supportView=new SupportView(app,paths,settings,accounts,modpacks);showView(supportView,"nav.support");supportView.onShown();}

    private void showUpdates() {
        if (updateLogView == null) updateLogView = new UpdateLogView();
        showView(updateLogView, "nav.updates");
    }

    /** Opens the Account Manager. */
    private void showAccountTab() {
        if(accountView==null)accountView=new AccountView(accounts);
        showView(this.accountView,"nav.account");accountView.onShown();
    }

    private void showView(Region view,String key){
        view.setMinSize(0,0);view.setMaxSize(Double.MAX_VALUE,Double.MAX_VALUE);
        titleKeys.put(view,key);swap(view);
    }
    private void swap(Region view) {
        // First show (no current view) and re-shows animate nothing — there
        // is no leaving view yet, and animating with a null one would crash
        // the FX thread at startup.
        if (this.currentView == null || this.currentView == view) {
            this.centerHost.getChildren().setAll(view);
            this.currentView = view;
            syncChrome(view);
            return;
        }
        Region leaving = this.currentView;
        if (leaving == this.accountView && view != this.accountView) {
            accountView.onHidden();
        }
        this.currentView = view;
        syncChrome(view);
        animateSwap(leaving, view);
    }

    /**
     * Full two-way transition: the leaving view fades out with a slight
     * downward drift while the entering view fades in sliding up from below.
     * The entering view is stacked beneath the leaving one so the crossfade
     * never shows an empty frame; ~150ms each way keeps it quick.
     */
    private void animateSwap(Region leaving, Region entering) {
        if (leaving == entering) {
            return;
        }
        if (this.viewTransition != null) { this.viewTransition.stop(); }
        UiMotion.cancel(leaving);
        this.centerHost.getChildren().setAll(entering);
        this.viewTransition=UiMotion.enter(entering,settings);
    }
    /** Highlights the matching sidebar row and rewrites the breadcrumb. */
    private void syncChrome(Region view) {
        this.navItems.forEach((target, button) -> {
            button.getStyleClass().remove("active");
            if (target.equals(this.titleKeys.get(view))) {
                button.getStyleClass().add("active");
            }
        });
        String key = this.titleKeys.getOrDefault(view, "play.title");
        this.breadcrumb.setText("Centuria  \u203A  " + Lang.tr(key));
    }

    /** Scene root: the shell plus a layer for full-window modal overlays. */
    public StackPane root() {
        return this.layerRoot;
    }
}
