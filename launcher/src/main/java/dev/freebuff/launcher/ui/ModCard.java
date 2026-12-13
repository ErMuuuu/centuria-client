package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.modrinth.ModrinthModels;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * One Modrinth search result as a grid card. The header puts the project
 * icon on the left of its name (the pattern users know from Modrinth),
 * followed by a two-line description, download count and the install
 * action pinned to the bottom so every card in a row lines up.
 */
public final class ModCard extends VBox {
    private static final java.util.Map<String,java.text.NumberFormat> DOWNLOAD_FORMATS=new java.util.HashMap<>();
    private static String downloads(long count){return DOWNLOAD_FORMATS.computeIfAbsent(Lang.language().code,key->java.text.NumberFormat.getCompactNumberInstance(Lang.locale(),java.text.NumberFormat.Style.SHORT)).format(count);}
    private Button download;
    private Consumer<ModrinthModels.ModrinthHit> onDownload;
    private String stateKey="mods.download",supportKey;
    private Object[] supportArgs=new Object[0];
    private Label support;
    private boolean stateDisabled,catalogBusy,installed;
    private javafx.scene.layout.StackPane installedTick;
    private javafx.scene.Node downloadIcon;
    private void installedAppearance(){
        if(download==null)return;
        boolean styled=download.getStyleClass().contains("mod-installed-action");
        if(installed&&!styled)download.getStyleClass().add("mod-installed-action");else if(!installed&&styled)download.getStyleClass().remove("mod-installed-action");
        installedTick.setVisible(installed);
        download.setGraphic(installed?null:downloadIcon);
    }
    public void catalogBusy(boolean busy){catalogBusy=busy;if(download!=null)download.setDisable(stateDisabled||catalogBusy);}
    private final ModrinthModels.ModrinthHit hit;
    public ModrinthModels.ModrinthHit hit(){return hit;}
    public void state(String key,boolean disabled){
        boolean changed=!key.equals(stateKey);stateKey=key;stateDisabled=disabled;
        if("ux.installed".equals(key)||"ux.checkUpdates".equals(key))installed=true;
        if(download!=null){if(changed)Lang.bind(download,key);installedAppearance();download.setDisable(stateDisabled||catalogBusy);}
    }
    public void compatibility(String key,Object... args){
        boolean changed=!key.equals(supportKey)||!java.util.Arrays.equals(args,supportArgs);
        supportKey=key;supportArgs=args.clone();installed="ux.installed".equals(key);installedAppearance();
        if(support!=null&&changed)applySupport();
    }
    private void applySupport(){
        if(supportKey==null)return;Lang.bind(support,supportKey,supportArgs);support.getStyleClass().removeAll("mod-support-good","mod-support-check");support.getStyleClass().add("ux.checkCompatibility".equals(supportKey)?"mod-support-check":"mod-support-good");
    }
    boolean materialized(){return download!=null;}

    private static final int CARD_WIDTH = 246;
    private static final int ICON_SIZE = 52;

    /**
     * @param onDownload invoked with this card's hit when the user presses
     *                   "Download Mod" (the view opens the target dialog).
     */
    public ModCard(ModrinthModels.ModrinthHit hit,Consumer<ModrinthModels.ModrinthHit> onDownload){this(hit,onDownload,false);}
    ModCard(ModrinthModels.ModrinthHit hit,Consumer<ModrinthModels.ModrinthHit> onDownload,boolean deferred){
        this.hit=hit;this.onDownload=onDownload;
        getStyleClass().addAll("mod-card","catalog-card");setSpacing(10);setPadding(new Insets(16));
        setPrefWidth(CARD_WIDTH);setMaxWidth(CARD_WIDTH);setMinWidth(0);setMinHeight(354);setPrefHeight(354);setMaxHeight(354);setAlignment(Pos.TOP_LEFT);
        if(!deferred)materialize();
    }
    void materialize(){
        if(download!=null)return;
        support=new Label();installedTick=UiIcon.of("check",14);downloadIcon=UiIcon.of("download",16);
        // --- header: icon left of the name ---------------------------------
        ImageView icon = new ImageView();
        icon.setFitWidth(ICON_SIZE);
        icon.setFitHeight(ICON_SIZE);
        icon.setPreserveRatio(false);
        icon.setSmooth(true);
        Skins.round(icon, 12);
        ObservableValue<Image> image = ModImages.icon(hit.iconUrl(), hit.title(), ICON_SIZE);
        icon.imageProperty().bind(Bindings.createObjectBinding(image::getValue, image));

        Label title = new Label(hit.title());
        title.getStyleClass().add("mod-card-title");
        title.setWrapText(true);
        title.setMaxWidth(Double.MAX_VALUE);title.setMinHeight(44);title.setPrefHeight(44);title.setMaxHeight(44);Hints.set(title, new javafx.scene.control.Tooltip(hit.title()));

        Label badges = new Label(String.join(" · ", hit.categories().stream().filter(c->!dev.freebuff.launcher.game.LoaderCatalog.known(c)).limit(2).map(c->c.replace('-',' ')).toList()));
        badges.getStyleClass().add("mod-card-badges");
        badges.setWrapText(false);badges.setMinWidth(0);badges.setPrefHeight(16);

        VBox titleBox = new VBox(3, title, badges);
        titleBox.setAlignment(Pos.CENTER_LEFT);
        titleBox.setMinWidth(0);
        HBox.setHgrow(titleBox, Priority.ALWAYS);

        HBox head = new HBox(10, icon, titleBox);
        head.setAlignment(Pos.CENTER_LEFT);

        // --- body -----------------------------------------------------------
        Label description = new Label(hit.description());
        description.getStyleClass().add("mod-card-desc");
        description.setWrapText(true);Hints.set(description, new javafx.scene.control.Tooltip(hit.description()));
        description.setMinHeight(62);
        description.setPrefHeight(62);
        description.setMaxHeight(62);

        Label downloads = new Label();downloads.textProperty().bind(Bindings.createStringBinding(()->downloads(hit.downloads()),Lang.strings()));downloads.setGraphic(UiIcon.of("download",14));Hints.set(downloads, new javafx.scene.control.Tooltip(String.format("%,d",hit.downloads())));
        downloads.getStyleClass().add("mod-card-meta");

        download = Lang.button(stateKey);
        download.getStyleClass().addAll("install-button", "mod-card-button");
        download.setMaxWidth(Double.MAX_VALUE);download.setMinHeight(40);download.setGraphic(downloadIcon);
        download.setOnAction(e -> onDownload.accept(hit));

        Region footerSpring = new Region();
        HBox.setHgrow(footerSpring, Priority.ALWAYS);
        HBox footer = new HBox(8, downloads, footerSpring);
        footer.setAlignment(Pos.CENTER_LEFT);

        support.getStyleClass().add("support-note");support.setWrapText(true);
        Region spacer=new Region();VBox.setVgrow(spacer,Priority.ALWAYS);
        installedTick.getStyleClass().add("mod-installed-tick");installedTick.setVisible(false);installedTick.managedProperty().bind(installedTick.visibleProperty());
        javafx.scene.layout.StackPane action=new javafx.scene.layout.StackPane(download,installedTick);
        javafx.scene.layout.StackPane.setAlignment(installedTick,Pos.CENTER_RIGHT);
        javafx.scene.layout.StackPane.setMargin(installedTick,new Insets(0,14,0,0));
        var platforms=LoaderBadge.compactRow(hit.categories());platforms.setMaxHeight(54);platforms.setPrefHeight(42);getChildren().addAll(head, platforms, description, support, spacer, footer, action);
        applySupport();installedAppearance();download.setDisable(stateDisabled||catalogBusy);
    }
}
