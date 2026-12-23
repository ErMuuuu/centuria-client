package dev.freebuff.launcher.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Small, offline release history. Opening it never requests GitHub or account data. */
final class UpdateLogView extends VBox {
    UpdateLogView() {
        super(18);
        setId("update-log");
        setPadding(new Insets(24));
        Label title = Lang.label("nav.updates");
        title.getStyleClass().add("view-title");
        Label intro = Lang.label("updates.intro");
        intro.setWrapText(true);
        intro.getStyleClass().add("empty-hint");
        VBox entries = new VBox(16,
                entry("updates.v141", "updates.current", "updates.v141Date", "v141", 4),
                entry("updates.v140", "updates.release", "updates.v140Date", "v140", 4),
                entry("updates.v132", "updates.release", "updates.v132Date", "v132", 3),
                entry("updates.v131", "updates.release", "updates.v131Date", "v131", 3),
                entry("updates.v130", "updates.release", "updates.v130Date", "v130", 7),
                entry("updates.v122", "updates.release", "updates.v122Date", "v122", 3),
                entry("updates.v121", "updates.release", "updates.v121Date", "v121", 3),
                entry("updates.v120", "updates.release", "updates.v120Date", "v120", 4),
                entry("updates.v110", "updates.release", "updates.v110Date", "v110", 4),
                entry("updates.v103", "updates.release", "updates.v103Date", "v103", 4),
                entry("updates.interface", "updates.release", "updates.interfaceDate", "interface", 4),
                entry("updates.v101", "updates.release", "updates.v101Date", "v101", 3),
                entry("updates.v100", "updates.release", "updates.v100Date", "v100", 2));
        entries.setFillWidth(true);
        ScrollPane scroll = new ScrollPane(entries);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("card-scroller");
        scroll.setMinHeight(0);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        SmoothScroll.install(scroll);
        getChildren().addAll(title, intro, scroll);
    }

    private static VBox entry(String titleKey, String badgeKey, String dateKey, String group, int count) {
        Label title = Lang.label(titleKey);
        title.getStyleClass().add("updates-title");
        title.setWrapText(true);
        HBox.setHgrow(title, Priority.ALWAYS);
        Label badge = Lang.label(badgeKey);
        badge.getStyleClass().add("updates-badge");
        badge.setMinWidth(Label.USE_PREF_SIZE);
        HBox heading = new HBox(12, title, badge);
        Label date = Lang.label(dateKey);
        date.getStyleClass().add("empty-hint");
        VBox card = new VBox(10, heading, date);
        card.getStyleClass().add("updates-card");
        card.setMinWidth(0);
        for (int i = 1; i <= count; i++) {
            Label line = Lang.label("updates." + group + "." + i);
            line.setWrapText(true);
            line.setMaxWidth(Double.MAX_VALUE);
            line.getStyleClass().add("updates-line");
            card.getChildren().add(line);
        }
        return card;
    }
}
