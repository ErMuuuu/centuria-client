package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.auth.*;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;

/** Only the visible page (at most three static images) exists in memory. No image cache or render loop. */
final class SkinHistoryStrip extends VBox {
    private record Tile(SkinHistory.Entry entry,Image image) {}
    private final SkinHistory history;
    private final Consumer<SkinHistory.Entry> select;
    private final HBox tiles=new HBox(7);
    private final Label status=new Label();
    private final Button previous=new Button(),next=new Button();
    private final javafx.beans.property.BooleanProperty busy=new javafx.beans.property.SimpleBooleanProperty();
    private List<SkinHistory.Entry> entries=List.of();
    private String uuid;
    private int offset;private volatile int generation;
    private boolean visible=true;private Runnable onClear;
    void onClear(Runnable action){onClear=action;}
    private int pageSize(){return getWidth()>0&&getWidth()<300?2:3;}

    SkinHistoryStrip(SkinHistory history,Consumer<SkinHistory.Entry> select,javafx.beans.value.ObservableBooleanValue editorBusy){
        this.history=history;this.select=select;setId("skin-history");setSpacing(8);setMinWidth(0);getStyleClass().add("skin-history");
        Label title=Lang.label("history.title");title.getStyleClass().add("studio-eyebrow");
        previous.setGraphic(UiIcon.of("back",13));next.setGraphic(UiIcon.of("back",13));next.getGraphic().setRotate(180);
        previous.setId("skin-history-previous");next.setId("skin-history-next");
        previous.getStyleClass().add("studio-tool");next.getStyleClass().add("studio-tool");
        previous.accessibleTextProperty().bind(Lang.bindingText("history.previous"));next.accessibleTextProperty().bind(Lang.bindingText("history.next"));
        previous.setOnAction(e->{offset=Math.max(0,offset-pageSize());render();});next.setOnAction(e->{offset+=pageSize();render();});
        tiles.setAlignment(Pos.CENTER);tiles.setMinWidth(0);HBox.setHgrow(tiles,Priority.ALWAYS);
        HBox row=new HBox(6,previous,tiles,next);row.setAlignment(Pos.CENTER);row.setMinWidth(0);
        status.setWrapText(true);status.getStyleClass().add("studio-gesture");status.setId("skin-history-status");
        Button clear=Lang.button("history.clear");clear.setId("skin-history-clear");clear.getStyleClass().add("home-text-button");clear.setOnAction(e->{if(onClear!=null)onClear.run();});Region spacer=new Region();HBox.setHgrow(spacer,Priority.ALWAYS);HBox heading=new HBox(8,title,spacer,clear);heading.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(heading,row,status);
        disableProperty().bind(editorBusy);
        tiles.disableProperty().bind(busy);busy.addListener((o,a,b)->controls());
        widthProperty().addListener((o,a,b)->{if((a.doubleValue()<300)!=(b.doubleValue()<300)&&!entries.isEmpty())render();});
        Lang.languageProperty().addListener((o,a,b)->{if(visible)refresh();});
        controls();
    }
    void account(String selected){generation++;uuid=selected;offset=0;entries=List.of();tiles.getChildren().clear();if(visible)refresh();}
    void showHistory(){visible=true;refresh();}
    void hideHistory(){visible=false;generation++;tiles.getChildren().clear();entries=List.of();busy.set(false);}
    void refresh(){
        controls();if(!visible||uuid==null){return;}int request=++generation;String target=uuid;busy.set(true);
        LauncherApp.invokeAsync(()->{try{var found=history.list(target);Platform.runLater(()->{if(request!=generation||!visible)return;entries=found;offset=Math.min(offset,Math.max(0,((entries.size()-1)/pageSize())*pageSize()));render();});}
        catch(Exception failure){Platform.runLater(()->{if(request!=generation)return;busy.set(false);status.setText(Lang.tr("history.error"));});}});
    }
    private void controls(){previous.setDisable(busy.get()||offset==0||entries.isEmpty());next.setDisable(busy.get()||offset+pageSize()>=entries.size());status.setText(Lang.tr(entries.isEmpty()?"history.empty":"history.hint"));}
    private void render(){
        int request=++generation;String target=uuid;if(!visible||target==null)return;tiles.getChildren().clear();controls();
        var page=List.copyOf(entries.subList(Math.min(offset,entries.size()),Math.min(offset+pageSize(),entries.size())));
        if(page.isEmpty()){busy.set(false);return;}busy.set(true);
        LauncherApp.invokeAsync(()->{
            List<Tile> loaded=new ArrayList<>();
            for(var entry:page){if(request!=generation||Thread.currentThread().isInterrupted())return;Image image=null;try{image=thumbnail(target,entry);}catch(Exception ignored){}loaded.add(new Tile(entry,image));}
            Platform.runLater(()->{if(request!=generation||!visible)return;busy.set(false);
                for(var tile:loaded){
                    var entry=tile.entry();Button button=new Button();button.getStyleClass().addAll("action-button","skin-history-card");button.setUserData(entry.id());button.setId("skin-history-"+entry.id());
                    ImageView image=new ImageView(tile.image());image.setFitWidth(58);image.setFitHeight(74);image.setPreserveRatio(true);image.setSmooth(false);
                    String label=entry.label().isBlank()?Lang.tr("history.saved"):entry.label();Label caption=new Label(label);caption.setMaxWidth(70);caption.setTextOverrun(OverrunStyle.ELLIPSIS);caption.getStyleClass().add("studio-gesture");
                    Label action=Lang.label("history.select");action.getStyleClass().add("skin-history-select");VBox graphic=new VBox(3,image,caption,action);graphic.setAlignment(Pos.CENTER);button.setGraphic(graphic);
                    button.setAccessibleText(Lang.tr("history.selectNamed",label));Hints.set(button,new Tooltip(label+" · "+Lang.tr(entry.model()==MinecraftSkinService.Model.SLIM?"studio.slim":"studio.classic")));
                    button.setDisable(tile.image()==null);button.setOnAction(e->select.accept(entry));tiles.getChildren().add(button);
                }
            });
        });
    }
    private Image thumbnail(String account,SkinHistory.Entry entry)throws Exception{
        Path path=history.thumbnailPath(account,entry);
        if(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)&&Files.size(path)<64*1024){
            try(var in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){byte[] png=in.readNBytes(64*1024);if(png.length>=24&&png[0]==(byte)137&&png[1]==80&&java.nio.ByteBuffer.wrap(png,16,8).getInt()==72&&java.nio.ByteBuffer.wrap(png,20,4).getInt()==88){Image cached=new Image(new ByteArrayInputStream(png));if(!cached.isError())return cached;}}
        }
        var skin=history.resolve(account,entry,false).file();Image texture=new Image(new ByteArrayInputStream(skin.preview()));int[] pixels=new int[4096];texture.getPixelReader().getPixels(0,0,64,64,PixelFormat.getIntArgbInstance(),pixels,0,64);
        int[] frame=new SkinRasterizer(pixels,entry.model()==MinecraftSkinService.Model.SLIM,72,88).render();var image=new java.awt.image.BufferedImage(72,88,java.awt.image.BufferedImage.TYPE_INT_ARGB);image.setRGB(0,0,72,88,frame,0,72);var bytes=new ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",bytes);byte[] png=bytes.toByteArray();history.cacheThumbnail(account,entry,png);return new Image(new ByteArrayInputStream(png));
    }
}
