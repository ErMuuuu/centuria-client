package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.game.VersionCatalog;
import dev.freebuff.launcher.game.LoaderCatalog;
import dev.freebuff.launcher.game.LocalLoaderSupport;
import java.nio.file.Path;
import javafx.stage.FileChooser;
import javafx.scene.control.Button;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * "New Modpack" creator — an <b>in-app overlay</b> (floating rounded card
 * over a dimmed backdrop inside the launcher window). It replaced a
 * native-styled {@code javafx.scene.control.Dialog} whose default OS chrome
 * clashed with the theme and which failed to open for some users. The
 * Minecraft dropdown is populated from Mojang's live manifest (every
 * release 1.8.9 → latest, snapshots under a filter toggle) and the loader
 * dropdown lists live Fabric Loader versions; offline, both fall back to a
 * bundled list so creation always works. Validation errors keep the
 * overlay open with a localized message.
 */
public final class NewModpackDialog {

    /** Everything-release mode vs. snapshots included. */
    private enum VersionFilter {
        RELEASES("modpacks.filter.releases"),
        ALL("modpacks.filter.all");

        private final String key;

        VersionFilter(String key) {
            this.key = key;
        }
    }

    private final ModpackManager modpacks;
    private final javafx.scene.layout.StackPane layerRoot;

    public NewModpackDialog(ModpackManager modpacks, javafx.scene.layout.StackPane layerRoot) {
        this.modpacks = modpacks;
        this.layerRoot = layerRoot;
    }

    /** Shows the overlay; {@code onCreated} receives the new pack or nothing on cancel. */
    public void showAndCreate(Consumer<Modpack> onCreated) {
        TextField nameField = new TextField();nameField.setId("new-pack-name");
        nameField.setPromptText(Lang.tr("modpacks.name"));
        nameField.getStyleClass().add("text-field");

        ComboBox<String> versionBox = new ComboBox<>();
        versionBox.setId("new-pack-minecraft");versionBox.setEditable(true); // power users can type any id
        versionBox.getStyleClass().add("combo-box");

        ComboBox<String> loaderType=new ComboBox<>();loaderType.getItems().setAll(dev.freebuff.launcher.game.LoaderCatalog.ids());loaderType.setValue("fabric");loaderType.setId("new-pack-loader-type");LoaderBadge.cells(loaderType,false);
        TextField customLoader=new TextField();customLoader.setId("new-pack-loader-version");customLoader.setPromptText(Lang.tr("modpacks.loaderVersionHint"));customLoader.setVisible(false);customLoader.setManaged(false);
        ComboBox<VersionCatalog.FabricLoader> loaderBox = new ComboBox<>();
        loaderBox.getStyleClass().add("combo-box");
        loaderBox.setCellFactory(list -> new LoaderCell());
        loaderBox.setButtonCell(new LoaderCell());
        loaderBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(VersionCatalog.FabricLoader loader) {
                return loader == null ? "" : loader.version()
                        + (loader.stable() ? "" : "  (beta)");
            }

            @Override
            public VersionCatalog.FabricLoader fromString(String string) {
                return null; // read-only dropdown
            }
        });

        final Path[] localInput={null};Button localFile=new Button(Lang.tr("loaders.chooseFile"));localFile.setId("new-pack-loader-file");localFile.getStyleClass().add("action-button");localFile.setWrapText(true);localFile.setMaxWidth(250);localFile.setVisible(false);localFile.setManaged(false);
        Label localHint=new Label();localHint.setWrapText(true);localHint.setMaxWidth(350);localHint.getStyleClass().add("muted");
        localFile.setOnAction(e->{FileChooser picker=new FileChooser();picker.setTitle(Lang.tr("loaders.chooseFile"));boolean profile=LoaderCatalog.get(loaderType.getValue()).mode()==LoaderCatalog.Mode.PROFILE;picker.getExtensionFilters().add(new FileChooser.ExtensionFilter(profile?"Loader profile / Prism mmc-pack":"Loader JAR / ZIP",profile?new String[]{"*.json"}:new String[]{"*.jar","*.zip"}));java.io.File chosen=picker.showOpenDialog(layerRoot.getScene().getWindow());if(chosen!=null){localInput[0]=chosen.toPath();localFile.setText(chosen.getName());}});
        loaderType.valueProperty().addListener((o,a,b)->{boolean local=LoaderCatalog.requiresLocal(b);localInput[0]=null;localFile.setText(Lang.tr("loaders.chooseFile"));localFile.setVisible(local);localFile.setManaged(local);localHint.setText(Lang.tr("loaders.hint."+b));String recommended=switch(b){case "babric","bta-babric"->"b1.7.3";case "liteloader"->"1.12.2";case "rift"->"1.13.2";case "modloader"->"1.5.2";default->null;};if(recommended!=null)versionBox.setValue(recommended);if(local)customLoader.setText("local");else if("local".equals(customLoader.getText()))customLoader.clear();});
        loaderType.valueProperty().addListener((o,a,b)->{boolean fabric=b.equals("fabric");loaderBox.setVisible(fabric);loaderBox.setManaged(fabric);customLoader.setVisible(!fabric&&!b.equals("vanilla"));customLoader.setManaged(customLoader.isVisible());});
        ComboBox<VersionFilter> filterBox = new ComboBox<>();
        filterBox.getStyleClass().add("combo-box");
        filterBox.getItems().setAll(VersionFilter.values());
        filterBox.setValue(VersionFilter.RELEASES);
        filterBox.setCellFactory(list -> new FilterCell());
        filterBox.setButtonCell(new FilterCell());
        filterBox.valueProperty().addListener((obs, old, filter) ->
                populateVersions(filter, versionBox, VersionCatalog.minecraftVersions()));

        Label error = new Label();
        error.getStyleClass().add("form-error");
        error.setWrapText(true);
        error.setVisible(false);
        error.setManaged(false);

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        ColumnConstraints labelCol = new ColumnConstraints();
        ColumnConstraints fieldCol = new ColumnConstraints(250);
        form.getColumnConstraints().addAll(labelCol, fieldCol);
        form.add(Lang.label("modpacks.name"), 0, 0);
        form.add(nameField, 1, 0);
        form.add(Lang.label("modpacks.mc"), 0, 1);
        form.add(versionBox, 1, 1);
        form.add(Lang.label("modpacks.loaderType"),0,2);form.add(loaderType,1,2);
        form.add(Lang.label("modpacks.loader"),0,3);form.add(new javafx.scene.layout.VBox(loaderBox,customLoader),1,3);
        form.add(Lang.label("modpacks.filter"),0,4);form.add(filterBox,1,4);form.add(new javafx.scene.layout.VBox(7,localFile,localHint),1,5);

        OverlayDialogs.Overlay overlay = new OverlayDialogs.Overlay()
                .header(Lang.tr("modpacks.new"), Lang.tr("modpacks.newHint"))
                .row(form)
                .row(error);

        // Sensible defaults while the live lists load.
        versionBox.getItems().setAll(VersionCatalog.fallbackVersionIds());
        versionBox.getSelectionModel().selectFirst();
        loaderBox.getItems().setAll(new VersionCatalog.FabricLoader("0.16.10", true));
        loaderBox.getSelectionModel().selectFirst();
        dev.freebuff.launcher.LauncherApp.invokeAsync(() -> {
            List<VersionCatalog.McVersion> versions = VersionCatalog.minecraftVersions();
            List<VersionCatalog.FabricLoader> loaders = VersionCatalog.fabricLoaders();
            Platform.runLater(() -> {
                populateVersions(filterBox.getValue(), versionBox, versions);
                if (!loaders.isEmpty()) {
                    loaderBox.getItems().setAll(loaders);
                    loaderBox.getSelectionModel().selectFirst();
                }
            });
        });

        final Modpack[] created = {null};
        overlay.addButton(Lang.tr("common.cancel"), false, null);
        overlay.addButton(Lang.tr("modpacks.create"), true, () -> {
            created[0] = null;
            String version = versionBox.getValue();
            VersionCatalog.FabricLoader loader = loaderBox.getValue();
            try {
                String type=loaderType.getValue(),mc=version==null?"":version.trim();
                if(!LoaderCatalog.compatible(type,mc))throw new IllegalArgumentException("loaders.incompatibleVersion");
                if(LoaderCatalog.requiresLocal(type)){
                    if(localInput[0]==null)throw new IllegalArgumentException("loaders.localRequired");
                    String name=nameField.getText(),lv=customLoader.getText().trim();Path source=localInput[0];overlay.busy(true);
                    dev.freebuff.launcher.LauncherApp.invokeAsync(()->{try{
                        Modpack prepared=LocalLoaderSupport.preparePack(modpacks,name,mc,type,lv.isEmpty()?"local":lv,source);
                        Platform.runLater(()->{try{modpacks.registerImported(prepared);overlay.dismiss();onCreated.accept(prepared);}catch(RuntimeException failure){overlay.busy(false);error.setText(Lang.tr(failure.getMessage()));error.setVisible(true);error.setManaged(true);}});
                    }catch(Exception failure){Platform.runLater(()->{overlay.busy(false);String key=failure.getMessage();error.setText(Lang.tr(key!=null&&key.startsWith("loaders.")||key!=null&&key.startsWith("error.")?key:"loaders.invalidProfile"));error.setVisible(true);error.setManaged(true);});}});
                    return false;
                }
                created[0] = this.modpacks.create(
                        nameField.getText(),
                        version == null || version.isBlank() ? "1.21.1" : version.trim(),
                        loaderType.getValue(),
                        loaderType.getValue().equals("fabric")?(loader == null ? "0.16.10" : loader.version()):loaderType.getValue().equals("vanilla")?"":customLoader.getText().trim());
                error.setVisible(false);
                error.setManaged(false);
            } catch (RuntimeException e) {
                error.setText(Lang.tr(e.getMessage()));
                error.setVisible(true);
                error.setManaged(true);
            }
            return created[0] != null;
        }, () -> {
            if (created[0] != null) {
                onCreated.accept(created[0]);
            }
        });

        overlay.show(this.layerRoot);
    }

    /** Fills the version dropdown honoring the release/snapshot filter. */
    private static void populateVersions(VersionFilter filter, ComboBox<String> versionBox,
                                         List<VersionCatalog.McVersion> versions) {
        String previous = versionBox.getValue();
        List<String> ids = versions.stream()
                .filter(v -> filter == VersionFilter.ALL || v.isRelease())
                .map(VersionCatalog.McVersion::id)
                .toList();
        versionBox.getItems().setAll(ids);
        if (previous != null && !previous.isBlank()) {
            versionBox.setValue(previous);
        } else {
            versionBox.getSelectionModel().selectFirst();
        }
    }

    /** Release/snapshot dropdown cell. */
    private static final class FilterCell extends ListCell<VersionFilter> {
        @Override
        protected void updateItem(VersionFilter filter, boolean empty) {
            super.updateItem(filter, empty);
            setText(empty || filter == null ? null : Lang.tr(filter.key));
        }
    }

    /** Fabric loader dropdown cell ("0.16.10" + a stable marker). */
    private static final class LoaderCell extends ListCell<VersionCatalog.FabricLoader> {
        @Override
        protected void updateItem(VersionCatalog.FabricLoader loader, boolean empty) {
            super.updateItem(loader, empty);
            if (empty || loader == null) {
                setText(null);
            } else {
                setText(String.format(Locale.ROOT, "%s%s",
                        loader.version(), loader.stable() ? "" : "  (beta)"));
            }
        }
    }
}
