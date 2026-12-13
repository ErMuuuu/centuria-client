package dev.freebuff.launcher.ui;

import javafx.scene.control.CheckBox;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/**
 * Modpack delete confirmation. Returns true only when the user confirms;
 * the checkbox adds "remove the pack's files from disk".
 */
public final class DeleteModpackDialog extends Dialog<Boolean> {

    private final CheckBox deleteFiles =
            new CheckBox(Lang.tr("modpacks.deleteFiles"));

    public DeleteModpackDialog(String modpackName) {
        titleProperty().bind(Lang.bindingText("modpacks.delete"));
        getDialogPane().getStyleClass().add("dialog");
        getDialogPane().getButtonTypes().addAll(
                new ButtonType(Lang.tr("modpacks.delete"),
                        javafx.scene.control.ButtonBar.ButtonData.OK_DONE),
                ButtonType.CANCEL);

        Label prompt = new Label(Lang.tr("modpacks.confirmDelete", modpackName));
        prompt.getStyleClass().add("dialog-prompt");
        prompt.setWrapText(true);

        VBox content = new VBox(10, prompt, this.deleteFiles);
        content.setPadding(new javafx.geometry.Insets(4, 2, 2, 2));
        getDialogPane().setContent(content);

        setResultConverter(button -> button != null
                && javafx.scene.control.ButtonBar.ButtonData.OK_DONE.equals(button.getButtonData()));
    }

    /** The dialog's outcome: confirmed + whether files should go too. */
    public record Decision(boolean confirmed, boolean deleteFiles) {
    }

    /** Shows the dialog; @return the decision (never confirmed when cancelled). */
    public Decision showAndConfirm() {
        this.deleteFiles.setSelected(false);
        return showAndWait()
                .map(confirmed -> new Decision(confirmed, this.deleteFiles.isSelected()))
                .orElse(new Decision(false, false));
    }
}
