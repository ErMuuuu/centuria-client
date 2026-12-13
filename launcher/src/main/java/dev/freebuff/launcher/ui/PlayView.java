package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/** Game artwork, a direct launch control and the user's installed packs. */
public final class PlayView extends VBox {
    private final ModpackPicker picker;
    private final ModpackManager packs;
    private final LaunchService launches;
    private final Runnable managePacks;
    private final dev.freebuff.launcher.config.SettingsStore settings;
    private final ConsolePane console = new ConsolePane();
    private final Label title = new Label();
    private final Label edition=new Label();
    private final Label summary = new Label();
    private final Label status = new Label();
    private final Label modCount=new Label(),playtime=new Label(),libraryCount=new Label();
    private final Button addMods=new Button(),features=new Button();
    private final Button launch = new Button();
    private final StackPane artwork = new StackPane();
    private final javafx.scene.image.ImageView cover = new javafx.scene.image.ImageView();
    private final VBox library = new VBox();
    private final TitledPane logs = new TitledPane();
    private final Image defaultArtwork = new Image(getClass().getResource("/images/home/centuria-horizon.png").toExternalForm(),1600,800,true,true,true);
    private final Label setupVersion=new Label(),setupMods=new Label(),setupMemory=new Label();
    private final VBox setup=new VBox(18);

    public PlayView(ModpackManager packs, LaunchService launches, dev.freebuff.launcher.config.SettingsStore settings, StackPane overlayLayer,
                    Runnable goToMods, Runnable goToModpacks, Runnable goToFeatures,
                    Runnable goToAccount, Runnable goToSettings) {
        this.settings=settings;
        this.packs = packs;
        this.launches = launches;
        this.managePacks = goToModpacks;
        this.picker = new ModpackPicker(packs,true);
        getStyleClass().addAll("view", "play-home");

        Label heading = new Label();
        Lang.bind(heading, "homev2.heading");
        heading.getStyleClass().add("view-title");
        Button manage = new Button();
        Lang.bind(manage, "home.manage");
        manage.getStyleClass().addAll("action-button","play-manage");manage.setGraphic(UiIcon.of("modpacks",16));
        manage.setOnAction(event -> managePacks.run());
        Region spring = new Region(); HBox.setHgrow(spring, Priority.ALWAYS);
        Label intro=Lang.label("homev2.intro");intro.setWrapText(true);intro.getStyleClass().add("empty-hint");
        VBox headingBox=new VBox(6,heading,intro);headingBox.setMinWidth(0);
        HBox header = new HBox(12, headingBox, spring, manage);
        header.setAlignment(Pos.CENTER_LEFT);

        artwork.getStyleClass().add("game-artwork");
        artwork.setMinWidth(0);
        cover.getStyleClass().add("game-cover");
        cover.setManaged(false);
        cover.setSmooth(true);
        cover.fitWidthProperty().bind(artwork.widthProperty());
        cover.fitHeightProperty().bind(artwork.heightProperty());
        cover.viewportProperty().bind(javafx.beans.binding.Bindings.createObjectBinding(() -> {
            Image image = cover.getImage();
            if (image == null || artwork.getWidth() <= 0 || artwork.getHeight() <= 0) { return null; }
            double scale = Math.max(artwork.getWidth() / image.getWidth(), artwork.getHeight() / image.getHeight());
            double width = artwork.getWidth() / scale;
            double height = artwork.getHeight() / scale;
            return new javafx.geometry.Rectangle2D((image.getWidth() - width) / 2,
                    (image.getHeight() - height) / 2, width, height);
        }, cover.imageProperty(), artwork.widthProperty(), artwork.heightProperty()));
        artwork.setMinHeight(210);
        artwork.prefHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(()->Math.max(210,Math.min(280,artwork.getWidth()/3.8)),artwork.widthProperty()));
        artwork.setMaxHeight(280);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(artwork.widthProperty());
        clip.heightProperty().bind(artwork.heightProperty());
        clip.setArcWidth(0); clip.setArcHeight(0);
        artwork.setClip(clip);
        Region shade = new Region(); shade.getStyleClass().add("game-artwork-shade");
        
        edition.getStyleClass().add("game-edition");
        title.getStyleClass().add("game-title"); title.setWrapText(true);title.setMinHeight(0);title.setMaxHeight(90);
        summary.getStyleClass().add("game-summary"); summary.setWrapText(true);
        modCount.getStyleClass().add("play-hero-stat");modCount.setGraphic(UiIcon.of("mods",14));
        playtime.getStyleClass().add("play-hero-stat");playtime.setGraphic(UiIcon.of("clock",14));
        HBox statistics=new HBox(18,modCount,playtime);
        VBox description = new VBox(10, edition, title, summary,statistics);
        description.setPadding(new Insets(32));
        Region artworkSpring = new Region(); VBox.setVgrow(artworkSpring, Priority.ALWAYS);
        Label packLabel = new Label(); Lang.bind(packLabel, "play.modpack");
        packLabel.getStyleClass().add("launch-field-label");
        picker.comboBox().setPrefWidth(220);picker.comboBox().setMinWidth(150);
        picker.comboBox().setMaxWidth(300);
        packLabel.setLabelFor(picker.comboBox());
        VBox choice = new VBox(6, packLabel, picker.comboBox());choice.setMinWidth(150);choice.setMaxWidth(260);choice.visibleProperty().bind(picker.selectedPackProperty().isNotNull());choice.managedProperty().bind(choice.visibleProperty());
        Label account=new Label();account.getStyleClass().add("launch-account");account.setWrapText(true);account.setMaxWidth(240);account.visibleProperty().bind(picker.selectedPackProperty().isNotNull());account.managedProperty().bind(account.visibleProperty());
        account.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(()->{
            var active=launches.activeAccount().get();
            return active==null?Lang.tr("auth.empty"):Lang.tr("auth.activeAccount",active.username);
        },launches.activeAccount(),Lang.strings()));
        Region launchSpring = new Region(); HBox.setHgrow(launchSpring, Priority.ALWAYS);
        launch.getStyleClass().addAll("launch-button", "home-launch");
        launch.setMinWidth(180);launch.setGraphic(UiIcon.of("play",18));
        launch.setOnAction(event -> launchSelected());
        VBox launchArea=new VBox(8,account,launch);launchArea.setAlignment(Pos.CENTER_RIGHT);launchArea.setMinWidth(180);
        Button signIn=Lang.button("auth.signIn");signIn.setGraphic(UiIcon.of("account",15));signIn.getStyleClass().addAll("home-text-button","home-sign-in");signIn.setOnAction(e->goToAccount.run());
        signIn.visibleProperty().bind(launches.activeAccount().isNull().and(picker.selectedPackProperty().isNotNull()));signIn.managedProperty().bind(signIn.visibleProperty());
        account.visibleProperty().unbind();account.visibleProperty().bind(launches.activeAccount().isNotNull().and(picker.selectedPackProperty().isNotNull()));
        launchArea.getChildren().add(0,signIn);
        HBox controls = new HBox(16, choice, launchSpring, launchArea);
        controls.setAlignment(Pos.CENTER_LEFT);
        controls.getStyleClass().add("game-launch-strip");
        VBox composition = new VBox(description, artworkSpring);
        artwork.getChildren().setAll(cover, shade, composition);
        VBox featured=new VBox(artwork,controls);featured.getStyleClass().add("play-featured");featured.setMinWidth(0);
        Rectangle featuredClip=new Rectangle();featuredClip.widthProperty().bind(featured.widthProperty());featuredClip.heightProperty().bind(featured.heightProperty());featuredClip.setArcWidth(28);featuredClip.setArcHeight(28);featured.setClip(featuredClip);

        Label installed = new Label(); Lang.bind(installed, "home.installed");
        installed.getStyleClass().add("section-title");
        libraryCount.getStyleClass().add("play-library-count");
        Lang.bind(addMods,"playui.addMods");addMods.getStyleClass().addAll("home-text-button","play-add-mods");addMods.setGraphic(UiIcon.of("mods",16));addMods.setOnAction(e->goToMods.run());
        Lang.bind(features,"nav.features");features.getStyleClass().addAll("home-text-button","play-features");features.setGraphic(UiIcon.of("features",16));features.setOnAction(e->goToFeatures.run());
        Region listSpring=new Region();HBox.setHgrow(listSpring,Priority.ALWAYS);
        HBox libraryHeader = new HBox(10,installed,libraryCount,listSpring,addMods,features);libraryHeader.setAlignment(Pos.CENTER_LEFT);
        libraryHeader.setPadding(new Insets(4, 0, 0, 0));
        library.getStyleClass().add("home-pack-list");
        logs.textProperty().bind(Lang.bindingText("play.log"));logs.setGraphic(UiIcon.of("terminal",14));
        logs.setContent(console); logs.setExpanded(false); logs.setAnimated(false);
        logs.getStyleClass().add("home-console");
        console.setPrefHeight(160);
        console.setStatusListener(text -> status.setText(text == null ? "" : text));
        console.setBusyListener(busy -> launch.setDisable(busy));
        status.getStyleClass().add("console-status");status.setWrapText(true);
        status.visibleProperty().bind(status.textProperty().isNotEmpty());
        status.managedProperty().bind(status.visibleProperty());

        Label setupHeading=Lang.label("homev2.setup");setupHeading.getStyleClass().add("home-setup-heading");
        setupVersion.getStyleClass().add("home-setup-value");setupVersion.setWrapText(true);
        setupMods.getStyleClass().add("home-setup-value");setupMemory.getStyleClass().add("home-setup-value");
        setupMods.setGraphic(UiIcon.of("mods",17));setupMemory.setGraphic(UiIcon.of("memory",17));
        setupMemory.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(()->Lang.tr("homev2.memory",String.format(Lang.locale(),"%.1f",settings.maxMemoryMb()/1024.0)),settings.maxMemoryMbProperty(),Lang.strings()));
        Label local=Lang.label("homev2.local");local.setGraphic(UiIcon.of("shield",16));local.getStyleClass().add("support-note");local.setWrapText(true);
        Button tune=Lang.button("homev2.tune");tune.setGraphic(UiIcon.of("settings",16));tune.getStyleClass().add("action-button");tune.setMaxWidth(Double.MAX_VALUE);tune.setOnAction(e->goToSettings.run());
        Region setupSpring=new Region();VBox.setVgrow(setupSpring,Priority.ALWAYS);
        setup.getChildren().addAll(setupHeading,setupVersion,setupMods,setupMemory,setupSpring,local,tune);setup.getStyleClass().add("home-setup");setup.setPrefWidth(228);setup.setMinWidth(228);setup.setMaxWidth(228);
        HBox main=new HBox(16,featured,setup);main.getStyleClass().add("home-launch-workspace");HBox.setHgrow(featured,Priority.ALWAYS);
        setup.visibleProperty().bind(main.widthProperty().greaterThanOrEqualTo(1000));setup.managedProperty().bind(setup.visibleProperty());
        FlowPane dock=new FlowPane(12,12);dock.getStyleClass().add("home-dock");
        Button discover=quick("mods","homev2.discover","homev2.discoverHelp",goToMods);
        Button customize=quick("features","homev2.customize","homev2.customizeHelp",goToFeatures);
        Button organize=quick("modpacks","homev2.organize","homev2.organizeHelp",goToModpacks);
        for(Button item:java.util.List.of(discover,customize,organize)){item.prefWidthProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(()->{int columns=dock.getWidth()>=760?3:dock.getWidth()>=460?2:1;return Math.max(0,Math.floor((dock.getWidth()-12*(columns-1))/columns)-1);},dock.widthProperty()));dock.getChildren().add(item);}
        VBox body = new VBox(20, header, main, dock, libraryHeader, library, status, logs);body.setMinWidth(0);
        body.setFillWidth(true);

        ScrollPane scroll = new ScrollPane(body);
        scroll.setFitToWidth(true); scroll.setFitToHeight(true); scroll.setMinHeight(0);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("card-scroller");
        SmoothScroll.install(scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().add(scroll);
        picker.selectedPackProperty().addListener((obs, old, pack) -> updateSelection(pack));
        packs.modpacks().addListener((javafx.collections.ListChangeListener<Modpack>) change -> refresh());
        Lang.languageProperty().addListener((obs,old,value)->refresh());
        refresh();
    }

    private static Button quick(String icon,String title,String help,Runnable action){
        Label name=Lang.label(title);name.getStyleClass().add("home-dock-title");name.setWrapText(true);
        Label subtitle=Lang.label(help);subtitle.getStyleClass().add("home-dock-hint");subtitle.setWrapText(true);
        VBox text=new VBox(5,name,subtitle);text.setMinWidth(0);HBox.setHgrow(text,Priority.ALWAYS);
        HBox graphic=new HBox(12,UiIcon.of(icon,22),text);graphic.setAlignment(Pos.CENTER_LEFT);
        Button button=new Button();button.setGraphic(graphic);graphic.prefWidthProperty().bind(button.widthProperty().subtract(36));graphic.setPrefHeight(60);graphic.setMinHeight(60);graphic.setMaxHeight(60);button.setMinHeight(100);button.setPrefHeight(100);button.setMaxHeight(100);button.getStyleClass().add("home-dock-action");button.setMinWidth(0);button.setMaxWidth(Double.MAX_VALUE);button.accessibleTextProperty().bind(name.textProperty());button.setOnAction(e->action.run());return button;
    }

    private void launchSelected() {
        Modpack pack = picker.selected();
        if (pack == null) { managePacks.run(); return; }
        logs.setExpanded(true);
        launches.launch(pack, console);
    }

    private void refresh() {
        picker.refresh();
        updateSelection(picker.selected());
    }

    private int artworkSeq;
    private Modpack artworkPack;private String artworkPath="";
    private void updateSelection(Modpack pack) {
        Lang.bind(edition,pack==null?"homev2.featuredEmpty":pack.lastPlayed>0?"homev2.featured":"homev2.featuredNew");
        title.setText(pack == null ? Lang.tr("playui.emptyTitle") : pack.name);
        summary.setText(pack == null ? Lang.tr("playui.emptyHelp")
                : "Minecraft " + pack.mcVersion + "  /  " + (pack.loader==null||pack.loader.isBlank()?"Fabric":Character.toUpperCase(pack.loader.charAt(0))+pack.loader.substring(1)) + " " + pack.loaderVersion);
        Hints.set(title, new Tooltip(title.getText()));
        setupVersion.setText(pack==null?Lang.tr("homev2.noPack"):"Minecraft "+pack.mcVersion);
        setupMods.setText(Lang.tr("playui.modCount",pack==null||pack.mods==null?0:pack.mods.size()));
        modCount.setText(pack==null?"":Lang.tr("playui.modCount",pack.mods==null?0:pack.mods.size()));playtime.setText(pack==null?"":ModpackDetailView.formatPlaytime(pack.playtimeMs()));
        modCount.setVisible(pack!=null);modCount.setManaged(pack!=null);playtime.setVisible(pack!=null);playtime.setManaged(pack!=null);
        addMods.setDisable(pack==null);features.setDisable(pack==null);
        launch.setGraphic(UiIcon.of(pack==null?"plus":"play",18));
        launch.setText(Lang.tr(pack == null ? "modpacks.new" : "play.launch"));
        picker.comboBox().setDisable(pack == null);
        int seq=++artworkSeq;
        String path=pack==null||pack.bannerPath==null?"":pack.bannerPath.trim();
        boolean preserve=pack==artworkPack&&path.equals(artworkPath)&&!path.isBlank()&&cover.getImage()!=null;
        boolean changed=pack!=artworkPack||!path.equals(artworkPath);
        artworkPack=pack;artworkPath=path;
        if(!preserve&&(changed||pack==null||!path.isBlank()||!java.util.Objects.equals(shownVersion,pack.mcVersion)))showVersionArtwork(pack);
        if(!path.isBlank())try{
            LocalArtwork.load(Path.of(path)).thenAccept(image->javafx.application.Platform.runLater(()->{
                if(seq!=artworkSeq||picker.selected()!=pack)return;
                if(image==null){showVersionArtwork(pack);return;}
                cover.imageProperty().unbind();if(cover.getImage()!=image)cover.setImage(image);
            }));
        }catch(RuntimeException invalid){showVersionArtwork(pack);}
        rebuildLibrary();
    }
    private String shownVersion;
    private void showVersionArtwork(Modpack pack){
        shownVersion=pack==null?null:pack.mcVersion;
        cover.imageProperty().unbind();cover.setImage(defaultArtwork);
        if(pack!=null){
            String version=pack.mcVersion;
            var loaded=Skins.cachedImage("panorama:"+packs.paths().root()+":"+version,()->VersionArtwork.load(packs.paths(),version),defaultArtwork);
            cover.imageProperty().bind(javafx.beans.binding.Bindings.createObjectBinding(loaded::getValue,loaded));
        }
    }

    private record PackState(Modpack pack,String name,String version,int mods,String played,boolean pinned,long lastPlayed){}
    private java.util.List<PackState> previousRows;
    private Modpack previousSelection;private String previousLanguage;
    private void rebuildLibrary() {
        var visible=packs.modpacks().stream().filter(dev.freebuff.launcher.modpack.BundledPacks::eligible).toList();
        var rows=visible.stream().map(p->new PackState(p,p.name,p.mcVersion,p.mods==null?0:p.mods.size(),ModpackDetailView.formatPlaytime(p.playtimeMs()),p.pinned,p.lastPlayed)).toList();
        String language=Lang.language().code;
        if(rows.equals(previousRows)&&previousSelection==picker.selected()&&language.equals(previousLanguage))return;
        previousRows=rows;previousSelection=picker.selected();previousLanguage=language;
        library.getChildren().clear();
        libraryCount.setText(visible.size()<=6?Integer.toString(visible.size()):Lang.tr("playui.shown",6,visible.size()));
        if (visible.isEmpty()) {
            Label empty = Lang.label("playui.emptyLibrary");
            empty.getStyleClass().add("empty-hint"); library.getChildren().add(empty); return;
        }
        visible.stream().sorted(Comparator.comparing((Modpack pack)->!pack.pinned)
                        .thenComparing(Comparator.comparingLong((Modpack pack)->pack.lastPlayed).reversed()))
                .limit(6).forEach(pack -> {
                    Label name = new Label(pack.name); name.getStyleClass().add("home-pack-name");name.setMinWidth(0);name.setMaxWidth(Double.MAX_VALUE);Hints.set(name, new Tooltip(pack.name));
                    Label detail = new Label("Minecraft " + pack.mcVersion + "  /  "
                            + Lang.tr("modpacks.installed", pack.mods == null ? 0 : pack.mods.size()));
                    detail.getStyleClass().add("home-pack-detail");
                    VBox info = new VBox(4, name, detail); info.setMinWidth(0);info.setPrefWidth(0);HBox.setHgrow(info,Priority.ALWAYS);
                    Region spring = new Region(); HBox.setHgrow(spring, Priority.ALWAYS);
                    Label time = new Label(ModpackDetailView.formatPlaytime(pack.playtimeMs()));
                    time.getStyleClass().add("home-pack-detail");time.setGraphic(UiIcon.of("clock",13));
                    Button pin=Lang.button(pack.pinned?"ux.unpin":"ux.pin");pin.getStyleClass().add("home-text-button");pin.setGraphic(UiIcon.of(pack.pinned?"unpin":"pin",16));
                    pin.setOnAction(event->{packs.pin(pack);rebuildLibrary();});
                    var icon=new StackPane(UiIcon.of("modpacks",20));icon.getStyleClass().add("play-pack-symbol");icon.setMinSize(36,36);icon.setMaxSize(36,36);icon.setMouseTransparent(true);
                    var selected=new StackPane(UiIcon.of("check",14));selected.getStyleClass().add("play-selected-mark");selected.setMinSize(22,22);selected.setMaxSize(22,22);selected.setVisible(picker.selected()==pack);selected.managedProperty().bind(selected.visibleProperty());selected.setMouseTransparent(true);
                    HBox row = new HBox(12, icon, info, selected, time, pin);row.setUserData(pack);
                    row.setFocusTraversable(true);
                    row.setAccessibleRole(javafx.scene.AccessibleRole.BUTTON);
                    row.setAccessibleText(pack.name);
                    row.setOnMouseClicked(event -> {
                        if (event.getButton() != javafx.scene.input.MouseButton.PRIMARY) return;
                        for (javafx.scene.Node node = event.getTarget() instanceof javafx.scene.Node n ? n : null;
                             node != null && node != row; node = node.getParent()) {
                            if (node instanceof ButtonBase) return;
                        }
                        selectRow(pack);
                    });
                    row.setOnKeyPressed(event -> {
                        if (event.getTarget() == row && (event.getCode() == javafx.scene.input.KeyCode.ENTER
                                || event.getCode() == javafx.scene.input.KeyCode.SPACE)) {
                            selectRow(pack);
                            event.consume();
                        }
                    });
                    row.setAlignment(Pos.CENTER_LEFT);
                    row.getStyleClass().add("home-pack-row");
                    if (picker.selected() == pack) { row.getStyleClass().add("selected"); }
                    library.getChildren().add(row);
                });
    }

    private void selectRow(Modpack pack){picker.select(pack);library.getChildren().stream().filter(row->row.getUserData()==pack).findFirst().ifPresent(javafx.scene.Node::requestFocus);}
    public void onShown() { refresh(); }
}
