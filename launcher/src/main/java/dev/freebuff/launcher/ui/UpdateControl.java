package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.config.LauncherPaths;
import dev.freebuff.launcher.update.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.nio.file.*;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** Startup check stays off the FX thread; installation requires the explicit restart button. */
final class UpdateControl extends VBox {
    private final Label status=new Label();
    private final Button action=Lang.button("clientUpdate.check");
    private final LauncherPaths paths;
    private final Optional<UpdateService.Installation> installation=UpdateService.Installation.current();
    private UpdateService.Release available;
    private boolean busy;
    private final java.util.function.BooleanSupplier otherBusy;
    private final java.util.function.Consumer<Boolean> lockControls;
    UpdateControl(LauncherPaths paths,java.util.function.BooleanSupplier otherBusy,java.util.function.Consumer<Boolean> lockControls){
        super(6);this.paths=paths;this.otherBusy=otherBusy;this.lockControls=lockControls;setId("client-update-control");getStyleClass().add("client-update-card");
        status.setWrapText(true);status.getStyleClass().add("support-note");status.setId("client-update-status");
        action.setMaxWidth(Double.MAX_VALUE);action.getStyleClass().add("action-button");action.setId("client-update-action");
        action.setOnAction(e->{if(available==null)check();else install();});getChildren().addAll(status,action);
        status.setText(Lang.tr("clientUpdate.current",UpdateService.currentVersion()));
        Platform.runLater(this::check);
    }
    private void check(){
        if(busy)return;busy=true;action.setDisable(true);status.setText(Lang.tr("clientUpdate.checking"));
        LauncherApp.invokeAsync(()->{
            try{
                String platform=installation.map(UpdateService.Installation::platform).orElse(System.getProperty("os.name","").startsWith("Windows")?"windows-x86_64":"linux-x86_64");
                var release=new UpdateService().check(UpdateService.currentVersion(),platform);
                Platform.runLater(()->{
                    available=release.orElse(null);busy=false;action.setDisable(false);
                    status.setText(available==null?Lang.tr("clientUpdate.current",UpdateService.currentVersion()):Lang.tr("clientUpdate.available",available.version()));
                    Lang.bind(action,available==null?"clientUpdate.check":installation.isPresent()?"clientUpdate.install":"clientUpdate.openRelease");
                    if(Files.isRegularFile(paths.root().resolve("update-result.properties")))try{
                        var p=new java.util.Properties();try(var in=Files.newInputStream(paths.root().resolve("update-result.properties"))){p.load(in);}
                        if("failed".equals(p.getProperty("state")))status.setText(Lang.tr("clientUpdate.recovered"));
                    }catch(Exception ignored){}
                });
            }catch(Exception unavailable){Platform.runLater(()->{busy=false;action.setDisable(false);status.setText(Lang.tr("clientUpdate.offline"));Lang.bind(action,"clientUpdate.check");});}
        });
    }
    private void install(){
        if(busy)return;
        if(installation.isEmpty()){
            try{dev.freebuff.launcher.util.DesktopIntegration.browse(java.net.URI.create(UpdateService.RELEASES+"/tag/v"+available.version()));}catch(Exception ignored){}
            return;
        }
        if(otherBusy.getAsBoolean()||!UpdateGate.beginUpdate()){status.setText(Lang.tr("clientUpdate.closeGame"));return;}
        busy=true;lockControls.accept(true);action.setDisable(true);status.setText(Lang.tr("clientUpdate.downloading",0));
        UpdateService.Release release=available;AtomicLong bytes=new AtomicLong(),last=new AtomicLong();
        LauncherApp.invokeAsync(()->{
            Path plan=null;
            try{
                plan=new UpdateService().prepare(release,installation.get(),paths.root(),n->{long count=bytes.addAndGet(n),now=System.nanoTime();if(now-last.get()>150_000_000L){last.set(now);Platform.runLater(()->status.setText(Lang.tr("clientUpdate.downloading",Math.min(100,count*100/release.size()))));}});
                Platform.runLater(()->status.setText(Lang.tr("clientUpdate.restarting")));
                UpdateService.launchHelper(plan);
                Platform.runLater(Platform::exit);
            }catch(Exception failed){
                UpdateGate.cancelUpdate();Platform.runLater(()->{busy=false;lockControls.accept(false);action.setDisable(false);status.setText(Lang.tr("clientUpdate.failed"));});
            }
        });
    }
}
