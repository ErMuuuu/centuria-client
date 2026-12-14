package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Modpack detail page, modelled on Modrinth's pack view: a full-width hero
 * banner with the pack name, version chips and a prominent Launch button,
 * a search box that filters installed mods as you type, a sort selector,
 * and mod rows led by each mod's own artwork.
 */
public final class ModpackDetailView extends BorderPane {

    /** Sort modes for the installed-mods list. */
    public enum SortMode {
        NAME_ASC("mods.sort.nameAsc"),
        NAME_DESC("mods.sort.nameDesc"),
        DATE_ADDED("mods.sort.dateAdded"),
        FILE_SIZE("mods.sort.fileSize");

        private final String key;

        SortMode(String key) {
            this.key = key;
        }

        String key() {
            return this.key;
        }
    }

    /**
     * One installed jar as the list needs it. {@code titleKey} is the
     * display name lowercased once, so filtering and sorting never re-read
     * the jar per keystroke or comparison.
     */
    private record ModRow(String jar, Path path, String titleKey, long installedAt, long size,boolean enabled,boolean editable) {
    }

    private final ModpackManager modpacks;
    private final BiConsumer<Modpack, String> uninstall;
    private final LaunchService launches;
    private final ConsolePane console;
    private final Runnable onBack;
    private final Consumer<Modpack> onBrowseMods;

    private Modpack modpack;
    private List<ModRow> rows = List.of();
    /** True while a background directory scan owns {@link #rows}. */
    private boolean scanning;
    @FunctionalInterface public interface BulkStateAction{
        void apply(Modpack pack,java.util.Set<String> selection,boolean enabled,Consumer<java.util.Set<String>> applied);
    }
    private BulkStateAction bulkStateAction;
    private boolean changingSelection;
    public void bulkStateAction(BulkStateAction action){bulkStateAction=action;}
    private final javafx.collections.ObservableSet<String> selectedKeys=javafx.collections.FXCollections.observableSet(new java.util.HashSet<>());
    private final javafx.scene.control.CheckBox selectShown=new javafx.scene.control.CheckBox();
    private final Label selectionCount=new Label();
    private final Button enableSelected=Lang.button("modselect.enable"),disableSelected=Lang.button("modselect.disable"),clearSelection=Lang.button("modselect.clear");
    private final java.util.Map<String,Boolean> renderedModStates=new java.util.HashMap<>();
    private final javafx.beans.property.BooleanProperty operationsBusy=new javafx.beans.property.SimpleBooleanProperty();
    private BiConsumer<Modpack,String> toggleAction,updateAction;
    private Consumer<Modpack> updateAllAction;
    public void operationsBusy(boolean value){operationsBusy.set(value);}
    public void modActions(BiConsumer<Modpack,String> toggle,BiConsumer<Modpack,String> update,Consumer<Modpack> all){toggleAction=toggle;updateAction=update;updateAllAction=all;}
    private enum ModFilter {ALL,ENABLED,DISABLED}
    private final ComboBox<ModFilter> stateFilter=new ComboBox<>();
    /** Discards scans whose result a newer refresh already superseded. */
    private int scanSeq;
    private java.util.concurrent.Future<?> scanTask;

    private final ImageView banner = new ImageView();
    private final Label bannerTitle = new Label();
    private final javafx.scene.layout.FlowPane chips = new javafx.scene.layout.FlowPane(7,7);
    private final VBox shortcuts=new VBox();
    private Consumer<Modpack> renameAction;
    private java.util.function.Function<Modpack,javafx.scene.Node> shortcutsFactory;
    public void renameAction(Consumer<Modpack> action){renameAction=action;}
    public void shortcuts(java.util.function.Function<Modpack,javafx.scene.Node> factory){shortcutsFactory=factory;}
    private final Label modCount = new Label();
    private final TextField search = new TextField();
    private final ComboBox<SortMode> sortBox = new ComboBox<>();
    private final VBox emptyState = new VBox(12);
    private final ListView<ModRow> modList = new ListView<>();
    private record ViewState(String query,SortMode sort,double scroll){}
    private final java.util.Map<String,ViewState> states=new java.util.HashMap<>();
    private double savedScroll;
    private javafx.scene.layout.FlowPane packTools;
    private java.util.function.Function<Modpack,javafx.scene.Node> managementFactory;
    private javafx.scene.Node management;
    public void management(java.util.function.Function<Modpack,javafx.scene.Node> factory){managementFactory=factory;}

    public ModpackDetailView(ModpackManager modpacks, BiConsumer<Modpack, String> uninstall,
                             LaunchService launches, ConsolePane console, Runnable onBack,
                             Consumer<Modpack> onBrowseMods) {
        this.modpacks = modpacks;
        this.uninstall = uninstall;
        this.launches = launches;
        this.console = console;
        this.onBack = onBack;
        this.onBrowseMods = onBrowseMods;

        getStyleClass().add("modpack-detail");
        setPadding(new Insets(0, 0, 0, 0));
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        // --- top row: back + pack-level actions ---------------------------
        Button back = Lang.button("modpacks.back");
        back.setGraphic(UiIcon.of("back",16));
        
        back.getStyleClass().addAll("action-button", "back-button");
        back.setOnAction(e -> this.onBack.run());

        Button rename = Lang.button("modpacks.rename");
        rename.getStyleClass().add("action-button");
        rename.setGraphic(UiIcon.of("edit",16));
        rename.setId("pack-rename");
        rename.setOnAction(e -> {if(renameAction!=null&&this.modpack!=null)renameAction.accept(this.modpack);});

        Button changeBanner = Lang.button("modpacks.banner.change");
        changeBanner.setGraphic(UiIcon.of("image",16));
        changeBanner.getStyleClass().add("action-button");
        changeBanner.setOnAction(e -> pickBanner());

        Region topSpring = new Region();
        HBox.setHgrow(topSpring, Priority.ALWAYS);
        javafx.scene.layout.FlowPane topRow = new javafx.scene.layout.FlowPane(8,8,back,rename,changeBanner);
        this.packTools=topRow;
        topRow.setAlignment(Pos.CENTER_LEFT);

        // --- hero: banner art + scrim + name/chips + Launch ----------------
        // Fallback art layer: an ImageView paints nothing without an image,
        // so the pack gradient lives on its own region underneath.
        Region heroBg = new Region();
        heroBg.getStyleClass().add("pack-banner");

        this.banner.setFitHeight(148);
        this.banner.setManaged(false);
        this.banner.setPreserveRatio(false);
        this.banner.setSmooth(true);
        // Never negative: the view starts hidden (width 0) before its pack
        // is opened, and ImageView must not receive a negative fit width.
        this.banner.fitWidthProperty().bind(
                javafx.beans.binding.Bindings.max(0, widthProperty().subtract(28)));

        this.bannerTitle.getStyleClass().add("hero-title");
        this.bannerTitle.setWrapText(true);
        this.bannerTitle.setMinWidth(0);
        this.bannerTitle.setMaxWidth(Double.MAX_VALUE);
        this.chips.setAlignment(Pos.CENTER_LEFT);



        Button launch = Lang.button("modpacks.launch");
        launch.getStyleClass().addAll("launch-button", "hero-launch");
        launch.setGraphic(UiIcon.of("play",18));
        launch.setOnAction(e -> this.launches.launch(this.modpack, this.console));
        launch.setMinWidth(Region.USE_PREF_SIZE);
        HBox identity=new HBox(14,this.bannerTitle,launch);identity.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(this.bannerTitle,Priority.ALWAYS);
        VBox heroText=new VBox(12,identity,this.chips);heroText.setAlignment(Pos.CENTER_LEFT);

        Region scrim = new Region();
        scrim.getStyleClass().add("hero-scrim");
        scrim.setMouseTransparent(true);

        StackPane hero = new StackPane(heroBg, this.banner, scrim, heroText);
        hero.getStyleClass().add("pack-hero");
        hero.setMinHeight(148);
        hero.setMaxHeight(Region.USE_PREF_SIZE);
        this.banner.fitHeightProperty().bind(hero.heightProperty());
        this.banner.fitWidthProperty().unbind();
        this.banner.fitWidthProperty().bind(hero.widthProperty());
        var heroClip=new javafx.scene.shape.Rectangle();heroClip.widthProperty().bind(hero.widthProperty());heroClip.heightProperty().bind(hero.heightProperty());heroClip.setArcWidth(36);heroClip.setArcHeight(36);hero.setClip(heroClip);
        StackPane.setAlignment(heroText, Pos.BOTTOM_LEFT);
        StackPane.setMargin(heroText, new Insets(12, 14, 12, 16));


        // --- toolbar: filter + count + sort + add --------------------------
        Lang.bindPrompt(this.search, "mods.filter.prompt");
        this.search.getStyleClass().add("mod-search");
        this.search.setPrefWidth(230);
        this.search.setMaxWidth(330);
        HBox.setHgrow(this.search, Priority.ALWAYS);
        this.search.textProperty().addListener((obs, old, text) -> renderRows());
        // Esc clears the filter — no mouse trip to a clear button.
        this.search.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                this.search.clear();
            }
        });

        this.modCount.getStyleClass().add("installed-count");
        this.modCount.setMinWidth(Region.USE_PREF_SIZE);

        Label sortLabel = Lang.label("mods.sort");
        sortLabel.getStyleClass().add("installed-count");
        this.sortBox.getItems().setAll(SortMode.values());
        this.sortBox.setValue(SortMode.NAME_ASC);
        this.sortBox.setCellFactory(list -> new SortCell());
        this.sortBox.setButtonCell(new SortCell());
        this.sortBox.valueProperty().addListener((obs, old, mode) -> renderRows());

        Button addMods = new Button("+ " + Lang.tr("mods.add"));
        addMods.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(()->"+ "+Lang.tr("mods.add"),Lang.strings()));
        addMods.getStyleClass().addAll("install-button", "add-mods-button");
        addMods.setOnAction(e -> {
            if (this.modpack != null) {
                this.onBrowseMods.accept(this.modpack);
            }
        });

        Region toolSpring = new Region();
        HBox.setHgrow(toolSpring, Priority.ALWAYS);
        stateFilter.getItems().setAll(ModFilter.values());stateFilter.setValue(ModFilter.ALL);stateFilter.setId("mod-state-filter");
        stateFilter.setCellFactory(v->new FilterCell());stateFilter.setButtonCell(new FilterCell());stateFilter.valueProperty().addListener((o,a,b)->renderRows());
        Button updateAll=Lang.button("modops.updateAll");updateAll.setId("mod-update-all");updateAll.setGraphic(UiIcon.of("download",16));
        updateAll.getStyleClass().add("action-button");updateAll.disableProperty().bind(operationsBusy);
        updateAll.setOnAction(e->{if(modpack!=null&&updateAllAction!=null)updateAllAction.accept(modpack);});
        javafx.scene.layout.FlowPane toolbar = new javafx.scene.layout.FlowPane(10,8,this.search,this.modCount,stateFilter,sortLabel,this.sortBox,addMods,updateAll);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(2, 0, 2, 0));
        Lang.bind(selectShown,"modselect.shown");selectShown.setId("mod-select-shown");selectShown.getStyleClass().add("mod-multi-select");
        selectShown.setAllowIndeterminate(false);
        selectShown.setOnAction(e->{boolean checked=selectShown.isSelected();
            editSelection(()->{for(ModRow row:modList.getItems())if(row.editable()){if(checked)selectedKeys.add(key(row));else selectedKeys.remove(key(row));}});
        });
        selectionCount.setId("mod-selection-count");selectionCount.getStyleClass().add("installed-count");
        enableSelected.setId("mod-enable-selected");disableSelected.setId("mod-disable-selected");clearSelection.setId("mod-clear-selection");
        enableSelected.setGraphic(UiIcon.of("check",15));disableSelected.setGraphic(UiIcon.of("moon",15));
        for(Button button:List.of(enableSelected,disableSelected,clearSelection))button.getStyleClass().add("action-button");
        enableSelected.setOnAction(e->applySelection(true));disableSelected.setOnAction(e->applySelection(false));
        clearSelection.setOnAction(e->editSelection(selectedKeys::clear));
        javafx.scene.layout.FlowPane selectionBar=new javafx.scene.layout.FlowPane(8,8,selectShown,selectionCount,enableSelected,disableSelected,clearSelection);
        selectionBar.getStyleClass().add("mod-selection-bar");selectionBar.setAlignment(Pos.CENTER_LEFT);
        selectedKeys.addListener((javafx.collections.SetChangeListener<String>)change->{if(!changingSelection)updateSelectionBar();});
        operationsBusy.addListener((o,a,b)->updateSelectionBar());

        // --- installed mods list -------------------------------------------
        // A ListView only materializes cells for the visible viewport, so a
        // pack with hundreds of mods builds a handful of rows, not all of them.
        this.modList.getStyleClass().add("installed-mod-list");
        this.modList.setFocusTraversable(false);
        this.modList.setCellFactory(list -> new ModRowCell());
        this.modList.setFixedCellSize(90);
        VBox.setVgrow(this.modList, Priority.ALWAYS);

        var emptyIcon = UiIcon.of("mods",44);
        emptyIcon.getStyleClass().add("empty-icon");
        Label emptyHint = new Label();
        Lang.bind(emptyHint, "mods.none");
        emptyHint.getStyleClass().add("empty-hint");
        emptyHint.setWrapText(true);
        Button browse = Lang.button("mods.browse");
        browse.getStyleClass().add("install-button");
        browse.setOnAction(e -> {
            if (this.modpack != null) {
                this.onBrowseMods.accept(this.modpack);
            }
        });
        this.emptyState.getChildren().setAll(emptyIcon, emptyHint, browse);
        this.emptyState.setAlignment(Pos.CENTER);
        this.emptyState.setPadding(new Insets(48));

        StackPane listHost = new StackPane(this.modList, this.emptyState);
        listHost.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(listHost, Priority.ALWAYS);

        // Compact header: the hero is a strip, not a billboard, so the
        // installed-mod list is the first thing that reads on the page.
        VBox header = new VBox(10, topRow, hero, shortcuts, toolbar,selectionBar);
        setTop(header);
        setCenter(listHost);
        BorderPane.setMargin(listHost, new Insets(8, 0, 0, 0));
        Lang.languageProperty().addListener((obs,old,value)->{if(this.modpack!=null){rebuildChips();renderRows();this.sortBox.setButtonCell(new SortCell());stateFilter.setButtonCell(new FilterCell());stateFilter.setCellFactory(v->new FilterCell());}});
    }

    public Modpack currentPack(){return this.modpack;}

    /** Binds the view to {@code modpack} and refreshes every section. */
    public void refresh(Modpack modpack) {
        if(this.modpack!=null){
            var bar=verticalBar();
            states.put(this.modpack.name,new ViewState(search.getText(),sortBox.getValue(),bar==null?savedScroll:bar.getValue()));
        }
        if(this.modpack!=modpack){editSelection(selectedKeys::clear);renderedModStates.clear();}
        this.modpack = modpack;
        shortcuts.getChildren().clear();
        if(shortcutsFactory!=null)shortcuts.getChildren().add(shortcutsFactory.apply(modpack));
        if(management!=null)packTools.getChildren().remove(management);
        if(managementFactory!=null){management=managementFactory.apply(modpack);packTools.getChildren().add(management);}
        ViewState state=states.getOrDefault(modpack.name,new ViewState("",SortMode.NAME_ASC,0));
        search.setText(state.query());sortBox.setValue(state.sort());savedScroll=state.scroll();
        this.bannerTitle.setText(modpack.name);
        rebuildChips();
        loadBanner();
        syncMods();
    }

    private void rebuildChips() {
        String last=modpack.lastPlayed<=0?Lang.tr("modpacks.never"):java.time.format.DateTimeFormatter
            .ofLocalizedDateTime(java.time.format.FormatStyle.MEDIUM,java.time.format.FormatStyle.SHORT)
            .withLocale(java.util.Locale.forLanguageTag(Lang.language().code))
            .withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(modpack.lastPlayed));
        this.chips.getChildren().setAll(
            chip("Minecraft "+modpack.mcVersion,"modpacks"),
            LoaderBadge.of(modpack.loader),
            chip(Lang.tr("mods.count",modpack.mods.size()),"mods"),
            chip(Lang.tr("modpacks.playtime",formatPlaytime(modpack.playtimeMs())),"clock"),
            chip(Lang.tr("modpacks.lastPlayed",last),"restore"));
    }
    private static Label chip(String text,String icon) {
        Label label=new Label(text,UiIcon.of(icon,13));
        label.getStyleClass().add("stat-chip");label.setGraphicTextGap(5);
        Hints.set(label, new javafx.scene.control.Tooltip(text));
        return label;
    }

    private void loadBanner() {
        String path=modpack.bannerPath==null?"":modpack.bannerPath.trim();
        if(path.isEmpty()){banner.setImage(null);return;}
        Modpack selected=modpack;
        try{LocalArtwork.load(java.nio.file.Path.of(path)).thenAccept(image->Platform.runLater(()->{
            if(modpack==selected&&path.equals(selected.bannerPath))banner.setImage(image);
        }));}catch(RuntimeException invalid){banner.setImage(null);}
    }

    /**
     * Re-reads the pack directory and rebuilds the rows on a worker thread:
     * listing the folder, stat-ing every jar and reading each
     * {@code fabric.mod.json} would otherwise hitch the FX thread on big
     * packs. Only the finished row list is handed back to the UI.
     */
    private void syncMods() {
        final Modpack pack = this.modpack;
        if (pack == null) {
            return;
        }
        final int seq = ++this.scanSeq;
        if(scanTask!=null){
            scanTask.cancel(true);
            if(scanTask instanceof Runnable task&&Skins.pool() instanceof java.util.concurrent.ThreadPoolExecutor pool)
                pool.remove(task);
        }
        this.scanning = true;
        this.rows = List.of();
        renderRows();
        this.modCount.setText(Lang.tr("common.loading"));

        scanTask=Skins.pool().submit(() -> {
            // Sync the registry with the directory (records manual drops' dates).
            try {
                this.modpacks.refreshMods(pack);
            } catch (Exception e) {
                // Directory listing is best-effort; the registry list still shows.
            }
            List<dev.freebuff.launcher.modrinth.PackMods.Entry> entries;
            try{entries=new dev.freebuff.launcher.modrinth.PackMods(this.modpacks).list(pack);}catch(java.io.IOException failure){entries=List.of();}
            List<Path> jars=entries.stream().map(dev.freebuff.launcher.modrinth.PackMods.Entry::path).toList();
            // Runs on this worker thread, so names are cached before the rows
            // are built and the render needs no further disk reads.
            ModIcons.prefetch(jars);
            if(Thread.currentThread().isInterrupted())return;

            List<ModRow> built = new ArrayList<>(entries.size());
            for (int i = 0; i < entries.size(); i++) {
                if(Thread.currentThread().isInterrupted())return;
                String name = entries.get(i).filename();
                Path path = jars.get(i);
                long size = -1;
                try {
                    size = Files.size(path);
                } catch (Exception ignored) {
                    // size unknown → sorts last by size
                }
                var metadata=ModIcons.cachedInfo(path);
                built.add(new ModRow(name, path,
                        ModIcons.displayName(path).toLowerCase(Locale.ROOT),
                        this.modpacks.installedAt(pack, name), size,entries.get(i).enabled(),
                        !(metadata!=null&&dev.freebuff.launcher.game.CenturiaFeaturesInstaller.isFeatureRuntime(metadata.id(),metadata.name()))));
            }

            Platform.runLater(() -> {
                if (seq != this.scanSeq || this.modpack != pack) {
                    return; // a newer pack/refresh owns the list now
                }
                this.scanning = false;
                this.rows = built;
                editSelection(()->selectedKeys.retainAll(built.stream().map(ModpackDetailView::key).collect(java.util.stream.Collectors.toSet())));
                rebuildChips(); // the scan may have changed the mod count
                renderRows();
                Platform.runLater(()->{var bar=verticalBar();if(bar!=null)bar.setValue(savedScroll);});
            });
        });
    }

    /** Applies the live filter + sort. Pure in-memory, safe per keystroke. */
    private void renderRows() {
        if (this.modpack == null) {
            return;
        }
        String query = this.search.getText() == null ? ""
                : this.search.getText().trim().toLowerCase(Locale.ROOT);
        List<ModRow> visible = new ArrayList<>();
        for (ModRow row : this.rows) {
            boolean matches=stateFilter.getValue()==ModFilter.ALL||(stateFilter.getValue()==ModFilter.ENABLED)==row.enabled();
            if (matches&&(query.isEmpty() || row.titleKey().contains(query)
                    || row.jar().toLowerCase(Locale.ROOT).contains(query))) {
                visible.add(row);
            }
        }
        visible.sort(comparator());

        this.modList.getItems().setAll(visible);
        updateSelectionBar();

        // A scan in flight must not claim the pack has no mods.
        boolean empty = this.rows.isEmpty() && !this.scanning;
        this.emptyState.setVisible(empty);
        this.emptyState.setManaged(empty);
        this.modList.setVisible(!empty);
        this.modList.setManaged(!empty);

        if (query.isEmpty()&&stateFilter.getValue()==ModFilter.ALL) {
            long enabled=this.rows.stream().filter(ModRow::enabled).count();
            this.modCount.setText(Lang.tr("modops.count",enabled,this.rows.size()-enabled));
        } else {
            this.modCount.setText(visible.size() + " / " + this.rows.size());
        }
    }

    private static String key(ModRow row){return (row.enabled()?"mods/":"disabled_mods/")+row.jar();}
    private void applySelection(boolean enabled){
        if(modpack==null||bulkStateAction==null||operationsBusy.get()||selectedKeys.isEmpty())return;
        Modpack target=modpack;var snapshot=java.util.Set.copyOf(selectedKeys);
        bulkStateAction.apply(target,snapshot,enabled,result->{if(modpack==target)editSelection(()->{selectedKeys.clear();selectedKeys.addAll(result);});});
    }
    private void editSelection(Runnable change){changingSelection=true;try{change.run();}finally{changingSelection=false;updateSelectionBar();}}
    private void updateSelectionBar(){
        long visible=modList.getItems().stream().filter(ModRow::editable).count();
        long chosen=modList.getItems().stream().filter(ModRow::editable).filter(r->selectedKeys.contains(key(r))).count();
        selectShown.setSelected(visible>0&&chosen==visible);selectShown.setIndeterminate(chosen>0&&chosen<visible);
        selectShown.setDisable(operationsBusy.get()||scanning||visible==0);
        selectionCount.setText(Lang.tr("modselect.count",selectedKeys.size()));
        boolean selected=!selectedKeys.isEmpty();
        for(javafx.scene.Node node:List.of(selectionCount,enableSelected,disableSelected,clearSelection)){node.setVisible(selected);node.setManaged(selected);}
        enableSelected.setDisable(operationsBusy.get()||rows.stream().noneMatch(r->selectedKeys.contains(key(r))&&!r.enabled()));
        disableSelected.setDisable(operationsBusy.get()||rows.stream().noneMatch(r->selectedKeys.contains(key(r))&&r.enabled()));
        clearSelection.setDisable(operationsBusy.get());
    }

    private Comparator<ModRow> comparator() {
        SortMode mode = this.sortBox.getValue() == null ? SortMode.NAME_ASC : this.sortBox.getValue();
        return switch (mode) {
            case NAME_DESC -> Comparator.comparing(ModRow::titleKey).reversed();
            case DATE_ADDED -> Comparator.comparingLong(ModRow::installedAt).reversed();
            case FILE_SIZE -> Comparator.comparingLong(ModRow::size).reversed();
            case NAME_ASC -> Comparator.comparing(ModRow::titleKey);
        };
    }
    private javafx.scene.control.ScrollBar verticalBar(){
        return modList.lookupAll(".scroll-bar").stream().filter(n->n instanceof javafx.scene.control.ScrollBar b&&b.getOrientation()==javafx.geometry.Orientation.VERTICAL)
                .map(n->(javafx.scene.control.ScrollBar)n).findFirst().orElse(null);
    }

    private void pickBanner() {
        javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
        chooser.setTitle(Lang.tr("modpacks.banner.change"));
        chooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter(
                "Image (*.png, *.jpg)", "*.png", "*.jpg", "*.jpeg"));
        File file = chooser.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        if (file == null) {
            return;
        }
        this.modpacks.setBanner(this.modpack, file.getAbsolutePath());
        loadBanner();
    }

    /** Formats a duration as "1d 2h 5m" (or "0m" when nothing recorded). */
    static String formatPlaytime(long millis) {
        if (millis <= 0) {
            return "0m";
        }
        Duration duration = Duration.ofMillis(millis);
        long days = duration.toDays();
        long hours = duration.minusDays(days).toHours();
        long minutes = duration.minusDays(days).minusHours(hours).toMinutes();
        if (days > 0) {
            return String.format(Locale.ROOT, "%dd %dh %dm", days, hours, minutes);
        }
        if (hours > 0) {
            return String.format(Locale.ROOT, "%dh %dm", hours, minutes);
        }
        return String.format(Locale.ROOT, "%dm", minutes);
    }

    /**
     * Builds one installed-mod row for a visible cell. The ListView recycles
     * cells while scrolling, so only the rows in view are ever constructed.
     */
    private final class ModRowCell extends ListCell<ModRow> {
        private final javafx.scene.control.CheckBox selector=new javafx.scene.control.CheckBox();
        private final javafx.beans.property.BooleanProperty editable=new javafx.beans.property.SimpleBooleanProperty();
        ModRowCell(){
            selector.getStyleClass().addAll("mod-multi-select","mod-row-selector");
            selector.disableProperty().bind(operationsBusy.or(editable.not()));
            selector.setOnAction(e->{ModRow row=getItem();if(row!=null&&row.editable()){
                if(selector.isSelected())selectedKeys.add(key(row));else selectedKeys.remove(key(row));
            }});
            selectedKeys.addListener((javafx.collections.SetChangeListener<String>)change->{ModRow row=getItem();String changed=change.wasAdded()?change.getElementAdded():change.getElementRemoved();if(row!=null&&key(row).equals(changed))syncSelection();});
        }
        private void syncSelection(){
            ModRow row=getItem();boolean selected=row!=null&&selectedKeys.contains(key(row));selector.setSelected(selected);
            if(getGraphic()!=null){getGraphic().getStyleClass().remove("mod-row-selected");if(selected)getGraphic().getStyleClass().add("mod-row-selected");}
        }
        @Override
        protected void updateItem(ModRow row, boolean empty) {
            super.updateItem(row, empty);
            if (empty || row == null || ModpackDetailView.this.modpack == null) {
                editable.set(false);setGraphic(null);
                return;
            }
            editable.set(row.editable());
            selector.setAccessibleText(Lang.tr("modselect.select",ModIcons.displayName(row.path())));
            Hints.set(selector, new javafx.scene.control.Tooltip(Lang.tr(row.editable()?"modselect.select":"modops.clientRuntime",ModIcons.displayName(row.path()))));
            Modpack pack = ModpackDetailView.this.modpack;
            InstalledModRow graphic=new InstalledModRow(pack, row.jar(), row.path(), row.size(),
                    row.installedAt(),row.enabled(),operationsBusy,
                    ()->{if(toggleAction!=null)toggleAction.accept(pack,(row.enabled()?"mods/":"disabled_mods/")+row.jar());},
                    ()->{if(updateAction!=null)updateAction.accept(pack,(row.enabled()?"mods/":"disabled_mods/")+row.jar());},
                    () -> ModpackDetailView.this.uninstall.accept(pack,(row.enabled()?"mods/":"disabled_mods/")+row.jar()));
            Boolean previous=renderedModStates.put(row.jar().toLowerCase(Locale.ROOT),row.enabled());
            graphic.selection(selector);setGraphic(graphic);if(previous!=null)graphic.animateStateFrom(previous);syncSelection();
            graphic.setOnMouseClicked(e->{
                if(e.getButton()!=javafx.scene.input.MouseButton.PRIMARY)return;
                javafx.scene.Node node=e.getTarget() instanceof javafx.scene.Node n?n:null;
                for(;node!=null&&node!=graphic;node=node.getParent())if(node instanceof javafx.scene.control.ButtonBase)return;
                if(row.editable()&&!operationsBusy.get())selector.fire();
            });
        }

        // A ListCell lays its graphic out at its preferred width; the cards
        // should span the list, so stretch the row to the cell's content box.
        @Override
        protected void layoutChildren() {
            super.layoutChildren();
            if (getGraphic() instanceof Region row) {
                Insets pad = getPadding();
                double w = Math.max(0, getWidth() - pad.getLeft() - pad.getRight());
                double h = Math.max(0, getHeight() - pad.getTop() - pad.getBottom());
                row.resizeRelocate(pad.getLeft(), pad.getTop(), w, h);
            }
        }
    }

    private static final class FilterCell extends ListCell<ModFilter>{
        @Override protected void updateItem(ModFilter filter,boolean empty){super.updateItem(filter,empty);setText(empty||filter==null?null:Lang.tr(switch(filter){case ALL->"modops.all";case ENABLED->"modops.enabled";case DISABLED->"modops.disabled";}));}
    }

    /** Dropdown cell showing the localized sort-mode name. */
    private static final class SortCell extends ListCell<SortMode> {
        @Override
        protected void updateItem(SortMode mode, boolean empty) {
            super.updateItem(mode, empty);
            setText(empty || mode == null ? null : Lang.tr(mode.key()));
        }
    }
}
