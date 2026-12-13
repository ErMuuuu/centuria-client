package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.modpack.Modpack;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.nio.file.Path;

/**
 * One installed mod as a scannable row: the mod's own artwork on the left
 * (read straight from its jar), its display name and version from
 * {@code fabric.mod.json}, the file/size/date metadata underneath, and a
 * compact remove action.
 */
final class InstalledModRow extends HBox {

    private ModStateSwitch stateSwitch;
    void animateStateFrom(boolean previous){stateSwitch.animateFrom(previous);}

    InstalledModRow(Modpack modpack, String jarName, Path jarPath, long sizeBytes,
                    long installedAt, Runnable onRemove) {
        this(modpack,jarName,jarPath,sizeBytes,installedAt,true,new javafx.beans.property.SimpleBooleanProperty(false),null,null,onRemove);
    }

    InstalledModRow(Modpack modpack,String jarName,Path jarPath,long sizeBytes,long installedAt,boolean enabled,javafx.beans.value.ObservableBooleanValue busy,Runnable onToggle,Runnable onUpdate,Runnable onRemove){
        getStyleClass().add("installed-mod-row");
        if(!enabled)getStyleClass().add("mod-disabled");
        setUserData((enabled?"mods/":"disabled_mods/")+jarName);
        setMinWidth(0);
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(12);
        setPadding(new Insets(8, 12, 8, 8));

        // --- artwork ------------------------------------------------------
        ImageView art = new ImageView();
        art.setFitWidth(42);
        art.setFitHeight(42);
        art.setPreserveRatio(false);
        art.setSmooth(true);
        Skins.round(art, 10);
        ObservableValue<Image> icon = ModIcons.icon(jarPath, 42);
        art.imageProperty().bind(Bindings.createObjectBinding(icon::getValue, icon));

        StackPane tile = new StackPane(art);
        tile.getStyleClass().add("mod-icon-tile");
        tile.setMinSize(42, 42);
        tile.setPrefSize(42, 42);
        tile.setMaxSize(42, 42);

        // --- text ---------------------------------------------------------
        String title = ModIcons.displayName(jarPath);
        String version = ModIcons.version(jarPath);

        Label name = new Label(title);
        name.getStyleClass().add("installed-mod-name");
        name.setMaxWidth(Double.MAX_VALUE);

        // Version first, then size/date. The raw jar name would usually
        // repeat the version, so it stays in the tooltip instead.
        StringBuilder meta = new StringBuilder();
        if (!version.isBlank()) {
            meta.append('v').append(version);
        } else {
            meta.append(jarName);
        }
        if (sizeBytes >= 0) {
            meta.append(meta.length() > 0 ? "  ·  " : "").append(formatSize(sizeBytes));
        }
        if (installedAt > 0) {
            meta.append("  ·  ").append(java.time.format.DateTimeFormatter
                    .ofPattern("yyyy-MM-dd").withZone(java.time.ZoneId.systemDefault())
                    .format(java.time.Instant.ofEpochMilli(installedAt)));
        }
        Label sub = new Label(meta.toString());
        sub.getStyleClass().add("installed-mod-sub");
        sub.setMaxWidth(Double.MAX_VALUE);

        VBox text = new VBox(2, name, sub);
        text.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(text, Priority.ALWAYS);text.setMinWidth(0);

        // --- actions ------------------------------------------------------
        Button remove = new Button("\u2715");
        remove.getStyleClass().addAll("remove-button", "installed-mod-remove");
        Hints.set(remove, new Tooltip(Lang.tr("mods.remove")));
        remove.setOnAction(e -> onRemove.run());

        ModStateSwitch toggle=new ModStateSwitch(enabled);stateSwitch=toggle;
        toggle.setAccessibleText(Lang.tr(enabled?"modops.disable":"modops.enable"));
        Hints.set(toggle, new Tooltip(Lang.tr(enabled?"modops.disable":"modops.enable")));
        toggle.setOnAction(e->{toggle.setSelected(enabled);if(onToggle!=null)onToggle.run();});
        Button update=new Button();update.setGraphic(UiIcon.of("download",17));update.getStyleClass().addAll("action-button","mod-row-update");
        Hints.set(update, new Tooltip(Lang.tr("modops.checkOne")));update.setAccessibleText(Lang.tr("modops.checkOne"));update.setOnAction(e->{if(onUpdate!=null)onUpdate.run();});
        var info=ModIcons.cachedInfo(jarPath);boolean runtime=info!=null&&dev.freebuff.launcher.game.CenturiaFeaturesInstaller.isFeatureRuntime(info.id(),info.name());
        toggle.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(()->busy.get()||runtime,busy));
        update.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(()->busy.get()||runtime,busy));
        remove.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(()->busy.get()||runtime,busy));
        if(runtime){Hints.set(toggle, new Tooltip(Lang.tr("modops.clientRuntime")));Hints.set(update, toggle.getTooltip());Hints.set(remove, toggle.getTooltip());}
        Label state=Lang.label(enabled?"modops.enabled":"modops.disabled");state.getStyleClass().add(enabled?"mod-state-enabled":"mod-state-disabled");
        text.getChildren().add(state);
        getChildren().addAll(tile, text, update,toggle,remove);
        Hints.install(this, new Tooltip(jarName));
    }

    void selection(javafx.scene.control.CheckBox selector){getChildren().addFirst(selector);}

    private static String formatSize(long bytes) {
        if (bytes < 0) {
            return "\u2014";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format(java.util.Locale.ROOT, "%.0f KB", kb);
        }
        double mb = kb / 1024.0;
        return String.format(java.util.Locale.ROOT, "%.1f MB", mb);
    }
}
