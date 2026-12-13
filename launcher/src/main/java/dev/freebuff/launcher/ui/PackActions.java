package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.modpack.*;
import dev.freebuff.launcher.modrinth.ModHistory;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import java.nio.file.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** User-triggered archive operations. File work stays off the UI thread. */
public final class PackActions {
    private final LauncherApp app;private final ModpackManager manager;private final StackPane layer;
    private final Consumer<String> status;private final Runnable refresh;
    private final PackArchives archives;private boolean working;
    public PackActions(LauncherApp app,ModpackManager manager,StackPane layer,Consumer<String> status,Runnable refresh){
        this.app=app;this.manager=manager;this.layer=layer;this.status=status;this.refresh=refresh;archives=new PackArchives(manager);
    }
    public MenuButton menu(Modpack pack){
        MenuButton menu=new MenuButton();menu.textProperty().bind(Lang.bindingText("ux.manage"));menu.getStyleClass().add("pack-actions");menu.setGraphic(UiIcon.of("more",18));
        item(menu,"modpacks.rename",()->rename(pack));
        item(menu,"packmanage.files",()->openFolder(pack,""));
        item(menu,"packmanage.worlds",()->openFolder(pack,"saves"));
        item(menu,"packmanage.logs",()->openFolder(pack,"logs"));
        item(menu,"packmanage.share",()->share(pack));
        item(menu,pack.pinned?"ux.unpin":"ux.pin",()->{manager.pin(pack);refresh.run();});
        item(menu,"ux.duplicate",()->name(Lang.tr("ux.duplicate"),pack.name+" "+Lang.tr("ux.copySuffix"),value->task(pack,()->archives.duplicate(pack,value))));
        item(menu,"ux.export",()->share(pack));
        item(menu,"ux.backup",()->task(pack,()->archives.backup(pack)));
        item(menu,"ux.restore",()->importFile(true,pack));
        item(menu,"ux.undoInstall",()->task(pack,()->{new ModHistory(manager.paths()).undo(pack);return null;}));
        return menu;
    }
    public void rename(Modpack pack){
        if(!idle(pack))return;
        new RenameModpackDialog(manager,layer,app.workers()).show(pack,p->{refresh.run();});
    }
    public Node shortcuts(Modpack pack){
        var bar=new javafx.scene.layout.FlowPane(8,8);
        bar.getStyleClass().add("pack-shortcuts");
        String[][] actions={{"files","folder"},{"worlds","world"},{"logs","terminal"},{"share","share"}};
        for(var action:actions){
            Button button=Lang.button("packmanage."+action[0]);button.setId("pack-"+action[0]);
            button.setGraphic(UiIcon.of(action[1],17));button.getStyleClass().addAll("action-button","pack-shortcut");
            button.setOnAction(e->{if(action[0].equals("share"))share(pack);else openFolder(pack,switch(action[0]){case "worlds"->"saves";case "logs"->"logs";default->"";});});
            bar.getChildren().add(button);
        }
        return bar;
    }
    public void openFolder(Modpack pack,String subfolder){
        if(working){status.accept(Lang.tr("ux.working"));return;}
        if(!java.util.Set.of("","saves","logs").contains(subfolder))throw new IllegalArgumentException("Unknown pack folder");
        app.workers().submit(()->{
            try{Path path=folderPath(pack,subfolder);dev.freebuff.launcher.util.DesktopIntegration.open(path);
                Platform.runLater(()->status.accept(""));
            }catch(Exception failure){Platform.runLater(()->status.accept(Lang.tr("packmanage.folderFailed")));}
        });
    }
    Path folderPath(Modpack pack,String subfolder)throws java.io.IOException{
        if(!java.util.Set.of("","saves","logs").contains(subfolder))throw new java.io.IOException("packmanage.folderFailed");
        Path root=manager.paths().modpacksDir().toRealPath();
        Path packRoot=manager.paths().modpackDir(pack.name).toRealPath();
        if(!packRoot.startsWith(root)||packRoot.equals(root))throw new java.io.IOException("packmanage.folderFailed");
        Path selected=subfolder.isEmpty()?packRoot:packRoot.resolve(subfolder);
        if(Files.exists(selected,LinkOption.NOFOLLOW_LINKS)&&(!selected.toRealPath().startsWith(packRoot)||!Files.isDirectory(selected)))throw new java.io.IOException("packmanage.folderFailed");
        Files.createDirectories(selected);return selected;
    }
    private void share(Modpack pack){
        if(!idle(pack))return;
        Label hint=Lang.label("packmanage.shareHint");hint.setWrapText(true);
        var dialog=new OverlayDialogs.Overlay().compact().header(Lang.tr("packmanage.share"),pack.name).row(hint);
        dialog.setId("pack-share-overlay");dialog.addButton(Lang.tr("common.cancel"),false,null);
        dialog.addButton(Lang.tr("ux.export"),true,()->{
            if(!idle(pack))return;FileChooser chooser=chooser("ux.export");
            chooser.setInitialFileName(dev.freebuff.launcher.config.LauncherPaths.sanitize(pack.name)+".centuria.zip");
            var file=chooser.showSaveDialog(layer.getScene().getWindow());
            if(file!=null)task(pack,()->{archives.exportPack(pack,file.toPath());return file.toPath();});
        });dialog.show(layer);
    }
    private void item(MenuButton menu,String key,Runnable action){MenuItem item=new MenuItem();String icon=switch(key){case "modpacks.rename"->"edit";case "packmanage.files"->"folder";case "packmanage.worlds"->"world";case "packmanage.logs"->"terminal";case "packmanage.share"->"share";case "ux.pin"->"pin";case "ux.unpin"->"unpin";case "ux.duplicate"->"copy";case "ux.export"->"export";case "ux.backup"->"backup";case "ux.restore"->"restore";case "ux.undoInstall"->"undo";default->throw new IllegalArgumentException("Unknown pack action");};item.setGraphic(UiIcon.of(icon,16));item.textProperty().bind(Lang.bindingText(key));item.setOnAction(e->action.run());menu.getItems().add(item);}
    private boolean idle(Modpack pack){if(working){status.accept(Lang.tr("ux.working"));return false;}if(pack!=null&&(pack.busy||pack.sessionStart>0)){status.accept(Lang.tr("ux.closeGame"));return false;}return true;}
    public void importFile(boolean restore,Modpack pack){
        if(!idle(pack))return;FileChooser chooser=chooser(restore?"ux.restore":"ux.import");
        Path backups=manager.paths().root().resolve("backups");if(pack!=null)backups=backups.resolve(pack.storageId());
        if(restore&&Files.isDirectory(backups))chooser.setInitialDirectory(backups.toFile());
        var file=chooser.showOpenDialog(layer.getScene().getWindow());if(file==null)return;
        if(!restore){inspectImport(file.toPath());return;}
        String initial=file.getName().replaceFirst("(?i)(\\.centuria)?\\.zip$","");
        name(Lang.tr(restore?"ux.restore":"ux.import"),initial,value->task(null,()->archives.importPack(file.toPath(),value)));
    }
    private FileChooser chooser(String key){var chooser=new FileChooser();chooser.setTitle(Lang.tr(key));if(key.equals("ux.import")){chooser.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("Modpacks (*.mrpack, *.zip)","*.mrpack","*.zip"),new FileChooser.ExtensionFilter("Modrinth (*.mrpack)","*.mrpack"),new FileChooser.ExtensionFilter("Centuria (*.zip)","*.zip"));}else chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Centuria (*.zip)","*.zip"));return chooser;}
    private void inspectImport(Path archive){
        if(working)return;working=true;status.accept(Lang.tr("mrpack.reading"));
        app.workers().submit(()->{try{
            MrpackImporter.Plan plan=MrpackImporter.isMrpack(archive)?new MrpackImporter(manager).inspect(archive):null;
            if(plan==null&&archive.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".mrpack"))throw new java.io.IOException("mrpack.invalid");
            Platform.runLater(()->{working=false;status.accept("");if(plan!=null)reviewMrpack(plan);else name(Lang.tr("ux.import"),archive.getFileName().toString().replaceFirst("(?i)(\\.centuria)?\\.zip$",""),value->task(null,()->archives.importPack(archive,value)));});
        }catch(Exception failure){Platform.runLater(()->{working=false;error(failure);});}});
    }
    private void reviewMrpack(MrpackImporter.Plan plan){
        TextField field=new TextField(plan.name());field.setId("mrpack-name");Lang.bindPrompt(field,"install.name");
        Label summary=Lang.label("mrpack.summary",plan.minecraft(),plan.loader()+" "+plan.fabric(),plan.required(),plan.optional().size());summary.setWrapText(true);summary.getStyleClass().add("empty-hint");
        java.util.Map<String,javafx.beans.property.BooleanProperty> choices=new java.util.LinkedHashMap<>();
        for(var file:plan.optional())choices.put(file.path(),new javafx.beans.property.SimpleBooleanProperty(true));
        Label optionalHint=Lang.label("mrpack.optionalHint");optionalHint.setWrapText(true);optionalHint.getStyleClass().add("empty-hint");
        ListView<MrpackImporter.FileSpec> list=new ListView<>();list.getItems().setAll(plan.optional());list.getStyleClass().add("mrpack-options");list.setMinHeight(0);list.setPrefHeight(Math.min(190,plan.optional().size()*44+12));list.setMaxHeight(190);
        list.setCellFactory(v->new ListCell<>(){
            final CheckBox choice=new CheckBox();javafx.beans.property.BooleanProperty model;
            {choice.setWrapText(true);choice.setMinWidth(0);choice.prefWidthProperty().bind(widthProperty().subtract(20));choice.getStyleClass().add("mrpack-optional");}
            @Override protected void updateItem(MrpackImporter.FileSpec file,boolean empty){super.updateItem(file,empty);if(model!=null)choice.selectedProperty().unbindBidirectional(model);model=null;setText(null);setGraphic(empty?null:choice);if(!empty){choice.setText(file.path());choice.setUserData(file.path());model=choices.get(file.path());choice.selectedProperty().bindBidirectional(model);}}
        });
        VBox options=new VBox(8,optionalHint,list);options.setManaged(!choices.isEmpty());options.setVisible(options.isManaged());
        Label error=new Label();error.getStyleClass().add("form-error");error.setWrapText(true);
        var dialog=new OverlayDialogs.Overlay().compact().header(Lang.tr("mrpack.importTitle"),plan.name()).row(summary).row(field).content(options).row(error);
        dialog.addButton(Lang.tr("common.cancel"),false,null);
        dialog.addButton(Lang.tr("ux.import"),true,()->{String value=field.getText().trim();if(value.isBlank()){error.setText(Lang.tr("error.emptyName"));return false;}if(java.nio.file.Files.exists(manager.paths().modpackDir(value))||manager.byName(value)!=null){error.setText(Lang.tr("error.duplicateName"));return false;}return true;},()->{
            var selected=choices.entrySet().stream().filter(e->e.getValue().get()).map(java.util.Map.Entry::getKey).collect(java.util.stream.Collectors.toUnmodifiableSet());
            task(null,()->new MrpackImporter(manager).importPack(plan,field.getText().trim(),selected,(done,total)->Platform.runLater(()->status.accept(Lang.tr("mrpack.progress",done,total)))));
        });dialog.show(layer);
    }
    private void name(String title,String initial,Consumer<String> accept){
        if(working)return;TextField field=new TextField(initial);Lang.bindPrompt(field,"install.name");Label error=new Label();error.getStyleClass().add("form-error");
        Label hint=Lang.label("ux.restoreHint");hint.setWrapText(true);
        var dialog=new OverlayDialogs.Overlay().header(title,"").content(field).row(hint).row(error);
        dialog.addButton(Lang.tr("common.cancel"),false,null);
        dialog.addButton(Lang.tr("ux.continue"),true,()->{
            String value=field.getText().trim();
            if(value.isEmpty()){error.setText(Lang.tr("error.emptyName"));return false;}
            if(Files.exists(manager.paths().modpackDir(value))){error.setText(Lang.tr("error.duplicateName"));return false;}
            return true;
        },()->accept.accept(field.getText().trim()));dialog.show(layer);
    }
    private void task(Modpack pack,Callable<Object> work){
        if(!idle(pack))return;working=true;status.accept(Lang.tr("ux.working"));
        app.workers().submit(()->{
            try {Object result=work.call();Platform.runLater(()->{
                try{
                    if(result instanceof Modpack imported)manager.registerImported(imported);
                    else if(pack!=null)manager.refreshMods(pack);
                    status.accept(result instanceof Path path?Lang.tr("ux.saved",path):Lang.tr("ux.operationDone"));refresh.run();
                }catch(Exception failure){error(failure);}finally{working=false;}
            });}
            catch(Exception failure){Platform.runLater(()->{working=false;error(failure);});}
        });
    }
    private void error(Exception failure){org.slf4j.LoggerFactory.getLogger(PackActions.class).warn("Pack operation failed",failure);String key=String.valueOf(failure.getMessage());status.accept(Lang.tr(key.startsWith("ux.")||key.startsWith("error.")||key.startsWith("mrpack.")?key:"ux.failure.generic"));}
}
