package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modrinth.ModrinthInstaller;
import dev.freebuff.launcher.modrinth.ModrinthModels;
import dev.freebuff.launcher.modrinth.ModrinthService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The Modrinth store tab: a search bar scoped to the selected modpack's
 * Minecraft version + loader (shown as a chip so the scope is never a
 * mystery), a responsive card grid of results, and the install-target
 * popup flow. Downloads run on workers; the FX thread only ever renders
 * results.
 */
public final class ModsView extends VBox {
    private static final int RESULT_LIMIT=70;
    private final Button recentButton=Lang.button("catalog.recent");
    private final Label resultCount=new Label();
    private final javafx.scene.control.ProgressIndicator loading=new javafx.scene.control.ProgressIndicator();
    private final VBox emptyState=new VBox(12);
    private final javafx.beans.property.StringProperty emptyKey=new javafx.beans.property.SimpleStringProperty("catalog.noPack");
    private final javafx.beans.property.StringProperty emptyHelpKey=new javafx.beans.property.SimpleStringProperty("catalog.noPackHelp");
    private final Button emptyAction=new Button();
    private Runnable managePacks;
    private String browseSort="downloads",listingSort="downloads";
    private boolean searching;

    private final LauncherApp app;
    private final ModrinthService modrinth;
    private final ModrinthInstaller installer;
    private final ModpackPicker modpackPicker;
    private final InstallTargetDialog targetDialog;
    private final TextField searchBox = new TextField();
    private final FlowPane grid = new FlowPane();
    private final Label status = new Label();
    private final Button searchButton = new Button();
    private final Button popularButton = new Button();
    private int requestId;
    private String inFlightKey="";
    private final javafx.scene.control.ComboBox<String> loaderFilter=new javafx.scene.control.ComboBox<>();
    private java.util.concurrent.Future<?> searchTask;
    private boolean refreshingPicker;
    private double sizedCardWidth=Double.NaN;
    private final ScrollPane scroller = new ScrollPane(this.grid);
    /** Pack whose results are currently on screen ("" = none loaded yet). */
    private String loadedFor = "";
    /** Query the on-screen results belong to ("" = the popular listing). */
    private String loadedQuery = "";
    private final StackPane overlayLayer;
    private boolean scopedResults=true;
    private final javafx.scene.control.ProgressBar installProgress=new javafx.scene.control.ProgressBar();
    private final Button undo=Lang.button("ux.undoInstall");
    private boolean installing;

    public ModsView(LauncherApp app, LauncherPaths paths,
                    dev.freebuff.launcher.modpack.ModpackManager modpacks,
                    ModrinthService modrinth, StackPane overlayLayer) {
        this(app,paths,modpacks,modrinth,overlayLayer,null);
    }
    public ModsView(LauncherApp app,LauncherPaths paths,dev.freebuff.launcher.modpack.ModpackManager modpacks,
                    ModrinthService modrinth,StackPane overlayLayer,Runnable managePacks){
        this.managePacks=managePacks;
        this.app = app;
        this.packManager=modpacks;
        this.overlayLayer=overlayLayer;
        this.modrinth = modrinth;
        this.installer = new ModrinthInstaller(modrinth, paths, modpacks);
        this.modpackPicker = new ModpackPicker(modpacks);
        this.targetDialog = new InstallTargetDialog(overlayLayer, modpacks);

        getStyleClass().addAll("view","mods-catalog");
        setSpacing(18);
        setPadding(new Insets(24));

        // --- header -------------------------------------------------------
        Label title = new Label();
        title.getStyleClass().add("view-title");
        Lang.bind(title, "nav.mods");



        Label subtitle=Lang.label("catalog.subtitle");subtitle.setWrapText(true);subtitle.getStyleClass().add("empty-hint");
        VBox heading=new VBox(6,title,subtitle);heading.setMinWidth(0);HBox.setHgrow(heading,Priority.ALWAYS);
        Label targetLabel=Lang.label("catalog.target");targetLabel.getStyleClass().add("support-note");
        modpackPicker.comboBox().setPrefWidth(220);modpackPicker.comboBox().setMinWidth(150);modpackPicker.comboBox().setMaxWidth(250);
        VBox target=new VBox(6,targetLabel,modpackPicker.comboBox());target.getStyleClass().add("catalog-target");target.setMinWidth(0);
        HBox header=new HBox(20,heading,target);header.setAlignment(Pos.CENTER_LEFT);

        // --- search bar -----------------------------------------------------
        this.searchBox.getStyleClass().add("text-field");this.searchBox.setMinWidth(0);this.searchBox.setId("catalog-search");
        HBox.setHgrow(this.searchBox, Priority.ALWAYS);
        Lang.bindPrompt(this.searchBox, "mods.search.prompt");
        this.searchBox.setOnAction(e -> onSearch());
        // Esc clears the query, matching the pack detail filter.
        this.searchBox.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                this.searchBox.clear();
            }
        });
        // Emptying the box (backspacing everything out, or Esc) returns the
        // store to its popular listing instead of leaving stale results
        // captioned with a query the user already deleted.
        this.searchBox.textProperty().addListener((obs, old, text) -> {
            if ((text == null || text.isBlank()) && !this.loadedQuery.isBlank()) {
                loadPopular();
            }
        });

        Lang.bind(this.searchButton, "common.search");
        this.searchButton.getStyleClass().addAll("action-button", "search-button");
        this.searchButton.setGraphic(UiIcon.of("search",16));this.searchButton.setOnAction(e -> onSearch());

        // "Popular": ranked by total downloads for the selected pack's
        // Minecraft version + loader — also the default view of the tab.
        Lang.bind(this.popularButton, "mods.popular");
        this.popularButton.getStyleClass().addAll("action-button", "popular-button");
        this.popularButton.setOnAction(e -> browse("downloads"));
        recentButton.getStyleClass().addAll("action-button","catalog-recent");recentButton.setOnAction(e->browse("updated"));

        HBox searchBar=new HBox(10,this.searchBox,this.searchButton);searchBar.setAlignment(Pos.CENTER_LEFT);searchBar.getStyleClass().add("catalog-search-bar");
        Region spring=new Region();HBox.setHgrow(spring,Priority.ALWAYS);resultCount.getStyleClass().add("support-note");
        loading.setMaxSize(20,20);loading.setPrefSize(20,20);loading.setVisible(false);loading.managedProperty().bind(loading.visibleProperty());loading.setId("catalog-loading");
        loaderFilter.getItems().add("");loaderFilter.getItems().addAll(dev.freebuff.launcher.game.LoaderCatalog.ids());loaderFilter.setValue("");loaderFilter.setId("catalog-loader-filter");LoaderBadge.cells(loaderFilter,true);loaderFilter.setPrefWidth(182);loaderFilter.setOnAction(e->{if(!refreshingPicker)loadPopular();});
        HBox browseBar=new HBox(10,popularButton,recentButton,loaderFilter,spring,loading,resultCount);browseBar.setAlignment(Pos.CENTER_LEFT);

        // --- card grid -------------------------------------------------------
        this.grid.getStyleClass().add("mod-grid");
        this.grid.setHgap(18);
        this.grid.setVgap(18);
        this.grid.setPadding(new Insets(4));
        this.grid.widthProperty().addListener((obs, old, width) -> {layoutCards();materializeVisibleCards();});

        ScrollPane scroller = this.scroller;
        scroller.getStyleClass().add("card-scroller");
        scroller.setFitToWidth(true);
        scroller.setMinHeight(0);
        SmoothScroll.install(scroller);
        scroller.viewportBoundsProperty().addListener((obs, old, bounds) -> {layoutCards();materializeVisibleCards();});
        scroller.vvalueProperty().addListener((obs,old,value)->materializeVisibleCards());
        scroller.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED,this::prepareTabTraversal);
        scroller.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroller, Priority.ALWAYS);

        this.status.getStyleClass().add("console-status");

        installProgress.setMaxWidth(Double.MAX_VALUE);installProgress.setVisible(false);installProgress.managedProperty().bind(installProgress.visibleProperty());
        undo.setVisible(false);undo.managedProperty().bind(undo.visibleProperty());undo.setOnAction(e->undoInstall());
        HBox feedback=new HBox(12,this.status,undo);feedback.setAlignment(Pos.CENTER_LEFT);this.status.setWrapText(true);HBox.setHgrow(this.status,Priority.ALWAYS);
        Label emptyTitle=new Label();emptyTitle.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(()->Lang.tr(emptyKey.get()),emptyKey,Lang.strings()));emptyTitle.getStyleClass().add("section-title");emptyTitle.setWrapText(true);
        Label emptyHelp=new Label();emptyHelp.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(()->Lang.tr(emptyHelpKey.get()),emptyHelpKey,Lang.strings()));emptyHelp.setWrapText(true);emptyHelp.getStyleClass().add("empty-hint");emptyHelp.setMaxWidth(400);
        emptyAction.getStyleClass().add("action-button");emptyAction.setOnAction(e->{if(modpackPicker.selected()==null){if(this.managePacks!=null)this.managePacks.run();}else if("catalog.error".equals(emptyKey.get()))retry();else browse("downloads");});
        emptyState.getStyleClass().add("catalog-empty");emptyState.setAlignment(Pos.CENTER);emptyState.getChildren().setAll(UiIcon.of("search",40),emptyTitle,emptyHelp,emptyAction);emptyState.setVisible(false);emptyState.managedProperty().bind(emptyState.visibleProperty());
        StackPane catalog=new StackPane(scroller,emptyState);catalog.setMinSize(0,0);VBox.setVgrow(catalog,Priority.ALWAYS);
        getChildren().addAll(header,searchBar,browseBar,catalog,installProgress,feedback);

        this.status.setText(Lang.tr("mods.createFirst"));
        this.modpackPicker.selectedPackProperty().addListener((obs, old, pack) -> {
            if (!refreshingPicker && getScene() != null) { loadPopular(); }
            undo.setVisible(pack!=null&&new dev.freebuff.launcher.modrinth.ModHistory(paths).available(pack));
        });
        Lang.languageProperty().addListener((obs,old,value)->{
            if(!searching){updateCount();if(!installing&&!grid.getChildren().isEmpty())listingStatus();}
        });
    }

    /** Called when the shell shows this view so the picker stays current. */
    public void onShown() {
        if(installing)return;
        refreshingPicker=true;try{this.modpackPicker.refresh();}finally{refreshingPicker=false;}
        Modpack pack = this.modpackPicker.selected();

        if (pack == null) {
            clearSearch();
            this.status.setText(Lang.tr("mods.createFirst"));
            return;
        }
        // A different pack means the old results are for the wrong
        // environment — reload instead of showing misleading cards.
        if (this.grid.getChildren().isEmpty() || !environment(pack).equals(this.loadedFor)) {
            loadPopular();
        }
    }

    /**
     * Preselects a pack for its store (detail → Add mods). The actual load
     * happens once in {@link #onShown()}, which the shell calls right after
     * this — loading here too would fire the same search twice.
     */
    public void focusPack(Modpack pack) {
        refreshingPicker=true;try{this.modpackPicker.refresh();this.modpackPicker.select(pack);}finally{refreshingPicker=false;}
        // Reset the bookkeeping BEFORE clearing the box so the clear does not
        // kick off a duplicate popular load for the previous pack.
        this.loadedFor = ""; // the grid still holds the previous pack's results
        this.loadedQuery = "";
        this.searchBox.clear();
    }

    /** Loads the most-downloaded mods for the selected pack's environment. */
    private void loadPopular() {
        load("", browseSort, true);
    }

    private void browse(String sort){if(installing)return;browseSort=sort;loadedQuery="";searchBox.clear();loadPopular();}
    private void retry(){if(installing)return;load(loadedQuery,listingSort,loadedQuery.isBlank());}
    private void updateCount(){resultCount.setText(grid.getChildren().isEmpty()?"":loadedQuery.isBlank()?Lang.tr("downloads".equals(listingSort)?"catalog.suggested":"catalog.recent"):Lang.tr("catalog.count",grid.getChildren().size()));}
    private void listingStatus(){status.setText(!scopedResults?Lang.tr("mods.fallbackStatus",modpackPicker.selected()==null?"":modpackPicker.selected().mcVersion,grid.getChildren().size()):loadedQuery.isBlank()?("downloads".equals(listingSort)?"Most popular mods for Minecraft":Lang.tr("catalog.recent")):Lang.tr("mods.results",grid.getChildren().size(),loadedQuery));}
    private void showEmpty(String key,String help){emptyKey.set(key);emptyHelpKey.set(help);Lang.bind(emptyAction,modpackPicker.selected()==null?"modpacks.new":"catalog.error".equals(key)?"catalog.retry":"mods.popular");emptyAction.setVisible(modpackPicker.selected()!=null||managePacks!=null);emptyAction.setManaged(emptyAction.isVisible());emptyState.setVisible(true);}
    private void searching(boolean value){searching=value;loading.setVisible(value);grid.setDisable(value);grid.setOpacity(value?.45:1);if(value){emptyState.setVisible(false);resultCount.setText("");}else updateCount();}
    private void catalogBusy(boolean busy){searchBox.setDisable(busy);searchButton.setDisable(busy);popularButton.setDisable(busy);recentButton.setDisable(busy);modpackPicker.comboBox().setDisable(busy);for(var node:grid.getChildren())if(node instanceof ModCard card)card.catalogBusy(busy);}
    private void onSearch() {
        if(installing)return;
        String text = this.searchBox.getText();
        load(text == null ? "" : text.trim(), "relevance", false);
    }

    private String environment(Modpack pack){return pack.name+"|"+pack.mcVersion+"|"+pack.loader+"|"+loaderFilter.getValue();}
    private void clearSearch(){
        requestId++;if(searchTask!=null)searchTask.cancel(true);
        inFlightKey="";loadedFor="";grid.getChildren().clear();searching(false);showEmpty("catalog.noPack","catalog.noPackHelp");
    }

    /**
     * Searches Modrinth on a worker for the selected pack's Minecraft
     * version + loader; the FX thread only renders the results.
     *
     * @param popular selects the status wording (top-downloads vs query)
     */
    private void load(String query, String sort, boolean popular) {
        if(installing)return;
        Modpack pack = this.modpackPicker.selected();
        if (pack == null) {
            clearSearch();
            this.status.setText(Lang.tr("mods.createFirst"));
            return;
        }
        String environment=environment(pack),version=pack.mcVersion,loader=loaderFilter.getValue()==null||loaderFilter.getValue().isBlank()?pack.loader:loaderFilter.getValue();
        boolean explicitLoader=loaderFilter.getValue()!=null&&!loaderFilter.getValue().isBlank();
        String requestKey=environment+"|"+sort+"|"+query;
        if(requestKey.equals(inFlightKey))return;
        if(searchTask!=null&&!searchTask.isDone())searchTask.cancel(true);
        inFlightKey=requestKey;
        int currentRequest = ++this.requestId;
        this.loadedFor = environment;
        this.loadedQuery = query;this.listingSort=sort;searching(true);
        popularButton.getStyleClass().remove("catalog-tab-active");recentButton.getStyleClass().remove("catalog-tab-active");if(query.isBlank())("updated".equals(sort)?recentButton:popularButton).getStyleClass().add("catalog-tab-active");
        this.status.setText(Lang.tr("common.loading"));
        this.searchTask=this.app.workers().submit(() -> {
            try {
                List<ModrinthModels.ModrinthHit> hits = this.modrinth
                        .search(query, version, loader, sort, 0, RESULT_LIMIT).hits();
                // A brand-new Minecraft release has almost no builds yet, so a
                // strict version search can hide a mod that plainly exists on
                // Modrinth. Only when the scoped search found nothing, widen
                // the net (loader first, then any loader) and say so in the
                // status line instead of showing an empty store.
                boolean fallback = false;
                if (hits.isEmpty() && !query.isBlank()) {
                    hits = this.modrinth.search(query, null, loader, sort, 0, RESULT_LIMIT).hits();
                    fallback = true;
                    if (hits.isEmpty()&&!explicitLoader) {
                        hits = this.modrinth.search(query, null, null, sort, 0, RESULT_LIMIT).hits();
                    }
                }
                List<ModrinthModels.ModrinthHit> result = hits.stream().limit(RESULT_LIMIT).toList();
                boolean usedFallback = fallback;
                Platform.runLater(() -> {
                    if (currentRequest != this.requestId || modpackPicker.selected()!=pack || !environment.equals(environment(pack))) { return; }
                    this.scopedResults=!usedFallback;
                    renderResults(result,()->{inFlightKey="";searching(false);if(result.isEmpty())showEmpty("catalog.empty","catalog.emptyHelp");listingStatus();});
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    if (currentRequest == this.requestId) {
                        inFlightKey="";
                        grid.getChildren().clear();searching(false);showEmpty("catalog.error","catalog.errorHelp");
                        this.status.setText(Lang.tr(LaunchService.failureKey(e)));
                    }
                });
            }
        });
    }

    private void renderResults(List<ModrinthModels.ModrinthHit> hits,Runnable finished) {
        boolean same=hits.size()==grid.getChildren().size();
        for(int i=0;same&&i<hits.size();i++)same=grid.getChildren().get(i) instanceof ModCard card&&card.hit().equals(hits.get(i));
        if(!same){
            var cards=new java.util.ArrayList<ModCard>(hits.size());
            for(var hit:hits)cards.add(new ModCard(hit,this::onDownload,true));
            grid.getChildren().setAll(cards);sizedCardWidth=Double.NaN;layoutCards();
        }
        scroller.setVvalue(0);refreshInstalledStates();materializeVisibleCards();finished.run();
    }
    private void refreshInstalledStates(){
        Modpack pack=modpackPicker.selected();java.util.Set<String> installedPrefixes=new java.util.HashSet<>();
        if(pack!=null)for(String name:pack.mods==null?List.<String>of():pack.mods){String lower=name.toLowerCase(java.util.Locale.ROOT);for(int dash=lower.indexOf('-');dash>=0;dash=lower.indexOf('-',dash+1))installedPrefixes.add(lower.substring(0,dash+1));}
        for(var node:grid.getChildren())if(node instanceof ModCard card){boolean installed=installedPrefixes.contains(card.hit().slug().toLowerCase(java.util.Locale.ROOT)+"-");card.compatibility(installed?"ux.installed":scopedResults&&(loaderFilter.getValue()==null||loaderFilter.getValue().isBlank()||pack!=null&&loaderFilter.getValue().equals(pack.loader))?"ux.compatible":"ux.checkCompatibility",pack==null?"":pack.mcVersion);card.state(installed?"ux.checkUpdates":"mods.download",false);card.catalogBusy(installing);}
    }
    private void materializeVisibleCards(){
        if(grid.getChildren().isEmpty())return;
        double width=Math.max(1,grid.getWidth()-grid.getPadding().getLeft()-grid.getPadding().getRight()-1);
        int columns=Math.max(1,(int)((width+18)/280));int rows=(grid.getChildren().size()+columns-1)/columns;
        double viewport=Math.max(1,scroller.getViewportBounds().getHeight());double rowHeight=354+grid.getVgap();
        double content=grid.getPadding().getTop()+rows*rowHeight-grid.getVgap()+grid.getPadding().getBottom();
        double top=scroller.getVvalue()*Math.max(0,content-viewport);
        int first=Math.max(0,(int)(top/rowHeight)-1),last=Math.min(rows-1,(int)((top+viewport)/rowHeight)+1);
        for(int i=first*columns;i<Math.min(grid.getChildren().size(),(last+1)*columns);i++)if(grid.getChildren().get(i) instanceof ModCard card)card.materialize();
    }

    private void prepareTabTraversal(javafx.scene.input.KeyEvent event){
        if(event.getCode()!=KeyCode.TAB)return;
        javafx.scene.Node target=event.getTarget() instanceof javafx.scene.Node node?node:null;
        while(target!=null&&!(target instanceof ModCard))target=target.getParent();
        if(!(target instanceof ModCard))return;
        int step=event.isShiftDown()?-1:1,index=grid.getChildren().indexOf(target)+step;
        int columns=Math.max(1,(int)((Math.max(1,grid.getWidth())+18)/280));
        for(int n=0;n<columns*2&&index>=0&&index<grid.getChildren().size();n++,index+=step){
            ModCard card=(ModCard)grid.getChildren().get(index);if(!card.materialized()){card.materialize();card.applyCss();card.layout();}
        }
    }
    private void layoutCards() {
        double width = Math.floor(this.grid.getWidth() - this.grid.getPadding().getLeft()
                - this.grid.getPadding().getRight() - 1);
        if (width <= 0) { return; }
        int columns = Math.max(1, (int) ((width + 18) / 280));
        // Leave a pixel per card for JavaFX's per-node rounding at 125/150% DPI.
        double cardWidth = Math.floor((width - (columns - 1) * 18) / columns) - 1.5;
        if(Double.compare(sizedCardWidth,cardWidth)==0)return;sizedCardWidth=cardWidth;
        for (javafx.scene.Node node : this.grid.getChildren()) {
            if (node instanceof javafx.scene.layout.Region card) {
                card.setPrefWidth(cardWidth);
                card.setMaxWidth(cardWidth);
            }
        }
    }
    /** Opens the in-app target overlay, then downloads into the chosen pack. */
    private void onDownload(ModrinthModels.ModrinthHit hit) {
        if(installing||searching)return;
        Modpack target=modpackPicker.selected();
        if(target==null)targetDialog.showFor(hit.title(),pack->prepare(hit,pack));else prepare(hit,target);
    }

    private ModCard card(ModrinthModels.ModrinthHit hit){return grid.getChildren().stream().filter(n->n instanceof ModCard c&&c.hit()==hit).map(n->(ModCard)n).findFirst().orElse(null);}
    private void prepare(ModrinthModels.ModrinthHit hit,Modpack pack){
        if(pack.sessionStart>0){status.setText(Lang.tr("ux.closeGame"));return;}
        installing=true;ModCard card=card(hit);if(card!=null)card.state("ux.checking",true);
        status.setText(Lang.tr("ux.checking"));
        app.workers().submit(()->{
            try {
                var plan=installer.plan(hit,pack);
                Platform.runLater(()->{
                    installing=false;
                    if(card!=null)card.state("mods.download",false);
                    if(plan.downloads()==0){status.setText(Lang.tr("ux.upToDate"));if(card!=null){card.state("ux.installed",true);card.compatibility("ux.installed");}return;}
                    VBox files=new VBox(7);files.getChildren().add(Lang.label("ux.compatible",pack.mcVersion));
                    files.getChildren().add(Lang.label("ux.installSummary",plan.downloads(),String.format(Lang.locale(),"%.1f",plan.bytes()/1048576.0)));
                    for(var file:plan.closure().missing()){VBox versionRow=new VBox(5,new Label(file.title()+" · "+file.version().versionNumber()),LoaderBadge.row(file.version().loaders()));files.getChildren().add(versionRow);}
                    ScrollPane list=new ScrollPane(files);list.setFitToWidth(true);list.setMaxHeight(260);list.getStyleClass().add("card-scroller");
                    var confirm=new OverlayDialogs.Overlay().header(Lang.tr("ux.installReview"),hit.title()+" → "+pack.name).content(list);
                    confirm.addButton(Lang.tr("common.cancel"),false,null);
                    confirm.addButton(Lang.tr("mods.download"),true,()->install(plan,hit,pack));
                    confirm.show(overlayLayer);
                });
            }catch(Exception failure){Platform.runLater(()->{installing=false;if(card!=null)card.state("mods.download",false);boolean incompatible=failure instanceof ModrinthInstaller.IncompatibleDependencyException||String.valueOf(failure.getMessage()).startsWith("No ");status.setText(Lang.tr(incompatible?"ux.noCompatible":LaunchService.failureKey(failure),pack.mcVersion));});}
        });
    }
    private void install(ModrinthInstaller.Plan plan,ModrinthModels.ModrinthHit hit,Modpack pack){
        if(installing)return;installing=true;installProgress.setVisible(true);installProgress.setProgress(0);undo.setDisable(true);
        ModCard card=card(hit);if(card!=null)card.state("ux.installing",true);
        catalogBusy(true);
        status.setText(Lang.tr("install.working",hit.title()));
        FxLatest<Long> progress=new FxLatest<>(done->{
            installProgress.setProgress(plan.bytes()>0?Math.min(1,done/(double)plan.bytes()):-1);
            status.setText(Lang.tr("ux.bytes",String.format(Lang.locale(),"%.1f",done/1048576.0),String.format(Lang.locale(),"%.1f",plan.bytes()/1048576.0)));
        });
        app.workers().submit(()->{
            boolean success;
            try{installer.install(plan,pack,progress::submit);success=true;}catch(Exception failure){success=false;}
            final boolean installed=success;
            progress.finish(()->{
                if(installed){status.setText(Lang.tr("ux.installComplete"));if(card!=null){card.state("ux.installed",true);card.compatibility("ux.installed");}undo.setVisible(true);}
                else{status.setText(Lang.tr("ux.installFailed"));if(card!=null)card.state("mods.download",false);}
                installing=false;installProgress.setVisible(false);undo.setDisable(false);
                catalogBusy(false);
            });
        });
    }
    private void undoInstall(){
        Modpack pack=modpackPicker.selected();if(pack==null||installing)return;
        installing=true;undo.setDisable(true);catalogBusy(true);
        app.workers().submit(()->{try{
            new dev.freebuff.launcher.modrinth.ModHistory(appPaths()).undo(pack);installerRefresh(pack);
            Platform.runLater(()->{installing=false;catalogBusy(false);undo.setDisable(false);undo.setVisible(false);status.setText(Lang.tr("ux.undoDone"));loadedFor="";onShown();});
        }catch(Exception failure){Platform.runLater(()->{installing=false;catalogBusy(false);undo.setDisable(false);status.setText(Lang.tr(String.valueOf(failure.getMessage()).startsWith("ux.")?failure.getMessage():"ux.failure.generic"));});}});
    }

    private dev.freebuff.launcher.config.LauncherPaths appPaths(){return packManager.paths();}
    private dev.freebuff.launcher.modpack.ModpackManager packManager;
    private void installerRefresh(Modpack pack)throws java.io.IOException{packManager.refreshMods(pack);}
}
