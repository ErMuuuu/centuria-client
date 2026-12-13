package dev.freebuff.launcher.ui;
import dev.freebuff.launcher.modpack.Modpack;
import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/** A compact library tile with artwork, quick launch and an overflow management menu. */
public final class ModpackCard extends VBox {
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private final Modpack modpack;
    private final Consumer<Modpack> onDelete;
    private final HBox coverTop=new HBox(8);
    private final StackPane cover=new StackPane();
    private final ImageView banner=new ImageView();
    private MenuButton menu;
    public ModpackCard(Modpack modpack,Consumer<Modpack> onLaunch,Consumer<Modpack> onDelete,Consumer<Modpack> onOpen){
        this.modpack=modpack;this.onDelete=onDelete;getStyleClass().addAll("modpack-card","pack-library-card");setSpacing(0);setMinWidth(0);setPrefWidth(320);setPrefHeight(346);setMaxHeight(USE_PREF_SIZE);setAlignment(Pos.TOP_LEFT);setFocusTraversable(true);
        cover.setMinWidth(0);cover.getStyleClass().addAll("pack-cover",new String[]{"forest","slate","copper","plum"}[Math.floorMod(String.valueOf(modpack.name).hashCode(),4)]);cover.setMinHeight(144);cover.setPrefHeight(144);cover.setMaxHeight(144);
        var motif=UiIcon.of("modpacks",64);motif.getStyleClass().add("pack-cover-motif");
        banner.setSmooth(true);banner.setPreserveRatio(false);banner.setMouseTransparent(true);banner.fitWidthProperty().bind(cover.widthProperty());banner.setFitHeight(144);banner.setId("pack-cover-image");
        banner.imageProperty().addListener((o,old,image)->crop());cover.widthProperty().addListener((o,old,width)->crop());
        Region shade=new Region();shade.getStyleClass().add("pack-cover-shade");shade.setMouseTransparent(true);
        Label pinned=new Label(Lang.tr("packui.pinned"),UiIcon.of("pin",12));pinned.getStyleClass().add("pack-cover-badge");pinned.setVisible(modpack.pinned);pinned.setManaged(modpack.pinned);
        Region spring=new Region();HBox.setHgrow(spring,Priority.ALWAYS);coverTop.getChildren().addAll(pinned,spring);coverTop.setAlignment(Pos.TOP_CENTER);coverTop.setMaxHeight(32);StackPane.setAlignment(coverTop,Pos.TOP_CENTER);StackPane.setMargin(coverTop,new Insets(8));
        cover.getChildren().addAll(motif,banner,shade,coverTop);Rectangle clip=new Rectangle();clip.widthProperty().bind(cover.widthProperty());clip.heightProperty().bind(cover.heightProperty());clip.setArcWidth(24);clip.setArcHeight(24);cover.setClip(clip);
        Label name=new Label(modpack.name);name.getStyleClass().add("pack-tile-name");name.setWrapText(true);name.setMinWidth(0);name.setMinHeight(48);name.setPrefHeight(48);name.setMaxHeight(48);name.setMaxWidth(Double.MAX_VALUE);Hints.set(name, new Tooltip(modpack.name));
        Label version=new Label(modpack.mcVersion);version.getStyleClass().add("pack-version-chip");
        Label fabric=LoaderBadge.of(modpack.loader);fabric.getStyleClass().add("pack-loader-chip");Hints.set(fabric,new Tooltip(dev.freebuff.launcher.game.LoaderCatalog.get(modpack.loader).title()+" "+modpack.loaderVersion));HBox tags=new HBox(7,version,fabric);tags.setAlignment(Pos.CENTER_LEFT);
        Label mods=new Label(dev.freebuff.launcher.modpack.BundledPacks.needsPreparation(modpack)?Lang.tr("preset.contents"):Lang.tr("modpacks.installed",modpack.mods==null?0:modpack.mods.size()),UiIcon.of("mods",14));mods.getStyleClass().add("pack-tile-meta");mods.setGraphicTextGap(5);
        Label played=new Label(ModpackDetailView.formatPlaytime(modpack.playtimeMs()),UiIcon.of("clock",14));played.getStyleClass().add("pack-tile-meta");played.setGraphicTextGap(5);
        String stamp=modpack.lastPlayed<=0?Lang.tr("modpacks.never"):DATE.format(Instant.ofEpochMilli(modpack.lastPlayed));Hints.set(played, new Tooltip(Lang.tr("modpacks.lastPlayed",stamp)));
        Region gap=new Region();HBox.setHgrow(gap,Priority.ALWAYS);HBox stats=new HBox(10,mods,gap,played);stats.setAlignment(Pos.CENTER_LEFT);
        Button launch=Lang.button("modpacks.launch");launch.getStyleClass().addAll("install-button","card-launch");launch.setGraphic(UiIcon.of("play",16));launch.setMaxWidth(Double.MAX_VALUE);launch.setMinHeight(40);launch.setOnAction(e->onLaunch.accept(this.modpack));
        VBox content=new VBox(10,name,tags,stats,launch);content.setMinWidth(0);content.getStyleClass().add("pack-tile-content");getChildren().addAll(cover,content);VBox.setVgrow(content,Priority.ALWAYS);
        management(new MenuButton());loadBanner();
        setOnMouseClicked(e->{if(!controlTarget(e.getTarget()))onOpen.accept(this.modpack);});
        setOnKeyPressed(e->{if(e.getTarget()==this&&(e.getCode()==KeyCode.ENTER||e.getCode()==KeyCode.SPACE)){onOpen.accept(this.modpack);e.consume();}});
    }
    private boolean controlTarget(Object target){for(javafx.scene.Node node=target instanceof javafx.scene.Node n?n:null;node!=null&&node!=this;node=node.getParent())if(node instanceof ButtonBase)return true;return false;}
    public void management(MenuButton next){
        if(menu!=null)coverTop.getChildren().remove(menu);menu=next;menu.textProperty().unbind();menu.setText("");menu.setGraphic(UiIcon.of("more",20));menu.setAccessibleText(Lang.tr("ux.manage"));
        if(!menu.getStyleClass().contains("pack-actions"))menu.getStyleClass().add("pack-actions");menu.getStyleClass().add("pack-card-menu");
        if(menu.getItems().stream().noneMatch(i->"pack-delete".equals(i.getId()))){if(!menu.getItems().isEmpty())menu.getItems().add(new SeparatorMenuItem());MenuItem delete=new MenuItem(Lang.tr("modpacks.delete"));delete.setId("pack-delete");delete.setGraphic(UiIcon.of("trash",16));delete.getStyleClass().add("danger-menu-item");delete.setOnAction(e->onDelete.accept(modpack));menu.getItems().add(delete);}
        coverTop.getChildren().add(menu);
    }
    void refreshArtwork(){loadBanner();}
    private void loadBanner(){
        String file=modpack.bannerPath==null?"":modpack.bannerPath.trim();if(file.isEmpty())return;
        try{LocalArtwork.load(java.nio.file.Path.of(file),640,320).thenAccept(image->Platform.runLater(()->{if(image!=null&&file.equals(modpack.bannerPath==null?"":modpack.bannerPath.trim()))banner.setImage(image);}));}catch(RuntimeException invalid){}
    }
    private void crop(){var image=banner.getImage();double width=cover.getWidth(),height=144;if(image==null||width<=0||image.getWidth()<=0||image.getHeight()<=0)return;double scale=Math.max(width/image.getWidth(),height/image.getHeight());double w=width/scale,h=height/scale;banner.setViewport(new Rectangle2D((image.getWidth()-w)/2,(image.getHeight()-h)/2,w,h));}
    public Modpack modpack(){return modpack;}
}
