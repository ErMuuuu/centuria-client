package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import dev.freebuff.launcher.modrinth.ModrinthInstaller;
import dev.freebuff.launcher.modrinth.ModrinthService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Modpacks manager tab: every created pack as a card (identity, mod count,
 * last played, Launch/Delete), a "New Modpack" creator, and a shared
 * console pane where the selected pack's launch output streams.
 */
public final class ModpacksView extends VBox {

    private final LauncherApp app;
    private final ModpackManager modpacks;
    private final LaunchService launches;
    private final NewModpackDialog newDialog;
    /** Off-screen sink for launch output (statuses surface on the slim line). */
    private final ConsolePane console = new ConsolePane();
    private final Label statusLine = new Label();
    private final ModpackDetailView detail;
    private final PackModActions modActions;
    /** In-app overlay host for modals (New Modpack, …). */
    private final javafx.scene.layout.StackPane overlayLayer;

    private final FlowPane grid = new FlowPane();
    /** Scroll host for the grid: bars appear only when packs overflow. */
    private final ScrollPane gridScroller = new ScrollPane(this.grid);
    private final Label emptyHint = new Label();
    private final HBox header = new HBox(12);
    private final Label packCount=new Label();
    private final Button migrationButton=Lang.button("migration.button");
    public void migrationAction(Runnable action){migrationButton.setOnAction(e->action.run());}
    private final Button createPack=Lang.button("modpacks.new");
    private final VBox emptyWelcome=new VBox(16);
    private final PackActions actions;
    /** Card grid host; hidden (and un-grown) while the detail page is open. */
    private final javafx.scene.layout.Pane list;

    public ModpacksView(LauncherApp app, LauncherPaths paths, ModpackManager modpacks,
                        LaunchService launches, javafx.scene.layout.StackPane overlayLayer,
                        java.util.function.Consumer<Modpack> onBrowseMods) {
        this(app,paths,modpacks,launches,overlayLayer,onBrowseMods,new ModrinthService());
    }
    public ModpacksView(LauncherApp app,LauncherPaths paths,ModpackManager modpacks,LaunchService launches,javafx.scene.layout.StackPane overlayLayer,java.util.function.Consumer<Modpack> onBrowseMods,ModrinthService service){
        this.app = app;
        this.modpacks = modpacks;
        this.launches = launches;
        this.overlayLayer = overlayLayer;
        this.actions=new PackActions(app,modpacks,overlayLayer,text->statusLine.setText(text),this::refreshPackViews);
        this.newDialog = new NewModpackDialog(modpacks, overlayLayer);

        this.detail = new ModpackDetailView(modpacks, this::uninstallMod,
                launches, this.console, this::showGrid, onBrowseMods);
        this.modActions=new PackModActions(app,modpacks,service,overlayLayer,statusLine::setText,detail::operationsBusy,this::refreshPackViews);
        this.detail.modActions(modActions::toggle,modActions::check,p->modActions.check(p,null));
        this.detail.bulkStateAction(modActions::setEnabled);
        this.detail.management(this.actions::menu);
        this.detail.renameAction(this.actions::rename);
        this.detail.shortcuts(this.actions::shortcuts);
        this.detail.setVisible(false);
        this.detail.setManaged(false);
        this.detail.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        getStyleClass().add("view");
        setSpacing(12);
        setPadding(new Insets(24));

        // --- header -------------------------------------------------------
        Label title = new Label();
        title.getStyleClass().add("view-title");
        Lang.bind(title, "modpacks.title");

        Button newPack = createPack;
        Lang.bind(newPack, "modpacks.new");
        newPack.getStyleClass().addAll("install-button", "new-pack-button");
        newPack.setGraphic(UiIcon.of("plus",18));
        packCount.getStyleClass().add("account-count");
        newPack.setOnAction(e -> this.newDialog.showAndCreate(created -> rebuild()));

        Region spring = new Region();
        HBox.setHgrow(spring, Priority.ALWAYS);
        migrationButton.getStyleClass().add("action-button");
        Button importPack=Lang.button("ux.import");importPack.getStyleClass().add("action-button");importPack.setOnAction(e->actions.importFile(false,null));
        Button restore=Lang.button("ux.restore");restore.getStyleClass().add("action-button");restore.setOnAction(e->actions.importFile(true,null));
        javafx.scene.layout.FlowPane tools=new javafx.scene.layout.FlowPane(8,8,migrationButton,importPack,restore,newPack);tools.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);tools.setMinWidth(0);HBox.setHgrow(tools,Priority.ALWAYS);
        this.header.getChildren().setAll(title,packCount,tools);
        this.header.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        // --- card grid -------------------------------------------------------
        // Three 300px cards per row (3*300 + 2*14 gaps = 928); TOP_CENTER
        // keeps each wrapped row centered in the wide column.
        this.grid.getStyleClass().add("modpack-grid");
        this.grid.setHgap(18);
        this.grid.setVgap(18);
        this.grid.setPadding(new Insets(4));
        this.grid.setPrefWrapLength(940);
        this.grid.setAlignment(javafx.geometry.Pos.TOP_LEFT);

        // Scroll only when the packs actually overflow — the pane never
        // scrolls into empty space because its content ends with the grid.
        this.gridScroller.getStyleClass().add("card-scroller");
        this.gridScroller.setFitToWidth(true);
        this.gridScroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        this.gridScroller.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        SmoothScroll.install(this.gridScroller);
        this.grid.widthProperty().addListener((obs,old,width)->layoutCards());

        this.emptyHint.getStyleClass().add("empty-hint");
        Lang.bind(this.emptyHint, "packui.emptyHelp");

        // Launch output lands in the off-screen console; only the latest
        // status shows here (the big always-visible log box is gone).
        this.console.setStatusListener(this.statusLine::setText);
        this.statusLine.getStyleClass().add("console-status");
        this.statusLine.setWrapText(true);
        this.statusLine.managedProperty().bind(this.statusLine.textProperty().isNotEmpty());
        this.statusLine.visibleProperty().bind(this.statusLine.managedProperty());

        // --- centered content column (matches the Play view's layout) ------
        // Two growable springs sandwich the column so it sits in the middle
        // of the window; the maxWidth binding keeps it inside the pane on
        // narrow windows instead of clipping off the right edge.
        this.list = listPane();
        VBox.setVgrow(this.list, Priority.ALWAYS);
        VBox.setVgrow(this.detail, Priority.ALWAYS);

        javafx.scene.control.TitledPane logs=new javafx.scene.control.TitledPane();logs.textProperty().bind(Lang.bindingText("play.log"));logs.setContent(console);logs.setExpanded(false);console.setPrefHeight(180);
        console.setBusyListener(busy->{if(busy)logs.setExpanded(true);});
        VBox column = new VBox(12, this.header, this.list, this.detail, this.statusLine,logs);
        column.setMaxWidth(1080);
        column.setMaxHeight(Double.MAX_VALUE);
        HBox centered = new HBox(column);
        HBox.setHgrow(column,Priority.ALWAYS);
        centered.setFillHeight(true);
        centered.setAlignment(javafx.geometry.Pos.TOP_CENTER);
        VBox.setVgrow(centered, Priority.ALWAYS);
        column.maxWidthProperty().bind(centered.widthProperty().subtract(8));

        getChildren().add(centered);
        rebuild();
        Lang.languageProperty().addListener((obs,old,value)->rebuild());
    }

    /** A growable horizontal spring (for centering). */
    private static Region spring() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }

    /** The scrollable card grid + empty hint, grouped for show/hide. */
    private javafx.scene.layout.Pane listPane() {
        Label heading=Lang.label("packui.emptyTitle");heading.getStyleClass().add("account-welcome-title");heading.setWrapText(true);
        Button create=Lang.button("modpacks.new");create.getStyleClass().addAll("install-button","new-pack-button");create.setGraphic(UiIcon.of("plus",18));create.setOnAction(e->newDialog.showAndCreate(created->rebuild()));
        var art=UiIcon.of("modpacks",56);art.getStyleClass().add("pack-empty-icon");emptyWelcome.getChildren().setAll(art,heading,emptyHint,create);emptyWelcome.setAlignment(Pos.CENTER);emptyWelcome.setMinHeight(320);emptyWelcome.setMaxHeight(440);emptyWelcome.getStyleClass().add("pack-empty-welcome");
        VBox pane = new VBox(8, this.gridScroller, this.emptyWelcome);pane.setAlignment(Pos.CENTER);VBox.setVgrow(emptyWelcome,Priority.ALWAYS);
        VBox.setVgrow(this.gridScroller, Priority.ALWAYS);
        pane.setMaxHeight(Double.MAX_VALUE);
        return pane;
    }

    /** Refreshes cards (after installs/deletes from other tabs). */
    public void onShown() {
        rebuild();
    }

    /** Opens the detail page for one pack (banner, metadata, mods, sort). */
    private void onOpen(Modpack pack) {
        this.modpacks.visit(pack);
        this.detail.refresh(pack);
        prepareSuggestion(pack);
        this.header.setVisible(false);
        this.header.setManaged(false);
        // Both the grid host and the detail page grew in the column, so an
        // empty-but-growing grid host would push the detail down and leave a
        // dead band above it. Take it out of layout entirely while open.
        this.list.setVisible(false);
        this.list.setManaged(false);
        VBox.setVgrow(this.list, Priority.NEVER);
        this.detail.setVisible(true);
        this.detail.setManaged(true);
        VBox.setVgrow(this.detail, Priority.ALWAYS);
    }

    private void prepareSuggestion(Modpack pack){
        if(!dev.freebuff.launcher.modpack.BundledPacks.needsPreparation(pack)||!pack.operation.compareAndSet(false,true))return;
        pack.busy=true;detail.operationsBusy(true);statusLine.setText(Lang.tr("preset.preparing"));
        app.workers().submit(()->{String error=null;try{dev.freebuff.launcher.modpack.BundledPacks.prepare(modpacks,pack);}catch(Exception failure){error=failure.getMessage()==null?"preset.failed":failure.getMessage();if(failure instanceof InterruptedException)Thread.currentThread().interrupt();}final String failure=error;Platform.runLater(()->{pack.busy=false;pack.operation.set(false);if(detail.currentPack()==pack){detail.operationsBusy(false);detail.refresh(pack);}statusLine.setText(failure==null?"":Lang.tr(failure.startsWith("preset.")?failure:"preset.failed"));rebuild();});});
    }

    private void showGrid() {
        this.header.setVisible(true);
        this.header.setManaged(true);
        this.list.setVisible(true);
        this.list.setManaged(true);
        VBox.setVgrow(this.list, Priority.ALWAYS);
        this.detail.setVisible(false);
        this.detail.setManaged(false);
        rebuild();
    }

    /** Uninstalls one jar from a pack (runs on a worker; FX-safe updates). */
    private void uninstallMod(Modpack pack, String jarName) {
        modActions.remove(pack,jarName);
    }

    private void refreshPackViews(){
        if(detail!=null&&detail.isVisible())detail.refresh(detail.currentPack());
        rebuild();
    }

    private record CardState(String name,String version,String loader,String loaderVersion,String banner,int mods,String played,long lastPlayed,boolean pinned,String language){}
    private record CachedCard(CardState state,ModpackCard card){}
    private final java.util.Map<Modpack,CachedCard> cardCache=new java.util.IdentityHashMap<>();
    private void rebuild() {
        double position=gridScroller.getVvalue();
        cardCache.keySet().removeIf(pack->!modpacks.modpacks().contains(pack));
        var nodes=this.modpacks.modpacks().stream()
                .sorted(java.util.Comparator.comparing((Modpack p)->!p.pinned))
                .<javafx.scene.Node>map(pack -> {
                    CardState state=new CardState(pack.name,pack.mcVersion,pack.loader,pack.loaderVersion,pack.bannerPath,pack.mods==null?0:pack.mods.size(),ModpackDetailView.formatPlaytime(pack.playtimeMs()),pack.lastPlayed,pack.pinned,Lang.language().code);
                    CachedCard cached=cardCache.get(pack);if(cached!=null&&state.equals(cached.state())){cached.card().refreshArtwork();return cached.card();}
                    ModpackCard card=new ModpackCard(pack,this::onLaunch,this::onDelete,this::onOpen);
                    card.management(actions.menu(pack));cardCache.put(pack,new CachedCard(state,card));return card;
                })
                .toList();
        if(!grid.getChildren().equals(nodes)){grid.getChildren().setAll(nodes);layoutCards();Platform.runLater(()->gridScroller.setVvalue(position));}
        boolean empty = this.modpacks.modpacks().isEmpty();
        packCount.setText(Integer.toString(modpacks.modpacks().size()));packCount.setVisible(!empty);packCount.setManaged(!empty);
        createPack.setVisible(!empty);createPack.setManaged(!empty);
        emptyWelcome.setVisible(empty);emptyWelcome.setManaged(empty);
        this.emptyHint.setVisible(empty);
        this.emptyHint.setManaged(empty);
        this.gridScroller.setVisible(!empty);
        this.gridScroller.setManaged(!empty);
        // A detail page left open across a delete must not reference a
        // pack that no longer exists.
        if (this.detail.isVisible() && empty) {
            showGrid();
        }
    }

    private void onLaunch(Modpack pack) {
        this.launches.launch(pack, this.console);
    }

    private void onDelete(Modpack pack) {
        if(pack.busy||pack.sessionStart>0){statusLine.setText(Lang.tr("ux.closeGame"));return;}
        DeleteModpackDialog.Decision decision =
                new DeleteModpackDialog(pack.name).showAndConfirm();
        if (decision == null || !decision.confirmed()) {
            return;
        }
        // File deletion can be slow; keep it off the FX thread.
        this.app.workers().submit(() -> {
            try {
                this.modpacks.delete(pack, decision.deleteFiles());
            } catch (Exception e) {
                Platform.runLater(() -> this.console.setStatus(
                        Lang.tr("modpacks.deleteFailed", e.getMessage())));
                return;
            }
            Platform.runLater(this::rebuild);
        });
    }
    private void layoutCards(){
        double width=grid.getWidth()-grid.getPadding().getLeft()-grid.getPadding().getRight();if(width<=0)return;
        int columns=Math.max(1,Math.min(4,(int)((width+18)/310)));double size=Math.floor((width-(columns-1)*18)/columns)-1.5;
        for(var node:grid.getChildren())if(node instanceof javafx.scene.layout.Region card){card.setMinWidth(0);card.setPrefWidth(size);card.setMaxWidth(size);}
    }
}
