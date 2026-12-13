package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.modpack.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** A themed in-app form. Directory work runs on the application worker. */
public final class RenameModpackDialog {
    private final ModpackManager manager;
    private final StackPane layer;
    private final Executor worker;
    public RenameModpackDialog(ModpackManager manager, StackPane layer, Executor worker){
        this.manager=manager;this.layer=layer;this.worker=worker;
    }
    public void show(Modpack pack, Consumer<Modpack> renamed){
        TextField name=new TextField(pack.name);name.setId("rename-pack-name");
        Lang.bindPrompt(name,"modpacks.name");
        Label caption=Lang.label("modpacks.name");caption.setLabelFor(name);
        Label error=new Label();error.setId("rename-pack-error");error.getStyleClass().add("form-error");error.setWrapText(true);
        error.managedProperty().bind(error.textProperty().isNotEmpty());error.visibleProperty().bind(error.managedProperty());
        var art=UiIcon.of("edit",28);art.getStyleClass().add("pack-rename-art");
        var dialog=new OverlayDialogs.Overlay().compact().header(Lang.tr("modpacks.rename"),pack.name)
                .row(art).row(caption).row(name).row(error);
        dialog.setId("rename-pack-overlay");
        dialog.addButton(Lang.tr("common.cancel"),false,null);
        dialog.addButton(Lang.tr("accounts.save"),true,()->{
            String value=name.getText().trim();error.setText("");
            if(value.isBlank()){error.setText(Lang.tr("error.emptyName"));return false;}
            if(pack.busy||pack.sessionStart>0||pack.operation.get()){error.setText(Lang.tr("ux.closeGame"));return false;}
            if(manager.modpacks().stream().anyMatch(p->p!=pack&&manager.paths().modpackDir(p.name).equals(manager.paths().modpackDir(value)))
                    ||(!manager.paths().modpackDir(value).equals(manager.paths().modpackDir(pack.name))
                    &&java.nio.file.Files.exists(manager.paths().modpackDir(value)))){
                error.setText(Lang.tr("error.duplicateName"));return false;
            }
            dialog.busy(true);
            try{worker.execute(()->{
                try{manager.rename(pack,value);Platform.runLater(()->{dialog.dismiss();renamed.accept(pack);});}
                catch(Exception failure){Platform.runLater(()->{
                    dialog.busy(false);
                    String key=failure.getMessage();
                    error.setText(Lang.tr("error.emptyName".equals(key)||"error.duplicateName".equals(key)||"ux.closeGame".equals(key)?key:"packmanage.renameFailed"));
                });}
            });}catch(java.util.concurrent.RejectedExecutionException unavailable){dialog.busy(false);error.setText(Lang.tr("packmanage.renameFailed"));}
            return false;
        },null);
        dialog.show(layer);
        Button save=(Button)dialog.lookupAll(".button").stream().filter(n->n instanceof Button b&&b.getText().equals(Lang.tr("accounts.save"))).findFirst().orElseThrow();
        save.setDefaultButton(true);name.setOnAction(e->save.fire());
        Platform.runLater(()->{name.requestFocus();name.selectAll();});
    }
}
