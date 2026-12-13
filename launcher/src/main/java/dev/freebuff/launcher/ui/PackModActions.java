package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.modpack.*;
import dev.freebuff.launcher.modrinth.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.Set;
import java.util.function.Consumer;

/** User-triggered checks only. No update traffic while opening or scrolling the pack. */
final class PackModActions {
    private final LauncherApp app;private final ModpackManager manager;private final ModUpdates updates;private final PackMods mods;
    private final StackPane layer;private final Consumer<String> status;private final Consumer<Boolean> busyState;private final Runnable refresh;
    private boolean busy;
    PackModActions(LauncherApp app,ModpackManager manager,ModrinthService service,StackPane layer,Consumer<String> status,Consumer<Boolean> busyState,Runnable refresh){
        this.app=app;this.manager=manager;this.updates=new ModUpdates(manager,service);mods=new PackMods(manager);
        this.layer=layer;this.status=status;this.busyState=busyState;this.refresh=refresh;
    }
    private boolean begin(Modpack pack,String text){
        if(busy||pack.operation.get()){status.accept(Lang.tr("ux.working"));return false;}
        if(pack.busy||pack.sessionStart>0){status.accept(Lang.tr("ux.closeGame"));return false;}
        busy=true;busyState.accept(true);status.accept(text);return true;
    }
    private void finish(){busy=false;busyState.accept(false);refresh.run();}
    private void failure(Exception failure){
        String message=failure instanceof PackMods.Failure f?Lang.tr(f.key,f.detail):Lang.tr(LaunchService.failureKey(failure));
        if(!(failure instanceof PackMods.Failure)&&String.valueOf(failure.getMessage()).startsWith("HTTP "))message=Lang.tr("modops.serviceFailed");
        status.accept(message);
    }
    public void toggle(Modpack pack,String key){
        if(!begin(pack,Lang.tr("ux.working")))return;
        app.workers().submit(()->{try{mods.toggle(pack,key);Platform.runLater(()->{status.accept(Lang.tr("modops.stateSaved"));finish();});}
            catch(Exception failure){Platform.runLater(()->{failure(failure);finish();});}});
    }
    public void setEnabled(Modpack pack,Set<String> selection,boolean enabled,Consumer<Set<String>> applied){
        Set<String> snapshot=Set.copyOf(selection);if(snapshot.isEmpty())return;
        if(!begin(pack,Lang.tr("ux.working")))return;
        app.workers().submit(()->{
            try{Set<String> result=mods.setEnabled(pack,snapshot,enabled);Platform.runLater(()->{
                applied.accept(result);status.accept(Lang.tr("modselect.applied",snapshot.size()));finish();
            });}catch(Exception failure){Platform.runLater(()->{failure(failure);finish();});}
        });
    }
    public void remove(Modpack pack,String key){
        if(!begin(pack,Lang.tr("ux.working")))return;
        app.workers().submit(()->{try{mods.remove(pack,key);Platform.runLater(()->{status.accept(Lang.tr("modops.removed"));finish();});}
            catch(Exception failure){Platform.runLater(()->{failure(failure);finish();});}});
    }
    public void check(Modpack pack,String key){
        if(!begin(pack,Lang.tr("modops.checking")))return;
        app.workers().submit(()->{try{
            ModUpdates.Plan plan=updates.plan(pack,key==null?null:Set.of(key));
            Platform.runLater(()->{finish();
                if(plan.changes().isEmpty())status.accept(Lang.tr(plan.unknown()>0?"modops.unknownOnly":"modops.upToDate",plan.unknown()));
                else {status.accept("");review(pack,plan);}
            });
        }catch(Exception failure){Platform.runLater(()->{failure(failure);finish();});}});
    }
    private void review(Modpack pack,ModUpdates.Plan plan){
        Label hint=Lang.label("modops.reviewHint",plan.changes().size());hint.setWrapText(true);hint.getStyleClass().add("empty-hint");
        ListView<ModUpdates.Change> list=new ListView<>();list.getItems().setAll(plan.changes());list.getStyleClass().add("mod-update-review");
        list.setPrefHeight(Math.min(260,plan.changes().size()*68+10));list.setMinHeight(70);list.setMaxHeight(260);
        list.setCellFactory(v->new ListCell<>(){
            @Override protected void updateItem(ModUpdates.Change change,boolean empty){
                super.updateItem(change,empty);setText(null);
                if(empty||change==null){setGraphic(null);return;}
                Label name=new Label(change.title());name.getStyleClass().add("installed-mod-name");name.setWrapText(true);
                Label version=new Label((change.from().isBlank()?Lang.tr("modops.dependency"):change.from())+" → "+change.to()+"  ·  "+Lang.tr(change.enabled()?"modops.enabled":"modops.disabled"));
                version.getStyleClass().add("installed-mod-sub");version.setWrapText(true);VBox row=new VBox(5,name,version);row.prefWidthProperty().bind(widthProperty().subtract(28));setGraphic(row);
            }
        });
        var dialog=new OverlayDialogs.Overlay().compact().header(Lang.tr("modops.reviewTitle"),pack.name).row(hint).row(list);
        dialog.setId("mod-update-overlay");
        if(plan.unknown()>0){Label unknown=Lang.label("modops.skipped",plan.unknown());unknown.setWrapText(true);unknown.getStyleClass().add("empty-hint");dialog.row(unknown);}
        dialog.addButton(Lang.tr("common.cancel"),false,null);
        dialog.addButton(Lang.tr("modops.apply"),true,()->apply(pack,plan));dialog.show(layer);
    }
    private void apply(Modpack pack,ModUpdates.Plan plan){
        if(!begin(pack,Lang.tr("modops.downloading",0)))return;
        var last=new java.util.concurrent.atomic.AtomicLong();
        app.workers().submit(()->{
            try{updates.apply(pack,plan,bytes->{long now=System.nanoTime();if(now-last.get()<100_000_000L)return;last.set(now);int percent=plan.bytes()==0?0:(int)Math.min(100,bytes*100/plan.bytes());Platform.runLater(()->status.accept(Lang.tr("modops.downloading",percent)));},()->Platform.runLater(()->status.accept(Lang.tr("modops.applying"))));
                Platform.runLater(()->{status.accept(Lang.tr("modops.updated",plan.changes().size()));finish();});
            }catch(Exception failure){Platform.runLater(()->{failure(failure);finish();});}
        });
    }
}
