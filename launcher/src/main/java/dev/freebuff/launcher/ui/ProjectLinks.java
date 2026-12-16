package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.util.DesktopIntegration;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;

import java.net.URI;

/** Public publisher profile; opened only in response to a user action. */
final class ProjectLinks {
    static final URI PROFILE = URI.create("https://github.com/ErMuuuu");

    private ProjectLinks() {}

    static Button profileButton() {
        Button button = Lang.button("project.github");
        button.setId("github-profile");
        button.getStyleClass().add("sidebar-item");
        button.setGraphic(UiIcon.of("external", 20));
        button.setAlignment(Pos.CENTER_LEFT);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinHeight(42);
        Tooltip tip = new Tooltip(PROFILE.toString());
        button.setTooltip(tip);
        button.setOnAction(event -> LauncherApp.invokeAsync(() -> {
            try {
                DesktopIntegration.browse(PROFILE);
            } catch (Exception unavailable) {
                Platform.runLater(() -> {
                    // The address remains selectable if no default browser is configured.
                    if (button.getScene() == null) return;
                    javafx.scene.control.TextField address = new javafx.scene.control.TextField(PROFILE.toString());
                    address.setEditable(false);
                    var dialog = new OverlayDialogs.Overlay().compact()
                            .header(Lang.tr("project.github"), Lang.tr("project.browserHelp")).row(address);
                    dialog.addButton(Lang.tr("common.close"), false, null);
                    if (button.getScene().getRoot() instanceof javafx.scene.layout.StackPane layer) dialog.show(layer);
                });
            }
        }));
        return button;
    }
}
