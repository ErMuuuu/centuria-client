package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * "Which modpack?" picker, opened by the Play tab's LAUNCH button — now an
 * <b>in-app overlay</b>: a floating rounded card over a dimmed backdrop
 * inside the launcher window (no OS dialog, no second taskbar entry).
 * Lists every pack with its Minecraft/Fabric versions and playtime; the
 * chosen pack is handed to {@code onLaunch} on the FX thread.
 */
public final class LaunchTargetDialog {

    private final StackPane layerRoot;
    private final ModpackManager modpacks;

    public LaunchTargetDialog(StackPane layerRoot, ModpackManager modpacks) {
        this.layerRoot = layerRoot;
        this.modpacks = modpacks;
    }

    /**
     * Shows the overlay; invokes {@code onLaunch} with the chosen pack
     * (null-safe: a cancelled overlay never calls back).
     */
    public void showAndLaunch(java.util.function.Consumer<Modpack> onLaunch) {
        OverlayDialogs.Overlay overlay = new OverlayDialogs.Overlay()
                .header(Lang.tr("play.chooseModpack"), Lang.tr("play.chooseHint"));

        ListView<Modpack> list = new ListView<>(this.modpacks.modpacks());
        list.setCellFactory(lv -> new ListCell<>() {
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
                        + "  \u00B7  Fabric " + pack.loaderVersion
                        + "  \u00B7  " + Lang.tr("modpacks.playtime",
                        ModpackDetailView.formatPlaytime(pack.playtimeMs())));
                meta.getStyleClass().add("overlay-subtitle");
                setGraphic(new VBox(2, name, meta));
                setText(null);
            }
        });
        list.setPrefHeight(240);
        if (!list.getItems().isEmpty()) {
            list.getSelectionModel().selectFirst();
        }
        overlay.content(list);

        overlay.addButton(Lang.tr("common.cancel"), false, null);
        overlay.addButton(Lang.tr("play.launch"), true, () -> {
            Modpack chosen = list.getSelectionModel().getSelectedItem();
            if (chosen != null) {
                onLaunch.accept(chosen);
            }
        });

        overlay.show(this.layerRoot);
    }
}
