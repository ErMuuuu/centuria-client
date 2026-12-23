package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.auth.AccountStore;
import dev.freebuff.launcher.config.*;
import dev.freebuff.launcher.modpack.*;
import dev.freebuff.launcher.support.SupportChecks;
import dev.freebuff.centuria.config.SettingsBackups;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Read-only health checks and explicitly selected local settings recovery. */
final class SupportView extends VBox {
 private final LauncherApp app;private final LauncherPaths paths;private final SettingsStore settings;private final AccountStore accounts;private final ModpackManager packs;
 private final ComboBox<Modpack> pack=new ComboBox<>();private final ComboBox<String> component=new ComboBox<>();private final ListView<Path> history=new ListView<>();
 private final VBox results=new VBox(10);private final Label status=new Label();private final Button refresh=Lang.button("support.refresh"),export=Lang.button("support.export"),backup=Lang.button("support.backup"),restore=Lang.button("support.restore");
 private SupportChecks.Report report;private boolean working;
 SupportView(LauncherApp app,LauncherPaths paths,SettingsStore settings,AccountStore accounts,ModpackManager packs){
  super(12);this.app=app;this.paths=paths;this.settings=settings;this.accounts=accounts;this.packs=packs;setPadding(new Insets(24));
  Label title=Lang.label("nav.support");title.getStyleClass().add("view-title");Label intro=Lang.label("support.intro");intro.setWrapText(true);intro.getStyleClass().add("empty-hint");
  pack.setItems(packs.modpacks());pack.setMaxWidth(Double.MAX_VALUE);pack.setId("support-pack");pack.setConverter(new StringConverter<>(){public String toString(Modpack p){return p==null?"":p.displayName();}public Modpack fromString(String s){return null;}});HBox.setHgrow(pack,Priority.ALWAYS);
  refresh.setId("support-refresh");export.setId("support-export");backup.setId("support-backup");restore.setId("support-restore");
  for(Button button:List.of(refresh,export,backup,restore)){button.getStyleClass().add("action-button");button.setMinWidth(Region.USE_PREF_SIZE);}
  VBox top=new VBox(10,pack,new HBox(8,refresh,export));

  Label heading=Lang.label("support.history");heading.getStyleClass().add("section-title");Label note=Lang.label("support.historyNote");note.setWrapText(true);note.getStyleClass().add("empty-hint");
  component.getItems().setAll("centuria-hud.json","centuria-crosshair.json","centuriafeatures.json","centuria-workbench.json","centuria-profiles.json");component.getSelectionModel().selectFirst();component.setMaxWidth(Double.MAX_VALUE);HBox.setHgrow(component,Priority.ALWAYS);translateComponents();
  history.getStyleClass().add("support-history");history.setPrefHeight(110);history.setMinHeight(65);history.setId("support-history");history.setCellFactory(list->new ListCell<>(){protected void updateItem(Path p,boolean empty){super.updateItem(p,empty);if(empty||p==null){setText(null);return;}try{long ms=Long.parseLong(p.getFileName().toString().split("-")[0]);setText(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss",Lang.locale()).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ms)));}catch(RuntimeException e){setText(Lang.tr("support.snapshot"));}}});
  VBox actions=new VBox(10,component,new HBox(8,backup,restore));status.setWrapText(true);status.setId("support-status");
  VBox page=new VBox(12,title,intro,top,results,heading,note,actions,history,status);page.setPadding(new Insets(24));ScrollPane scroll=new ScrollPane(page);scroll.getStyleClass().add("card-scroller");SmoothScroll.install(scroll);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);scroll.setMinSize(0,0);VBox.setVgrow(scroll,Priority.ALWAYS);setPadding(Insets.EMPTY);setMinSize(0,0);getChildren().add(scroll);
  refresh.setOnAction(e->refresh());pack.valueProperty().addListener((o,a,b)->refresh());component.valueProperty().addListener((o,a,b)->refresh());history.getSelectionModel().selectedItemProperty().addListener((o,a,b)->buttons());
  backup.setOnAction(e->recover(false));restore.setOnAction(e->recover(true));export.setOnAction(e->export());
  Lang.languageProperty().addListener((o,a,b)->{translateComponents();render();});buttons();
 }
 private void translateComponents(){component.setConverter(new StringConverter<>(){public String toString(String value){return value==null?"":Lang.tr("support.component."+value);}public String fromString(String value){return null;}});}
 void onShown(){if(pack.getValue()==null&&!pack.getItems().isEmpty())pack.getSelectionModel().selectFirst();else refresh();}
 private Path game(Modpack p){return p==null?null:paths.modpackDir(p.name);}
 private Path file(Modpack p,String name){return game(p).resolve("config").resolve(name);}
 private void buttons(){pack.setDisable(working);component.setDisable(working);refresh.setDisable(working);export.setDisable(working||report==null);Modpack p=pack.getValue();boolean locked=working||p==null||p.busy||p.sessionStart>0||p.operation.get();backup.setDisable(locked);restore.setDisable(locked||history.getSelectionModel().getSelectedItem()==null);}
 private void refresh(){refresh(null);}
 private void refresh(String completion){
  if(working)return;working=true;buttons();status.setText(Lang.tr("support.scanning"));Modpack selected=pack.getValue();String name=component.getValue();var active=accounts.active();boolean chosen=active!=null;boolean temporary=chosen&&accounts.auth().temporarySession(active.uuid);int heap=settings.memoryForLaunch().maximumMb();long ram=settings.detectedSystemMemoryBytes();
  app.workers().submit(()->{try{SupportChecks.Report checked=SupportChecks.inspect(paths.root(),game(selected),selected==null?null:selected.mcVersion,selected==null?null:selected.loader,ram,heap,chosen,temporary);List<Path> snapshots=selected==null||name==null?List.of():SettingsBackups.list(file(selected,name));Platform.runLater(()->{report=checked;history.getItems().setAll(snapshots);history.getSelectionModel().selectFirst();working=false;status.setText(Lang.tr(completion!=null?completion:snapshots.isEmpty()?"support.noHistory":"support.ready"));render();buttons();});}catch(Exception unavailable){Platform.runLater(()->{working=false;report=null;results.getChildren().clear();history.getItems().clear();status.setText(Lang.tr("support.checkFailed"));buttons();});}});
 }
 private void render(){
  results.getChildren().clear();if(report==null)return;
  for(SupportChecks.Check check:report.checks()){
   Label heading=new Label((check.level()==SupportChecks.Level.OK?"✓ ":check.level()==SupportChecks.Level.WARNING?"! ":"• ")+Lang.tr("support.check."+check.code()));heading.getStyleClass().add("section-title");Label detail=new Label(Lang.tr(check.detail(),check.values()));detail.setWrapText(true);detail.getStyleClass().add("empty-hint");VBox card=new VBox(5,heading,detail);card.setPadding(new Insets(12));card.getStyleClass().add("settings-card");results.getChildren().add(card);
  }
 }
 private void recover(boolean restoring){
  Modpack selected=pack.getValue();String name=component.getValue();Path snapshot=history.getSelectionModel().getSelectedItem();if(working||selected==null||name==null||restoring&&snapshot==null)return;
  if(selected.busy||selected.sessionStart>0||!selected.operation.compareAndSet(false,true)){status.setText(Lang.tr("ux.closeGame"));return;}
  working=true;buttons();status.setText(Lang.tr("support.working"));
  app.workers().submit(()->{try{Path target=file(selected,name);if(restoring)SettingsBackups.restore(target,snapshot);else SettingsBackups.snapshot(target);List<Path> snapshots=SettingsBackups.list(target);Platform.runLater(()->{selected.operation.set(false);working=false;refresh(restoring?"support.restored":snapshots.isEmpty()?"support.noSettings":"support.backedUp");});}catch(Exception failure){Platform.runLater(()->{selected.operation.set(false);working=false;status.setText(Lang.tr("support.recoveryFailed"));buttons();});}});
 }
 private void export(){
  if(working||report==null)return;FileChooser chooser=new FileChooser();chooser.setTitle(Lang.tr("support.export"));chooser.setInitialFileName("Centuria-diagnostics.txt");chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text","*.txt"));var selected=chooser.showSaveDialog(getScene().getWindow());if(selected==null)return;String text=report.safeText();working=true;buttons();
  app.workers().submit(()->{try{Files.writeString(selected.toPath(),text,StandardCharsets.UTF_8);Platform.runLater(()->{working=false;status.setText(Lang.tr("support.exported"));buttons();});}catch(Exception failure){Platform.runLater(()->{working=false;status.setText(Lang.tr("support.exportFailed"));buttons();});}});
 }
}
