package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.config.SettingsStore;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;

/**
 * Settings tab: RAM allocation sliders (1024 MB → system max, saved to
 * {@code settings.json} on change), a 9-language selector applying live,
 * dark/light toggle, and the Theme & Colors section — preset palettes plus
 * custom color pickers for the accent and the background gradient, and a
 * reset-to-default button. Every control binds to {@link SettingsStore}
 * properties, so persistence and live restyle happen without glue code.
 */
public final class SettingsView extends VBox {

    private static final double RAM_STEP_MB = dev.freebuff.launcher.config.MemoryPolicy.STEP_MB;
    /** Content column width: sliders never exceed this, whatever the window. */
    private static final double COLUMN_MAX_WIDTH = 760;

    private final SettingsStore settings;
    private final List<Node> swatches = new ArrayList<>();

    private final dev.freebuff.launcher.config.LauncherPaths paths;
    private final java.util.function.Consumer<java.nio.file.Path> openFolder;
    private final javafx.scene.layout.StackPane pageHost=new javafx.scene.layout.StackPane();
    private final javafx.scene.control.ScrollPane pageScroll=new javafx.scene.control.ScrollPane(pageHost);
    private final java.util.Map<String,VBox> pages=new java.util.LinkedHashMap<>();
    public SettingsView(SettingsStore settings){this(settings,new dev.freebuff.launcher.config.LauncherPaths());}
    public SettingsView(SettingsStore settings,dev.freebuff.launcher.config.LauncherPaths paths){
        this(settings,paths,path->dev.freebuff.launcher.LauncherApp.invokeAsync(()->{try{dev.freebuff.launcher.util.DesktopIntegration.open(path);}catch(Exception ignored){}}));
    }
    public SettingsView(SettingsStore settings,dev.freebuff.launcher.config.LauncherPaths paths,java.util.function.Consumer<java.nio.file.Path> openFolder){
        this.settings=settings;this.paths=paths;this.openFolder=openFolder;
        getStyleClass().addAll("view","settings-view");setSpacing(20);setPadding(new Insets(24));
        Label title=Lang.label("settings.title");title.getStyleClass().add("view-title");
        Label saved=Lang.label("prefs.saved");saved.getStyleClass().add("support-note");
        HBox header=new HBox(12,title,spring(),saved);header.setAlignment(Pos.CENTER_LEFT);
        VBox general=pageFor("general");
        VBox navigation=new VBox(6);navigation.getStyleClass().add("settings-navigation");navigation.setMinWidth(132);navigation.setPrefWidth(156);
        ToggleGroup group=new ToggleGroup();
        for(String key:List.of("general","performance","game","privacy","storage","advanced")){
            ToggleButton tab=new ToggleButton();Lang.bind(tab,"prefs."+key);tab.setId("settings-tab-"+key);tab.setUserData(key);tab.setToggleGroup(group);tab.setMaxWidth(Double.MAX_VALUE);tab.getStyleClass().add("settings-category");navigation.getChildren().add(tab);
        }
        pageHost.setMinWidth(0);pageHost.setAlignment(Pos.TOP_LEFT);pageHost.getChildren().setAll(general);
        group.selectedToggleProperty().addListener((obs,old,selected)->{if(selected==null){group.selectToggle(old);return;}pageHost.getChildren().setAll(pageFor(selected.getUserData().toString()));pageScroll.setVvalue(0);});
        group.selectToggle(group.getToggles().getFirst());
        pageScroll.setFitToWidth(true);pageScroll.setMinSize(0,0);pageScroll.setHbarPolicy(javafx.scene.control.ScrollPane.ScrollBarPolicy.NEVER);pageScroll.getStyleClass().add("card-scroller");SmoothScroll.install(pageScroll);
        HBox layout=new HBox(20,navigation,pageScroll);layout.setAlignment(Pos.TOP_LEFT);HBox.setHgrow(pageScroll,Priority.ALWAYS);VBox.setVgrow(layout,Priority.ALWAYS);layout.setMinHeight(0);
        getChildren().addAll(header,layout);
    }
    public void showPerformance(){((ToggleButton)lookup("#settings-tab-performance")).fire();}
    private VBox pageFor(String key){
        VBox existing=pages.get(key);if(existing!=null)return existing;
        return switch(key){
            case "general"->page(key,card(languageSection()),card(themeSection(),advancedSection(),resetRow()));
            case "performance"->page(key,card(ramSection()));
            case "game"->page(key,card(gameSection()));
            case "privacy"->page(key,card(privacySection()));
            case "storage"->page(key,card(storageSection()));
            case "advanced"->page(key,card(runtimeSection()),card(logSection()));
            default->throw new IllegalArgumentException("Unknown settings page");
        };
    }
    private VBox page(String key,Node... children){
        Label heading=Lang.label("prefs."+key);heading.getStyleClass().add("settings-page-title");
        Label help=Lang.label("prefs."+key+"Help");help.setWrapText(true);help.getStyleClass().add("empty-hint");
        VBox page=new VBox(16,heading,help);page.getChildren().addAll(children);page.setMinWidth(0);page.setMaxWidth(1000);page.setId("settings-page-"+key);pages.put(key,page);return page;
    }
    private static VBox card(Node... children){VBox card=new VBox(18,children);card.getStyleClass().add("settings-card");card.setMinWidth(0);return card;}
    private Node gameSection(){
        javafx.scene.control.CheckBox minimize=new javafx.scene.control.CheckBox();Lang.bind(minimize,"prefs.minimize");minimize.setId("minimize-on-launch");minimize.setWrapText(true);minimize.selectedProperty().bindBidirectional(settings.minimizeOnLaunchProperty());
        Label help=Lang.label("prefs.minimizeHelp");help.setWrapText(true);help.getStyleClass().add("empty-hint");
        var remember=preference("prefs.rememberWindow","remember-window",settings.rememberWindowProperty());
        var restore=preference("prefs.restoreOnExit","restore-on-game-exit",settings.restoreOnGameExitProperty());
        return new VBox(14,minimize,help,remember,restore);
    }
    private javafx.scene.control.CheckBox preference(String key,String id,javafx.beans.property.BooleanProperty property){
        var check=new javafx.scene.control.CheckBox();Lang.bind(check,key);check.setId(id);check.setWrapText(true);
        check.selectedProperty().bindBidirectional(property);return check;
    }
    private Node privacySection(){
        var presence=preference("prefs.discordPresence","discord-presence",settings.discordPresenceProperty());
        var pack=preference("prefs.discordPackName","discord-pack-name",settings.discordShowPackNameProperty());
        pack.disableProperty().bind(settings.discordPresenceProperty().not());
        Label hint=Lang.label("prefs.discordHint");hint.setWrapText(true);hint.getStyleClass().add("support-note");
        return new VBox(14,presence,pack,hint,historyPreference(),LegalInfo.links(this));
    }
    private Node historyPreference(){
        var history=new dev.freebuff.launcher.auth.SkinHistory(paths.root().resolve("skin-history"));
        var check=new javafx.scene.control.CheckBox(Lang.tr("history.recording"));check.setId("skin-history-recording");check.setWrapText(true);check.setSelected(history.isRecording());
        Label result=new Label();result.setWrapText(true);result.getStyleClass().add("support-note");
        check.setOnAction(e->{boolean value=check.isSelected();check.setDisable(true);dev.freebuff.launcher.LauncherApp.invokeAsync(()->{try{history.setRecording(value);javafx.application.Platform.runLater(()->{check.setDisable(false);result.setText(Lang.tr("prefs.saved"));});}catch(Exception ex){javafx.application.Platform.runLater(()->{check.setSelected(!value);check.setDisable(false);result.setText(Lang.tr("history.error"));});}});});return new VBox(7,check,result);
    }
    private Node folderSection(String title,java.nio.file.Path folder,String id){
        Label heading=Lang.label(title);heading.getStyleClass().add("section-title");
        Label path=new Label(folder.toString());path.setWrapText(true);path.getStyleClass().add("support-note");
        Button open=Lang.button("prefs.openFolder");open.getStyleClass().add("action-button");open.setId(id);open.setOnAction(e->openFolder.accept(folder));return new VBox(10,heading,path,open);
    }
    private Node storageSection(){
        var measured=new javafx.beans.property.SimpleObjectProperty<Long>();
        var scanning=new javafx.beans.property.SimpleBooleanProperty();
        var complete=new javafx.beans.property.SimpleBooleanProperty(true);
        Label size=new Label();size.textProperty().bind(Bindings.createStringBinding(()->scanning.get()?Lang.tr("prefs.calculating"):measured.get()==null?Lang.tr("prefs.usageHint"):Lang.tr(complete.get()?"prefs.usage":"prefs.usagePartial",String.format(java.util.Locale.ROOT,"%.2f",measured.get()/1073741824.0)),scanning,measured,complete,Lang.strings()));size.setWrapText(true);size.getStyleClass().add("empty-hint");size.setId("storage-usage");
        Button scan=Lang.button("prefs.calculate");scan.getStyleClass().add("action-button");scan.setId("storage-calculate");
        scan.setOnAction(e->{scan.setDisable(true);scanning.set(true);
            dev.freebuff.launcher.LauncherApp.invokeAsync(()->{
                long total=0;boolean readable=true;
                try(var files=java.nio.file.Files.walk(paths.root())){var it=files.iterator();while(it.hasNext()){if(Thread.currentThread().isInterrupted())return;var file=it.next();if(java.nio.file.Files.isRegularFile(file,java.nio.file.LinkOption.NOFOLLOW_LINKS))try{total=Math.addExact(total,java.nio.file.Files.size(file));}catch(Exception ex){readable=false;}}}catch(Exception ex){readable=false;}
                long bytes=total;boolean all=readable;javafx.application.Platform.runLater(()->{complete.set(all);measured.set(bytes);scanning.set(false);scan.setDisable(false);});
            });
        });
        return new VBox(16,folderSection("prefs.files",paths.root(),"open-game-folder"),size,scan);
    }
    private Node logSection(){return folderSection("prefs.logs",paths.logsDir(),"open-logs-folder");}

    // ------------------------------------------------------------------
    // Sections
    // ------------------------------------------------------------------

    private Node ramSection() {
        Label heading = new Label();
        Lang.bind(heading, "settings.ram");
        heading.getStyleClass().add("section-title");

        int max = SettingsStore.systemMaxMemoryMb();

        // Custom Canvas limiter bars: the JavaFX Slider's skin kept painting
        // its track across the whole window (over the sidebar, blocking tab
        // clicks) no matter how its width was clamped. A fixed-size Canvas
        // cannot paint outside its own buffer — overflow is structurally
        // impossible.
        RamSlider minSlider = new RamSlider(SettingsStore.MIN_RAM_MB, max,
                this.settings.minMemoryMb(), RAM_STEP_MB);
        RamSlider maxSlider = new RamSlider(SettingsStore.MIN_RAM_MB, max,
                this.settings.maxMemoryMb(), RAM_STEP_MB);
        minSlider.setAccent(Color.web(this.settings.accentColor()));
        maxSlider.setAccent(Color.web(this.settings.accentColor()));

        Label minValue = valueLabel();
        Label maxValue = valueLabel();
        minValue.textProperty().bind(minSlider.valueProperty().asString("%,.0f MB"));
        maxValue.textProperty().bind(maxSlider.valueProperty().asString("%,.0f MB"));

        minSlider.setId("ram-min");maxSlider.setId("ram-max");
        minSlider.setAccessibleText(Lang.tr("settings.ram.min"));maxSlider.setAccessibleText(Lang.tr("settings.ram.max"));
        boolean[] syncing={false};
        Runnable commit=()->{
            if(syncing[0]||minSlider.isValueChanging()||maxSlider.isValueChanging())return;
            syncing[0]=true;
            try{settings.batch(()->{if((int)Math.round(minSlider.getValue())!=SettingsStore.MIN_RAM_MB||(int)Math.round(maxSlider.getValue())!=settings.recommendedMemoryMb())settings.automaticMemoryProperty().set(false);settings.setMemory((int)Math.round(minSlider.getValue()),(int)Math.round(maxSlider.getValue()));});}
            finally{syncing[0]=false;}
        };
        minSlider.valueProperty().addListener((o,old,value)->{
            if(syncing[0])return;syncing[0]=true;
            try{if(value.doubleValue()>maxSlider.getValue())maxSlider.setValue(value.doubleValue());}
            finally{syncing[0]=false;}commit.run();
        });
        maxSlider.valueProperty().addListener((o,old,value)->{
            if(syncing[0])return;syncing[0]=true;
            try{if(value.doubleValue()<minSlider.getValue())minSlider.setValue(value.doubleValue());}
            finally{syncing[0]=false;}commit.run();
        });
        minSlider.valueChangingProperty().addListener((o,old,changing)->{if(!changing)commit.run();});
        maxSlider.valueChangingProperty().addListener((o,old,changing)->{if(!changing)commit.run();});

        // Follow live accent changes from the Theme & colors section.
        this.settings.accentColorProperty().addListener((obs, old, accent) -> {
            Color color = Color.web(accent);
            minSlider.setAccent(color);
            maxSlider.setAccent(color);
        });

        settings.minMemoryMbProperty().addListener((obs,old,value)->{if(!syncing[0]){syncing[0]=true;try{minSlider.setValue(value.doubleValue());if(minSlider.getValue()>maxSlider.getValue())maxSlider.setValue(minSlider.getValue());}finally{syncing[0]=false;}commit.run();}});
        settings.maxMemoryMbProperty().addListener((obs,old,value)->{if(!syncing[0]){syncing[0]=true;try{maxSlider.setValue(value.doubleValue());if(maxSlider.getValue()<minSlider.getValue())minSlider.setValue(maxSlider.getValue());}finally{syncing[0]=false;}commit.run();}});
        var minArea=sliderArea(minSlider);var maxArea=sliderArea(maxSlider);
        HBox minRow = new HBox(10, bindLabel("settings.ram.min"),spring(), minValue);
        HBox maxRow = new HBox(10, bindLabel("settings.ram.max"),spring(), maxValue);
        Label help=Lang.label("ux.ramHelp");help.setWrapText(true);help.getStyleClass().add("empty-hint");
        Label warning=Lang.label("ux.ramWarning");warning.setWrapText(true);warning.getStyleClass().add("form-error");
        warning.visibleProperty().bind(settings.maxMemoryMbProperty().greaterThan(Math.max(1024,max-2048)));
        warning.managedProperty().bind(warning.visibleProperty());
        Button recommended=Lang.button("ux.recommendedRam");recommended.setId("recommended-memory");recommended.getStyleClass().add("action-button");
        recommended.setOnAction(e->settings.useAutomaticMemory());
        javafx.scene.control.CheckBox automatic=new javafx.scene.control.CheckBox();Lang.bind(automatic,"prefs.autoMemory");automatic.setId("automatic-memory");automatic.setWrapText(true);automatic.setSelected(settings.automaticMemoryProperty().get());
        automatic.selectedProperty().addListener((o,old,value)->{if(value)settings.useAutomaticMemory();else settings.automaticMemoryProperty().set(false);});
        settings.automaticMemoryProperty().addListener((o,old,value)->automatic.setSelected(value));
        VBox manual=new VBox(8,minRow,minArea,maxRow,maxArea,warning);manual.disableProperty().bind(settings.automaticMemoryProperty());
        Label total=Lang.label("prefs.totalMemory",settings.detectedSystemMemoryBytes()>0?String.format(java.util.Locale.ROOT,"%.1f",settings.detectedSystemMemoryBytes()/1073741824.0):"—");total.setId("detected-memory");total.getStyleClass().add("support-note");
        Label policy=Lang.label("prefs.memoryRatio",dev.freebuff.launcher.config.MemoryPolicy.RECOMMENDED_PERCENT);policy.setWrapText(true);policy.getStyleClass().add("support-note");
        Label allocated=new Label();allocated.setId("allocated-memory");allocated.textProperty().bind(Bindings.createStringBinding(()->Lang.tr("prefs.allocated",String.format(java.util.Locale.ROOT,"%.1f",settings.maxMemoryMb()/1024.0)),settings.maxMemoryMbProperty(),Lang.strings()));allocated.getStyleClass().add("section-title");
        return new VBox(12,heading,total,automatic,allocated,policy,help,manual,recommended);
    }

    private static Region spring(){Region spring=new Region();HBox.setHgrow(spring,Priority.ALWAYS);return spring;}
    private static javafx.scene.layout.StackPane sliderArea(RamSlider slider){
        slider.setManaged(false);var area=new javafx.scene.layout.StackPane(slider);area.setMinWidth(0);area.setPrefHeight(30);
        slider.widthProperty().bind(area.widthProperty());return area;
    }
    private Node runtimeSection(){
        Label heading=Lang.label("ux.runtimeTitle");heading.getStyleClass().add("section-title");
        Label help=Lang.label("ux.runtimeHelp");help.setWrapText(true);help.getStyleClass().add("empty-hint");
        Label version=Lang.label("ux.launcherJava",System.getProperty("java.version"));version.getStyleClass().add("support-note");
        return new VBox(8,heading,help,version);
    }
    private Node advancedSection(){
        var pane=new javafx.scene.control.TitledPane();pane.textProperty().bind(Lang.bindingText("ux.advanced"));pane.setExpanded(false);pane.setContent(colorsSection());return pane;
    }
    private Node languageSection() {
        Label heading = new Label();
        Lang.bind(heading, "settings.language");
        heading.getStyleClass().add("section-title");

        ComboBox<Lang.Language> selector = new ComboBox<>();
        selector.getItems().setAll(Lang.LANGUAGES);
        selector.setCellFactory(list -> new LangCell());
        selector.setButtonCell(new LangCell());
        selector.getSelectionModel().select(Lang.language());
        selector.getSelectionModel().selectedItemProperty().addListener((obs, old, language) -> {
            if (language != null) {
                Lang.setLanguage(language);
                this.settings.languageProperty().set(language.code);
            }
        });
        Lang.languageProperty().addListener((obs,old,value)->selector.getSelectionModel().select(value));
        return new VBox(8, heading, selector);
    }

    private Node themeSection() {
        Label heading = new Label();
        Lang.bind(heading, "settings.theme");
        heading.getStyleClass().add("section-title");
        ToggleGroup group = new ToggleGroup();
        javafx.scene.layout.FlowPane choices = new javafx.scene.layout.FlowPane(10,10);
        for (String mode : List.of("system", "dark", "light")) {
            ToggleButton button = new ToggleButton();
            Lang.bind(button, "settings.theme." + mode);
            Region preview=new Region();preview.getStyleClass().addAll("settings-theme-preview","preview-"+mode);preview.setPrefSize(88,42);
            button.setGraphic(preview);button.setContentDisplay(javafx.scene.control.ContentDisplay.TOP);button.setGraphicTextGap(10);button.getStyleClass().add("settings-theme-choice");
            button.setUserData(mode);
            button.setToggleGroup(group);
            button.getStyleClass().add("theme-toggle");
            button.setSelected(mode.equals(this.settings.theme()));
            choices.getChildren().add(button);
        }
        group.selectedToggleProperty().addListener((obs, old, selected) -> {
            if (selected == null) { group.selectToggle(old); return; }
            this.settings.themeProperty().set(selected.getUserData().toString());
        });
        this.settings.themeProperty().addListener((obs,old,mode)->group.getToggles().stream().filter(t->mode.equals(t.getUserData())).findFirst().ifPresent(group::selectToggle));
        javafx.scene.control.CheckBox motion=new javafx.scene.control.CheckBox();
        Lang.bind(motion,"comfort.reduceMotion");motion.setId("reduce-motion");
        motion.selectedProperty().bindBidirectional(settings.reducedMotionProperty());
        Label help=Lang.label("comfort.reduceMotionHelp");help.getStyleClass().add("support-note");help.setWrapText(true);
        return new VBox(10, heading, choices,motion,help);
    }
    // ------------------------------------------------------------------
    // Theme & Colors: presets + custom pickers + reset
    // ------------------------------------------------------------------

    private Node colorsSection() {
        Label heading = new Label();
        Lang.bind(heading, "settings.colors");
        heading.getStyleClass().add("section-title");

        Label accentSub = Lang.label("settings.colors.accent");
        accentSub.getStyleClass().add("overlay-subtitle");

        // Preset accent palette (replaces the old free-standing swatches).
        javafx.scene.layout.FlowPane accentPalette = paletteRow(this.swatches, ACCENTS, color ->
                this.settings.accentColorProperty().set(color));
        ColorPicker accentPicker = picker(this.settings.accentColor());
        accentPicker.valueProperty().addListener((obs, old, value) ->
                this.settings.accentColorProperty().set(toHex(value)));
        this.settings.accentColorProperty().addListener((obs,old,color)->{
            accentPicker.setValue(Color.web(color));
            this.swatches.forEach(node->{node.getStyleClass().remove("selected");if(color.equalsIgnoreCase(String.valueOf(node.getUserData())))node.getStyleClass().add("selected");});
        });
        javafx.scene.layout.FlowPane accentRow = new javafx.scene.layout.FlowPane(10,10, accentPalette, accentPicker);
        accentRow.setAlignment(Pos.CENTER_LEFT);

        return new VBox(10, heading, accentSub, accentRow);
    }

    private Node resetRow() {
        Button reset = new Button();
        Lang.bind(reset, "settings.reset");
        reset.getStyleClass().addAll("action-button", "reset-button");
        reset.setOnAction(e -> {
            if (this.settings.resetAppearance() && !this.swatches.isEmpty()) {
                // Sync the palette highlight back to the default accent.
                markSelected(this.swatches, this.swatches.get(0));
            }
        });
        Label note = Lang.label("settings.reset.hint");
        note.getStyleClass().add("empty-hint");
        note.setWrapText(true);
        VBox row = new VBox(8, reset, note);
        return row;
    }

    private Node hintLine() {
        Label hint = new Label();
        Lang.bind(hint, "settings.restartHint");
        hint.getStyleClass().add("empty-hint");
        return hint;
    }

    // ------------------------------------------------------------------
    // Palette helpers
    // ------------------------------------------------------------------

    /** Preset accent colors (the Modrinth green first). */
    private static final String[] ACCENTS = {
            "#c6a77a", "#1bd96a", "#4f9cff", "#7c6cff", "#ffb347", "#ff6b81", "#e05fd0", "#f5d547",
    };

    /** Builds a row of round swatches applying {@code apply} on click. */
    private javafx.scene.layout.FlowPane paletteRow(List<Node> registry, String[] colors,
                            java.util.function.Consumer<String> apply) {
        javafx.scene.layout.FlowPane row = new javafx.scene.layout.FlowPane(8,8);
        row.setPrefWrapLength(320);
        for (String color : colors) {
            Region swatch = new Region();
            swatch.getStyleClass().add("accent-swatch");
            swatch.setUserData(color);
            swatch.setStyle("-fx-background-color: " + color + ";");
            if (color.equalsIgnoreCase(this.settings.accentColor())) {
                swatch.getStyleClass().add("selected");
            }
            swatch.setOnMouseClicked(e -> {
                apply.accept(color);
                markSelected(registry, swatch);
            });
            registry.add(swatch);
            row.getChildren().add(swatch);
        }
        return row;
    }

    private static void markSelected(List<Node> registry, Node selected) {
        registry.forEach(node -> node.getStyleClass().remove("selected"));
        selected.getStyleClass().add("selected");
    }

    private static ColorPicker picker(String initial) {
        ColorPicker picker = new ColorPicker(Color.web(initial));
        picker.getStyleClass().add("theme-picker");
        picker.setMaxWidth(120);
        return picker;
    }

    private static String toHex(Color value) {
        return String.format("#%02x%02x%02x",
                Math.round(value.getRed() * 255),
                Math.round(value.getGreen() * 255),
                Math.round(value.getBlue() * 255));
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static Label bindLabel(String key) {
        Label label = new Label();
        Lang.bind(label, key);
        label.getStyleClass().add("setting-label");
        label.setMinWidth(150);
        label.setMaxWidth(150);
        return label;
    }

    private static Label valueLabel() {
        Label label = new Label();
        label.getStyleClass().add("setting-value");
        label.setMinWidth(80);
        return label;
    }

    /** Native-language dropdown cell. */
    private static final class LangCell extends javafx.scene.control.ListCell<Lang.Language> {
        @Override
        protected void updateItem(Lang.Language language, boolean empty) {
            super.updateItem(language, empty);
            setText(empty || language == null ? null : language.displayName);
        }
    }
}
