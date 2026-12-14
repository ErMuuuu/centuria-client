package dev.freebuff.launcher.ui;

import com.google.gson.JsonObject;
import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.features.FeatureCatalog;
import dev.freebuff.launcher.features.FeatureCatalog.FeatureDef;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import dev.freebuff.launcher.modrinth.ModrinthInstaller;
import dev.freebuff.launcher.modrinth.ModrinthModels;
import dev.freebuff.launcher.modrinth.ModrinthService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * "Features" tab — Lunar Client / Feather Client style quality-of-life
 * toggles (freelook, zoom, toggle-sprint, …) applied per modpack.
 *
 * <p>Toggle-on resolves the feature's Modrinth project for the pack's
 * Minecraft version + Fabric and installs it (with dependencies) via the
 * shared {@link ModrinthInstaller}. Toggle-off moves the jar into the
 * pack's {@code disabled_mods/} directory — nothing is ever deleted — so a
 * later toggle-on is instant and offline.</p>
 */
public final class FeaturesView extends VBox {

    private final javafx.scene.control.TextField search=new javafx.scene.control.TextField();
    private final Label summary=new Label();
    private final VBox emptyState=new VBox(12);
    private final Label emptyTitle=new Label(),emptyHelp=new Label();
    private final Button emptyAction=new Button();
    private final java.util.Map<String,VBox> featureCards=new java.util.LinkedHashMap<>();
    private String filter="all";
    private javafx.scene.control.ToggleGroup filters=new javafx.scene.control.ToggleGroup();
    private Runnable managePacks;
    private static final class FeatureSwitch extends javafx.scene.layout.StackPane {
        private final javafx.scene.shape.Circle thumb=new javafx.scene.shape.Circle(7);
        FeatureSwitch(){getStyleClass().add("feature-switch");setMinSize(36,22);setPrefSize(36,22);setMaxSize(36,22);thumb.getStyleClass().add("feature-switch-thumb");getChildren().add(thumb);setMouseTransparent(true);}
        void state(boolean on){thumb.setTranslateX(on?7:-7);getStyleClass().removeAll("switch-on","switch-off");getStyleClass().add(on?"switch-on":"switch-off");}
    }
    private static final String DISABLED_DIR = "disabled_mods";

    private final LauncherApp app;
    private final LauncherPaths paths;
    private final ModpackManager modpacks;
    private final ModrinthInstaller installer;

    private final ComboBox<String> packPicker = new ComboBox<>();
    private final VBox cardList = new VBox(10);
    private final Label status = new Label();
    private javafx.scene.control.ScrollPane scroller;
    private boolean syncing;
    private final ModrinthService modrinth;
    private final java.util.Map<String,Button> toggleButtons=new java.util.HashMap<>();
    private java.util.Map<String,Boolean> enabledValues=java.util.Map.of();
    private Modpack renderedPack;private String renderedVersion;
    private int snapshotSeq;private boolean snapshotQueued;
    private final java.util.Set<Modpack> toggling=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());


    public FeaturesView(LauncherApp app, LauncherPaths paths, ModpackManager modpacks,
                        dev.freebuff.launcher.modrinth.ModrinthService modrinth) {
        this(app,paths,modpacks,modrinth,null);
    }
    public FeaturesView(LauncherApp app,LauncherPaths paths,ModpackManager modpacks,ModrinthService modrinth,Runnable managePacks){
        this.managePacks=managePacks;
        this.app = app;
        this.modrinth=modrinth;
        this.paths = paths;
        this.modpacks = modpacks;
        this.installer = new ModrinthInstaller(modrinth, paths, modpacks);

        getStyleClass().addAll("view","features-page");
        setSpacing(18);
        setPadding(new Insets(24));

        // --- header ----------------------------------------------------------
        Label title = new Label();
        title.getStyleClass().add("view-title");
        Lang.bind(title, "features.title");

        this.packPicker.getStyleClass().add("combo-box");
        this.packPicker.setPrefWidth(220);this.packPicker.setMinWidth(150);this.packPicker.setMaxWidth(250);
        this.packPicker.promptTextProperty().bind(Lang.bindingText("features.pickPack"));
        this.packPicker.valueProperty().addListener((obs, oldV, newV) -> {if(syncing)return;if(newV!=null)this.modpacks.select(this.modpacks.byName(newV));rebuildCards();});
        this.modpacks.modpacks().addListener((javafx.collections.ListChangeListener<Modpack>) c ->
                syncPackOptions());

        Label pickLabel = new Label();
        Lang.bind(pickLabel, "features.pickPack");
        pickLabel.getStyleClass().add("empty-hint");

        Label intro=Lang.label("featui.intro");intro.setWrapText(true);intro.getStyleClass().add("empty-hint");
        VBox heading=new VBox(6,title,intro);heading.setMinWidth(0);HBox.setHgrow(heading,Priority.ALWAYS);
        VBox target=new VBox(6,pickLabel,packPicker);target.getStyleClass().add("features-target");target.setMinWidth(0);
        HBox header=new HBox(20,heading,target);header.setAlignment(Pos.CENTER_LEFT);
        search.setId("feature-search");search.setMinWidth(0);Lang.bindPrompt(search,"featui.search");
        search.textProperty().addListener((obs,old,value)->{applyFilters();if(scroller!=null)scroller.setVvalue(0);});search.setOnKeyPressed(e->{if(e.getCode()==javafx.scene.input.KeyCode.ESCAPE){search.clear();e.consume();}});
        javafx.scene.layout.FlowPane filterBar=new javafx.scene.layout.FlowPane(8,8);
        for(String key:List.of("all","enabled","camera","movement","visual")){
            var button=new javafx.scene.control.ToggleButton();Lang.bind(button,"featui."+key);button.setId("feature-filter-"+key);button.setUserData(key);button.setToggleGroup(filters);button.getStyleClass().add("feature-filter");filterBar.getChildren().add(button);
        }
        filters.selectedToggleProperty().addListener((obs,old,value)->{if(value==null){filters.selectToggle(old);return;}filter=value.getUserData().toString();applyFilters();if(scroller!=null)scroller.setVvalue(0);});filters.selectToggle(filters.getToggles().getFirst());
        summary.getStyleClass().add("feature-summary");summary.setWrapText(true);

        this.status.getStyleClass().add("empty-hint");this.status.setWrapText(true);

        this.cardList.setFillWidth(true);
        this.cardList.setPadding(new Insets(4, 8, 16, 0));
        javafx.scene.control.ScrollPane scroller = new javafx.scene.control.ScrollPane(this.cardList);
        this.scroller=scroller;
        scroller.setFitToWidth(true);
        scroller.setMinHeight(0);
        scroller.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);
        scroller.setVbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroller.getStyleClass().add("card-scroller");
        SmoothScroll.install(scroller);
        VBox.setVgrow(scroller, Priority.ALWAYS);
        emptyTitle.getStyleClass().add("section-title");emptyTitle.setWrapText(true);emptyHelp.getStyleClass().add("empty-hint");emptyHelp.setWrapText(true);emptyHelp.setMaxWidth(400);emptyAction.getStyleClass().add("action-button");
        emptyAction.setOnAction(e->{if(selectedPack()==null){if(managePacks!=null)managePacks.run();}else{search.clear();filters.selectToggle(filters.getToggles().getFirst());}});
        emptyState.setAlignment(Pos.CENTER);emptyState.getStyleClass().add("features-empty");emptyState.getChildren().setAll(UiIcon.of("features",40),emptyTitle,emptyHelp,emptyAction);emptyState.setVisible(false);emptyState.managedProperty().bind(emptyState.visibleProperty());
        var content=new javafx.scene.layout.StackPane(scroller,emptyState);content.setMinSize(0,0);VBox.setVgrow(content,Priority.ALWAYS);
        getChildren().addAll(header,search,filterBar,summary,this.status,content);
        this.status.managedProperty().bind(this.status.textProperty().isNotEmpty());
        this.status.visibleProperty().bind(this.status.managedProperty());
        syncPackOptions();
        rebuildCards();
        Lang.languageProperty().addListener((obs,old,value)->{Modpack pack=selectedPack();if(pack!=null)for(FeatureDef def:FeatureCatalog.FEATURES){Button button=toggleButtons.get(def.id());if(button!=null)refreshToggle(button,def,pack);}applyFilters();});
    }

    /** Keeps the picker in sync with created/removed modpacks. */
    private void syncPackOptions() {
        syncing=true;
        String selected = this.packPicker.getValue();
        this.packPicker.getItems().setAll(
                this.modpacks.modpacks().stream().map(p -> p.name).toList());
        if (selected != null && this.packPicker.getItems().contains(selected)) {
            this.packPicker.setValue(selected);
        } else if (!this.packPicker.getItems().isEmpty()) {
            Modpack saved=this.modpacks.preferred();
            this.packPicker.setValue(saved==null?this.packPicker.getItems().get(0):saved.name);
        } else { this.packPicker.setValue(null); }
        syncing=false;
        rebuildCards();
    }
    public void onShown(){syncPackOptions();Modpack saved=modpacks.preferred();if(saved!=null&&saved.preferred)packPicker.setValue(saved.name);}

    /** Re-renders the feature cards against the selected pack's state. */
    private void rebuildCards() {
        snapshotSeq++;
        if(snapshotQueued)return;snapshotQueued=true;
        Platform.runLater(()->{
            snapshotQueued=false;int seq=snapshotSeq;Modpack pack=selectedPack();
            if(pack==null){cardList.getChildren().clear();featureCards.clear();toggleButtons.clear();renderedPack=null;enabledValues=java.util.Map.of();status.setText("");applyFilters();return;}
            Path folder=modpackDir(pack),mods=modsDir(pack);String version=pack.mcVersion;
            java.util.Map<String,String> jars=new java.util.HashMap<>();
            for(FeatureDef def:FeatureCatalog.FEATURES){String jar=pack.featureJars.get(def.id());if(jar!=null)jars.put(def.id(),jar);}
            app.workers().submit(()->{
                var flags=dev.freebuff.launcher.game.CenturiaFeaturesConfig.readAll(folder);
                var existing=jarNames(mods);
                java.util.Map<String,Boolean> states=new java.util.HashMap<>();
                for(FeatureDef def:FeatureCatalog.FEATURES){
                    String jar=jars.get(def.id());
                    states.put(def.id(),def.builtin()?flags.getOrDefault(builtinKey(def.id()),false):dev.freebuff.launcher.modrinth.PackMods.safeJarName(jar)&&existing.contains(jar.toLowerCase(java.util.Locale.ROOT)));
                }
                Platform.runLater(()->{if(seq==snapshotSeq&&selectedPack()==pack&&java.util.Objects.equals(version,pack.mcVersion))applySnapshot(pack,version,java.util.Map.copyOf(states));});
            });
        });
    }
    private void applySnapshot(Modpack pack,String version,java.util.Map<String,Boolean> states){
        double position=scroller.getVvalue();boolean structure=renderedPack!=pack||!java.util.Objects.equals(renderedVersion,version);
        enabledValues=states;renderedPack=pack;renderedVersion=version;
        status.getStyleClass().remove("feature-status-error");
        status.setText(dev.freebuff.launcher.game.CenturiaFeaturesInstaller.supportsInGameFeatures(version)
                ?"":Lang.tr("ux.limitedFeatures",version));
        if(structure){
            cardList.getChildren().clear();featureCards.clear();toggleButtons.clear();
            for(FeatureDef def:FeatureCatalog.FEATURES){VBox card=buildCard(def,pack);featureCards.put(def.id(),card);cardList.getChildren().add(card);}
            Platform.runLater(()->scroller.setVvalue(position));
        }else for(FeatureDef def:FeatureCatalog.FEATURES){
            Button button=toggleButtons.get(def.id());if(button!=null)refreshToggle(button,def,pack);
        }
        applyFilters();
    }

    private static String normalized(String text){return java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(java.util.Locale.ROOT).replace('ı','i');}
    private static String category(String id){return switch(id){case "freelook","zoom","nohurtcam"->"camera";case "togglesprint","togglesneak"->"movement";default->"visual";};}
    private void applyFilters(){
        if(summary==null)return;
        Modpack pack=selectedPack();String query=normalized(search.getText()==null?"":search.getText().trim());int shown=0;
        for(FeatureDef def:FeatureCatalog.FEATURES){VBox card=featureCards.get(def.id());if(card==null)continue;boolean on=enabledValues.getOrDefault(def.id(),false);
            boolean matches=(filter.equals("all")||filter.equals("enabled")&&on||filter.equals(category(def.id())))&&(query.isBlank()||normalized(Lang.tr(def.titleKey())+" "+Lang.tr(def.descKey())+" "+def.id()).contains(query));
            card.setVisible(matches);card.setManaged(matches);card.getStyleClass().remove("feature-active-card");if(on)card.getStyleClass().add("feature-active-card");if(matches)shown++;
        }
        long enabled=enabledValues.values().stream().filter(Boolean.TRUE::equals).count();summary.setText(pack==null?"":Lang.tr("featui.summary",enabled,FeatureCatalog.FEATURES.size(),shown));
        boolean noPack=pack==null;emptyState.setVisible(noPack||!featureCards.isEmpty()&&shown==0);
        emptyTitle.setText(Lang.tr(noPack?"featui.noPack":"featui.empty"));emptyHelp.setText(Lang.tr(noPack?"features.noPack":"featui.emptyHelp"));Lang.bind(emptyAction,noPack?"modpacks.new":"featui.clear");emptyAction.setVisible(!noPack||managePacks!=null);emptyAction.setManaged(emptyAction.isVisible());
    }

    private Modpack selectedPack() {
        String name = this.packPicker.getValue();
        return name == null ? null : this.modpacks.byName(name);
    }

    /** One feature row: glyph + name + description + toggle button. */
    private VBox buildCard(FeatureDef def, Modpack pack) {
        Label name = new Label();
        Lang.bind(name, def.titleKey());
        name.getStyleClass().add("mod-card-title");

        Label desc = new Label();
        Lang.bind(desc, def.descKey());
        desc.getStyleClass().add("mod-card-desc");
        desc.setWrapText(true);
        desc.setMaxWidth(Double.MAX_VALUE);

        String supportKey=def.builtin()?(dev.freebuff.launcher.game.CenturiaFeaturesInstaller.supportsInGameFeatures(pack.mcVersion)?"ux.builtinSupported":"ux.builtinUnsupported"):"ux.externalFeature";
        Label support=Lang.label(def.builtin()?"featui.builtin":"featui.external");
        var detail=new javafx.scene.control.Tooltip();detail.textProperty().bind(Lang.bindingText(supportKey));Hints.set(support, detail);
        support.getStyleClass().add("support-note");support.setWrapText(true);
        VBox textBox = new VBox(3, name, desc,support);
        HBox.setHgrow(textBox, Priority.ALWAYS);
        textBox.setMinWidth(0);

        Button toggle = new Button();
        toggle.getStyleClass().addAll("action-button", "feature-toggle");
        toggle.setPrefWidth(116);toggle.setMinWidth(116);toggle.setGraphic(new FeatureSwitch());toggle.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);toggle.setGraphicTextGap(10);toggle.setId("feature-toggle-"+def.id());toggle.accessibleTextProperty().bind(javafx.beans.binding.Bindings.createStringBinding(()->Lang.tr(def.titleKey())+" — "+toggle.getText(),Lang.strings(),toggle.textProperty()));

        ProgressIndicator spinner = new ProgressIndicator();
        spinner.getStyleClass().add("feature-spinner");
        spinner.setVisible(false);
        spinner.managedProperty().bind(spinner.visibleProperty());
        spinner.setPrefSize(22, 22);

        String iconName=switch(def.id()){case "freelook"->"eye";case "zoom"->"zoom";case "togglesprint"->"run";case "togglesneak"->"crouch";case "fullbright"->"sun";case "nightvision"->"moon";case "nohurtcam"->"steady";case "dynamiclights"->"bulb";case "animations"->"play";case "skin3d"->"modpacks";default->"wave";};
        var icon=new javafx.scene.layout.StackPane(UiIcon.of(iconName,22));icon.getStyleClass().add("feature-symbol");icon.setMinSize(40,40);icon.setMaxSize(40,40);
        HBox row = new HBox(14, icon, textBox, spinner, toggle);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setFillHeight(false);

        VBox card = new VBox(row);
        card.getStyleClass().addAll("feature-card", "mod-card");card.setMinWidth(0);card.setId("feature-card-"+def.id());
        card.setPadding(new Insets(12, 16, 12, 16));

        toggleButtons.put(def.id(),toggle);
        refreshToggle(toggle, def, pack);
        if(def.builtin()&&!dev.freebuff.launcher.game.CenturiaFeaturesInstaller.supportsInGameFeatures(pack.mcVersion)) {
            toggle.setDisable(true);toggle.setText(Lang.tr("ux.unsupported"));
        }

        toggle.setOnAction(e -> runToggle(def, pack, toggle, spinner));
        return card;
    }

    /** Runs the install/disable on a worker; FX updates marshalled back. */
    private void runToggle(FeatureDef def, Modpack pack, Button toggle, ProgressIndicator spinner) {
        if(toggling.contains(pack))return;
        if(pack.busy||pack.operation.get()){status.setText(Lang.tr("ux.closeGame"));return;}
        toggling.add(pack);
        for(FeatureDef feature:FeatureCatalog.FEATURES){Button button=toggleButtons.get(feature.id());if(button!=null)refreshToggle(button,feature,pack);}
        boolean suggested = !enabledValues.getOrDefault(def.id(),false);
        toggle.setDisable(true);
        spinner.setVisible(true);
        this.status.getStyleClass().remove("feature-status-error");
        this.status.setText(Lang.tr(suggested ? "features.installing" : "features.disabling",
                Lang.tr(def.titleKey())));

        this.app.workers().submit(() -> {
            try {
                boolean enabling=!isEnabled(pack,def);
                if (enabling) {
                    enableFeature(def, pack);
                } else {
                    disableFeature(pack, def);
                }
                boolean actual=isEnabled(pack,def);
                Platform.runLater(() -> {
                    toggling.remove(pack);spinner.setVisible(false);
                    if(selectedPack()!=pack)return;
                    snapshotSeq++;
                    var values=new java.util.HashMap<>(enabledValues);values.put(def.id(),actual);enabledValues=java.util.Map.copyOf(values);
                    spinner.setVisible(false);
                    toggle.setDisable(false);
                    this.status.setText("");
                    for(FeatureDef feature:FeatureCatalog.FEATURES){Button button=toggleButtons.get(feature.id());if(button!=null)refreshToggle(button,feature,pack);}
                    applyFilters();
                });
            } catch (Exception e) {
                String detail = e.getMessage() != null ? e.getMessage() : "";
                String errorKey=e instanceof ModrinthInstaller.IncompatibleDependencyException||detail.startsWith("No ")?"ux.noCompatible":LaunchService.failureKey(e);
                Platform.runLater(() -> {
                    toggling.remove(pack);spinner.setVisible(false);
                    if(selectedPack()!=pack)return;
                    spinner.setVisible(false);
                    toggle.setDisable(false);
                    this.status.getStyleClass().add("feature-status-error");
                    this.status.setText(Lang.tr(errorKey,pack.mcVersion));
                    for(FeatureDef feature:FeatureCatalog.FEATURES){Button button=toggleButtons.get(feature.id());if(button!=null)refreshToggle(button,feature,pack);}
                });
            }
        });
    }

    /**
     * Enables a feature. Built-in ones (freelook/zoom/togglesprint/
     * togglesneak/fullbright/nightvision/nohurtcam) flip a flag in the
     * shared in-game config; Modrinth ones install (or re-enable from
     * {@code disabled_mods/}) their mod jar.
     */
    private void enableFeature(FeatureDef def, Modpack pack)
            throws IOException, InterruptedException {
        if (def.builtin()) {
            if (!dev.freebuff.launcher.game.CenturiaFeaturesInstaller.supportsInGameFeatures(pack.mcVersion)) {
                throw new IOException("Minecraft version is missing");
            }
            // Stage the bundled mod (idempotent) + flip the shared flag.
            if(!dev.freebuff.launcher.game.CenturiaFeaturesInstaller.ensureInstalled(this.paths, pack))throw new IOException("Shared features could not be prepared");
            dev.freebuff.launcher.game.CenturiaFeaturesConfig.write(
                    modpackDir(pack), builtinKey(def.id()), true);
            return;
        }
        String jar = pack.featureJars.get(def.id());
        if(jar!=null&&!dev.freebuff.launcher.modrinth.PackMods.safeJarName(jar))
            throw new IOException("Invalid feature mod filename");
        if (jar != null) {
            // Previously disabled (or partially uninstalled): instant,
            // offline re-enable from disabled_mods when possible; if the
            // jar vanished entirely, fall through to a fresh install.
            Path disabled = modpackDir(pack).resolve(DISABLED_DIR).resolve(jar);
            if (Files.exists(disabled)) {
                new dev.freebuff.launcher.modrinth.PackMods(this.modpacks).setEnabled(pack,
                        java.util.Set.of("disabled_mods/"+jar),true);
                this.modpacks.refreshMods(pack);
                return;
            }
        }
        // Fresh install: resolve the project id by slug (stable even when
        // search ranking shifts), then reuse the dependency-aware installer
        // so Fabric API etc. come along automatically.
        JsonObject project = this.modrinth.project(def.slug());
        String projectId=project.get("id").getAsString();
        var hit=new ModrinthModels.ModrinthHit(projectId,def.slug(),
                project.has("title")?project.get("title").getAsString():def.slug(),
                project.has("description")?project.get("description").getAsString():"",
                "mod","",0,java.util.List.of());
        Path mods = modsDir(pack);
        // Snapshot BEFORE: install() returns the LAST fetched file, which is
        // often a dependency (e.g. Fabric API) — never use it as the feature
        // jar or toggle-off would disable the dependency instead.
        var before = jarNames(mods);
        this.installer.install(hit, pack, null);
        String root = pickRootJar(mods, before, def.slug(), hit.slug());
        pack.featureJars.put(def.id(), root);
        this.modpacks.save();
    }

    /** Lowercase jar filenames currently in the mods directory. */
    private static java.util.Set<String> jarNames(Path modsDir) {
        java.util.Set<String> names = new java.util.HashSet<>();
        if (!Files.isSymbolicLink(modsDir)&&Files.isDirectory(modsDir)) {
            try (var stream = Files.list(modsDir)) {
                stream.filter(p->Files.isRegularFile(p,java.nio.file.LinkOption.NOFOLLOW_LINKS))
                        .map(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT))
                        .filter(n -> n.endsWith(".jar")).forEach(names::add);
            } catch (IOException e) {
                // Empty snapshot: the diff then reports every jar as new.
            }
        }
        return names;
    }

    /**
     * Picks the jar that belongs to the feature: prefers a NEW jar whose
     * name contains the slug (dash/underscore-insensitive), then any new
     * jar, then an existing jar containing the slug ("already installed"
     * case). Never returns null as long as any jar exists.
     */
    private static String pickRootJar(Path modsDir, java.util.Set<String> before,
                                      String... slugs) throws IOException {
        var now = jarNames(modsDir);
        var added = new java.util.ArrayList<>(now);
        added.removeAll(before);
        for (String slug : slugs) {
            String key = slug.toLowerCase().replace('_', '-');
            for (String name : added) {
                if (name.replace('_', '-').contains(key)) {
                    return name;
                }
            }
        }
        if (!added.isEmpty()) {
            return added.get(added.size() - 1);
        }
        for (String slug : slugs) {
            String key = slug.toLowerCase().replace('_', '-');
            for (String name : now) {
                if (name.replace('_', '-').contains(key)) {
                    return name;
                }
            }
        }
        if (now.isEmpty()) {
            throw new IOException("No jar found in mods after installing feature");
        }
        return now.iterator().next();
    }

    /**
     * Disables a feature. Built-in ones flip the shared config flag off;
     * Modrinth ones move the jar to {@code disabled_mods/} — never delete.
     */
    private void disableFeature(Modpack pack, FeatureDef def) throws IOException {
        if (def.builtin()) {
            dev.freebuff.launcher.game.CenturiaFeaturesConfig.write(
                    modpackDir(pack), builtinKey(def.id()), false);
            return;
        }
        String jar = pack.featureJars.get(def.id());
        if (jar == null) {
            return;
        }
        if(!dev.freebuff.launcher.modrinth.PackMods.safeJarName(jar))throw new IOException("Invalid feature mod filename");
        Path active = modsDir(pack).resolve(jar);
        if (Files.exists(active)) {
            new dev.freebuff.launcher.modrinth.PackMods(this.modpacks).setEnabled(pack,
                    java.util.Set.of("mods/"+jar),false);
        }
        this.modpacks.refreshMods(pack);
    }

    private boolean isEnabled(Modpack pack, FeatureDef def) {
        if (def.builtin()) {
            return dev.freebuff.launcher.game.CenturiaFeaturesConfig.read(
                    modpackDir(pack), builtinKey(def.id()));
        }
        String jar = pack.featureJars.get(def.id());
        return dev.freebuff.launcher.modrinth.PackMods.safeJarName(jar)
                &&!Files.isSymbolicLink(modsDir(pack))
                &&Files.isRegularFile(modsDir(pack).resolve(jar),java.nio.file.LinkOption.NOFOLLOW_LINKS);
    }

    /** Map catalog ids onto the mod's config key names. */
    private static String builtinKey(String id) {
        return switch (id) {
            case "togglesprint" -> "toggleSprint";
            case "togglesneak" -> "toggleSneak";
            default -> id;
        };
    }

    private void refreshToggle(Button toggle, FeatureDef def, Modpack pack) {
        toggle.setDisable(toggling.contains(pack)||(def.builtin()&&!dev.freebuff.launcher.game.CenturiaFeaturesInstaller.supportsInGameFeatures(pack.mcVersion)));
        boolean on = enabledValues.getOrDefault(def.id(),false);
        toggle.setText(Lang.tr(on ? "features.on" : "features.off"));
        toggle.getStyleClass().removeAll("feature-on", "feature-off");
        toggle.getStyleClass().add(on ? "feature-on" : "feature-off");((FeatureSwitch)toggle.getGraphic()).state(on);
    }

    private Path modsDir(Modpack pack) {
        return this.paths.modpackModsDir(pack.name);
    }

    private Path modpackDir(Modpack pack) {
        return this.paths.modpackDir(pack.name);
    }
}
