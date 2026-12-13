package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.modpack.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Local launcher migration. All disk/database/copy work stays on workers. */
final class ModrinthMigration {
    private final LauncherApp app;private final ModpackManager manager;private final StackPane layer;private final Runnable refresh;
    private final LauncherImportService importer;private boolean working;private Future<?> job;
    ModrinthMigration(LauncherApp app,ModpackManager manager,StackPane layer,Runnable refresh){this.app=app;this.manager=manager;this.layer=layer;this.refresh=refresh;this.importer=new LauncherImportService(manager);}
    void automatic(){scan(LauncherImportService.defaultRoots(),true);}
    void open(){scan(LauncherImportService.defaultRoots(),false);}
    private Path notice(){return manager.paths().root().resolve("modrinth-migration-seen.txt");}
    private void scan(List<Path> roots,boolean automatic){
        if(working)return;working=true;
        Label label=Lang.label("migration.scanning");var progress=new OverlayDialogs.Overlay().compact().header(Lang.tr("migration.title"),"").row(label);
        if(!automatic){progress.show(layer);progress.busy(true);}
        job=app.workers().submit(()->{
            var result=importer.scan(roots);Set<String> seen=new HashSet<>();try{if(Files.isRegularFile(notice()))seen.addAll(Files.readAllLines(notice()));}catch(Exception ignored){}
            List<LauncherImportService.Instance> available=result.instances().stream().filter(i->!importer.alreadyImported(i)).filter(i->!automatic||!seen.contains(i.sourceId())).toList();
            Platform.runLater(()->{
                working=false;if(!automatic)progress.dismiss();
                if(automatic&&(available.isEmpty()||layer.getChildren().size()>1))return;
                review(available,result.unreadableRoots());
                if(automatic){available.forEach(i->seen.add(i.sourceId()));app.workers().submit(()->{try{Files.write(notice(),seen);}catch(Exception ignored){}});}
            });
        });
    }
    private void review(List<LauncherImportService.Instance> entries,int failures){
        VBox rows=new VBox(10);Map<LauncherImportService.Instance,CheckBox> choices=new LinkedHashMap<>();
        for(var instance:entries){
            CheckBox choice=new CheckBox(instance.launcher()+" · "+instance.name()+"\nMinecraft "+instance.minecraft()+" · "+instance.loader()+" "+instance.loaderVersion());
            choice.setWrapText(true);choice.setMinWidth(0);choice.setMaxWidth(Double.MAX_VALUE);choice.setSelected(instance.supported());choice.setDisable(!instance.supported());
            Label source=new Label(instance.directory().toString());source.setWrapText(true);source.setMinWidth(0);source.getStyleClass().add("empty-hint");
            VBox row=new VBox(4,choice,source);row.setMinWidth(0);
            row.getChildren().add(LoaderBadge.of(instance.loader()));
            if("vanilla".equals(instance.loader())){Label note=Lang.label("migration.vanilla");note.setWrapText(true);note.getStyleClass().add("empty-hint");row.getChildren().add(note);}
            if(instance.supported()&&!Set.of("fabric","vanilla").contains(instance.loader())){Label note=Lang.label("migration.loaderFeatures");note.setWrapText(true);note.getStyleClass().add("empty-hint");row.getChildren().add(note);}
            if(instance.clientDataOnly()){Label note=Lang.label("migration.clientDataOnly");note.setWrapText(true);note.getStyleClass().add("empty-hint");row.getChildren().add(note);}
            if(!instance.supported()){Label reason=Lang.label(dev.freebuff.launcher.game.ModLoaderResolver.supported(instance.loader())?"migration.incomplete":"migration.unsupported");reason.setWrapText(true);reason.getStyleClass().add("empty-hint");row.getChildren().add(reason);}
            rows.getChildren().add(row);choices.put(instance,choice);
        }
        if(entries.isEmpty()){Label none=Lang.label("migration.empty");none.setWrapText(true);rows.getChildren().add(none);}
        if(failures>0){Label warning=Lang.label("migration.unreadable",failures);warning.setWrapText(true);rows.getChildren().add(warning);}
        rows.setMinWidth(0);
        ScrollPane scroll=new ScrollPane(rows);scroll.setMinWidth(0);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);scroll.setPrefHeight(Math.min(300,Math.max(80,entries.size()*100)));scroll.getStyleClass().add("card-scroller");
        Label hint=Lang.label("migration.hint");hint.setWrapText(true);hint.getStyleClass().add("empty-hint");
        Label error=new Label();error.setWrapText(true);error.getStyleClass().add("form-error");
        var dialog=new OverlayDialogs.Overlay().compact().header(Lang.tr("migration.title"),Lang.tr("migration.subtitle")).row(hint).content(scroll).row(error);
        dialog.getStyleClass().add("modrinth-migration");
        dialog.addButton(Lang.tr("common.cancel"),false,null);
        dialog.addButton(Lang.tr("migration.chooseFolder"),false,this::chooseFolder);
        if(entries.stream().anyMatch(LauncherImportService.Instance::supported))dialog.addButton(Lang.tr("migration.import"),true,()->{
            if(choices.entrySet().stream().noneMatch(e->e.getValue().isSelected()&&!e.getValue().isDisabled())){error.setText(Lang.tr("migration.select"));return false;}return true;
        },()->copy(choices.entrySet().stream().filter(e->e.getValue().isSelected()&&!e.getValue().isDisabled()).map(Map.Entry::getKey).toList()));
        dialog.show(layer);
    }
    private void chooseFolder(){DirectoryChooser chooser=new DirectoryChooser();chooser.setTitle(Lang.tr("migration.chooseFolder"));var chosen=chooser.showDialog(layer.getScene().getWindow());if(chosen!=null){Path path=chosen.toPath();scan(List.of(path),false);}}
    private void copy(List<LauncherImportService.Instance> selected){
        if(working)return;working=true;
        Label label=new Label(Lang.tr("migration.copying"));label.setWrapText(true);Label detail=new Label();detail.setWrapText(true);
        var dialog=new OverlayDialogs.Overlay().compact().header(Lang.tr("migration.title"),"").row(label).row(detail);
        var cancelled=new java.util.concurrent.atomic.AtomicBoolean();
        var worker=new java.util.concurrent.atomic.AtomicReference<Thread>();
        dialog.addButton(Lang.tr("common.cancel"),false,()->{cancelled.set(true);Thread thread=worker.get();if(thread!=null)thread.interrupt();return false;},null);
        dialog.show(layer);dialog.busy(true,false);
        job=app.workers().submit(()->{
            worker.set(Thread.currentThread());if(cancelled.get())Thread.currentThread().interrupt();
            int success=0;List<String> failures=new ArrayList<>();
            for(var instance:selected){
                if(Thread.currentThread().isInterrupted())break;
                try{
                    Platform.runLater(()->label.setText(instance.name()));
                    var latest=new FxLatest<String>(detail::setText);
                    Modpack pack=importer.copy(instance,latest::submit);
                    CompletableFuture<Void> commit=new CompletableFuture<>();
                    Platform.runLater(()->{
                        try{manager.registerImported(pack);}catch(Throwable failure){commit.completeExceptionally(failure);return;}
                        commit.complete(null);
                        try{refresh.run();}catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(ModrinthMigration.class).warn("Could not refresh imported pack views");}
                    });
                    try{commit.join();success++;}catch(Exception failure){ModrinthAppImporter.removeTree(manager.paths().modpackDir(pack.name));throw failure;}
                }catch(Exception failure){String key=failure.getMessage();failures.add(instance.name()+": "+Lang.tr(key!=null&&key.startsWith("migration.")?key:"migration.failed"));}
            }
            worker.set(null);
            int completed=success;Platform.runLater(()->{working=false;dialog.dismiss();Label summary=new Label((cancelled.get()?Lang.tr("migration.cancelled")+"\n":"")+Lang.tr("migration.done",completed));summary.setWrapText(true);var result=new OverlayDialogs.Overlay().compact().header(Lang.tr("migration.title"),"").row(summary);
                if(!failures.isEmpty()){Label errors=new Label(String.join("\n",failures));errors.setWrapText(true);ScrollPane pane=new ScrollPane(errors);pane.setFitToWidth(true);pane.setMaxHeight(200);result.content(pane);}
                result.addButton(Lang.tr("common.ok"),true,null);result.show(layer);
            });
        });
    }
}
