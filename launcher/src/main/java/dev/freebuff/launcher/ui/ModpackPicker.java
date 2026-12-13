package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.modpack.Modpack;
import dev.freebuff.launcher.modpack.ModpackManager;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;

import java.util.List;

/**
 * Reusable modpack dropdown. {@link #selectedPack()} is an
 * {@link ObjectProperty} holding the selected {@link Modpack} (null when
 * none exists) so views and dialogs can observe selection changes.
 */
public final class ModpackPicker {

    private final ModpackManager modpacks;
    private final ComboBox<String> comboBox = new ComboBox<>();
    private final ObjectProperty<Modpack> selectedPack = new SimpleObjectProperty<>(null);
    private boolean refreshing;
    private final boolean playOnly;

    public ModpackPicker(ModpackManager modpacks) {this(modpacks,false);}
    public ModpackPicker(ModpackManager modpacks,boolean playOnly) {
        this.modpacks = modpacks;this.playOnly=playOnly;
        this.comboBox.setCellFactory(list -> new NameCell());
        this.comboBox.setButtonCell(new NameCell());
        this.comboBox.valueProperty().addListener((obs, old, name) -> {
            if(refreshing)return;
            Modpack pack=name==null?null:this.modpacks.byName(name);
            this.selectedPack.set(pack);if(pack!=null)this.modpacks.select(pack);
        });
        refresh();
    }

    /** Re-reads the registry (after create/delete from any view). */
    public void refresh() {
        String previous = this.comboBox.getValue();
        refreshing=true;
        List<String> names = this.modpacks.modpacks().stream().filter(p->!playOnly||dev.freebuff.launcher.modpack.BundledPacks.eligible(p)).map(pack -> pack.name).toList();
        if(!this.comboBox.getItems().equals(names))this.comboBox.getItems().setAll(names);
        Modpack saved=this.modpacks.preferred();
        if(saved!=null&&saved.preferred&&names.contains(saved.name)) {
            this.comboBox.setValue(saved.name);
        } else if (previous != null && names.contains(previous)) {
            this.comboBox.setValue(previous);
        } else if (!names.isEmpty()) {
            Modpack preferred=this.modpacks.preferred();
            this.comboBox.setValue(preferred==null?names.get(0):preferred.name);
        } else {
            this.comboBox.setValue(null);
        }
        refreshing=false;
        this.selectedPack.set(this.modpacks.byName(this.comboBox.getValue()));
    }

    /** @return the currently selected modpack, or null. */
    public Modpack selected() {
        return this.selectedPack.get();
    }

    /** Programmatically selects a pack by identity (no-op if absent). */
    public void select(Modpack pack) {
        if (pack == null) {
            this.comboBox.setValue(null);
            return;
        }
        for (String name : this.comboBox.getItems()) {
            if (name.equals(pack.name)) {
                this.comboBox.setValue(name);
                return;
            }
        }
    }

    public ObjectProperty<Modpack> selectedPackProperty() {
        return this.selectedPack;
    }

    public ComboBox<String> comboBox() {
        return this.comboBox;
    }

    /** Plain-string cell (name only). */
    private static final class NameCell extends ListCell<String> {
        @Override
        protected void updateItem(String name, boolean empty) {
            super.updateItem(name, empty);
            setText(empty || name == null ? null : name);
        }
    }
}
