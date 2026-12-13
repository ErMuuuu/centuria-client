package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.game.VersionCatalog;
import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * "Where should this mod go?" — the install-target modal, rebuilt as an
 * <b>in-app overlay</b> (floating rounded card over a dimmed backdrop
 * inside the launcher window). It replaced a native-styled
 * {@code javafx.scene.control.Dialog} whose default white chrome clashed
 * with the theme. Lists every modpack (name + MC version), offers an
 * inline "Create New Modpack" flow (name + Minecraft version from the
 * dynamic version matrix), and hands the chosen/created {@link Modpack}
 * to {@code onChosen} on the FX thread. Validation errors keep the
 * overlay open and surface in a message line.
 */
public final class InstallTargetDialog {

    private static final String DEFAULT_LOADER_VERSION = "0.16.10";

    private final ModpackManager modpacks;
    private final javafx.scene.layout.StackPane layerRoot;

    public InstallTargetDialog(javafx.scene.layout.StackPane layerRoot, ModpackManager modpacks) {
        this.modpacks = modpacks;
        this.layerRoot = layerRoot;
    }

    /** Shows the overlay; {@code onChosen} receives the pack, or nothing on cancel. */
    public void showFor(String modTitle, Consumer<Modpack> onChosen) {
        Label error = new Label();
        error.getStyleClass().add("form-error");
        error.setWrapText(true);
        error.setVisible(false);
        error.setManaged(false);

        // --- modpack list ------------------------------------------------
        ObservableList<Modpack> packs = FXCollections.observableArrayList(this.modpacks.modpacks());
        ListView<Modpack> packList = new ListView<>(packs);
        packList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Modpack pack, boolean empty) {
                super.updateItem(pack, empty);
                if (empty || pack == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label name = new Label(pack.name);
                name.getStyleClass().add("overlay-item-name");
                Label meta = new Label("Minecraft " + pack.mcVersion
                        + "  \u00B7  " + pack.mods.size() + " mods");
                meta.getStyleClass().add("overlay-subtitle");
                setGraphic(new VBox(4, name, meta, LoaderBadge.of(pack.loader)));
                setText(null);
            }
        });
        packList.setPrefHeight(170);
        if (!packs.isEmpty()) {
            packList.getSelectionModel().selectFirst();
        }

        // --- create-new flow ----------------------------------------------
        TextField newName = new TextField();
        newName.setPromptText(Lang.tr("install.name"));
        newName.getStyleClass().add("text-field");
        HBox.setHgrow(newName, Priority.ALWAYS);

        ComboBox<String> newVersion = new ComboBox<>();
        newVersion.setItems(FXCollections.observableArrayList(VersionCatalog.fallbackVersionIds()));
        newVersion.getSelectionModel().selectFirst();
        newVersion.setEditable(true);
        newVersion.getStyleClass().add("combo-box");
        Hints.set(newVersion, new Tooltip());
        // Sensible default list now; refresh to the live matrix async.
        dev.freebuff.launcher.LauncherApp.invokeAsync(() -> Platform.runLater(() -> {
            newVersion.getItems().setAll(VersionCatalog.minecraftVersions().stream()
                    .filter(VersionCatalog.McVersion::isRelease)
                    .map(VersionCatalog.McVersion::id)
                    .toList());
            if (newVersion.getValue() != null
                    && newVersion.getItems().contains(newVersion.getValue())) {
                newVersion.setValue(newVersion.getValue());
            }
        }));

        Region versionSpring = new Region();
        HBox createRow = new HBox(8, newName, versionSpring, newVersion);
        createRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Label createHint = new Label(Lang.tr("install.createNew") + " \u2193");
        createHint.getStyleClass().add("overlay-subtitle");

        // --- validation + commit -------------------------------------------
        final Modpack[] created = {null};
        Runnable commit = () -> {
            created[0] = null;
            String name = newName.getText();
            if (name != null && !name.isBlank()) {
                try {
                    created[0] = this.modpacks.create(
                            name, newVersion.getValue(), DEFAULT_LOADER_VERSION);
                    error.setVisible(false);
                    error.setManaged(false);
                } catch (RuntimeException e) {
                    error.setText(Lang.tr(e.getMessage()));
                    error.setVisible(true);
                    error.setManaged(true);
                    created[0] = null;
                    return;
                }
                return;
            }
            if (packList.getSelectionModel().getSelectedItem() == null) {
                error.setText(Lang.tr("mods.createFirst"));
                error.setVisible(true);
                error.setManaged(true);
            }
        };

        OverlayDialogs.Overlay overlay = new OverlayDialogs.Overlay()
                .header(Lang.tr("install.title"),
                        Lang.tr("install.choose", modTitle))
                .content(packList)
                .row(createHint)
                .row(createRow)
                .row(error);

        overlay.addButton(Lang.tr("common.cancel"), false, null);
        overlay.addButton(Lang.tr("mods.download"), true, () -> {
            commit.run();
            boolean valid = created[0] != null
                    || packList.getSelectionModel().getSelectedItem() != null;
            return valid;
        }, () -> {
            Modpack chosen = created[0] != null
                    ? created[0]
                    : packList.getSelectionModel().getSelectedItem();
            if (chosen != null) {
                onChosen.accept(chosen);
            }
        });

        overlay.show(this.layerRoot);
    }
}
