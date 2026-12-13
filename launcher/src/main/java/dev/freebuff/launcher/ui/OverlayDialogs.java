package dev.freebuff.launcher.ui;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * In-app modal overlay: a dimming backdrop + a floating rounded card that
 * scales/fades in inside the launcher window — no OS dialog, no second
 * taskbar entry, consistent with the theme.
 *
 * <p>Usage: build the card's content rows, add buttons through
 * {@link #addButton}, then {@link #show()}; the registered callback (or the
 * per-button {@code Runnable}s) receives the outcome. Escape cancels.</p>
 */
public final class OverlayDialogs {

    /** A floating card over a dimming backdrop, hosted in the shell's layer. */
    public static final class Overlay extends StackPane {

        private final VBox card = new VBox(12);
        private final HBox buttonRow = new HBox(10);
        private boolean resultFired;
        private boolean busy;

        Overlay() {
            getStyleClass().add("overlay-backdrop");
            setAlignment(Pos.CENTER);

            this.card.getStyleClass().add("overlay-card");
            this.card.setMaxWidth(420);
            this.card.setPadding(new Insets(20));

            this.buttonRow.setAlignment(Pos.CENTER_RIGHT);
            this.buttonRow.setPadding(new Insets(6, 0, 0, 0));

            addEventFilter(MouseEvent.MOUSE_CLICKED, e -> {
                // Clicks that reach the overlay itself (not the card) = cancel.
                if (!this.resultFired && e.getTarget() == this) {
                    close(null);
                }
            });
            addEventFilter(KeyEvent.KEY_PRESSED, e -> {
                if (e.getCode() == KeyCode.ESCAPE) {
                    close(null);
                }
            });
        }

        /** Sets the card's title and optional subtitle lines. */
        public Overlay header(String title, String subtitle) {
            Label t = new Label(title);
            t.getStyleClass().add("overlay-title");
            t.setWrapText(true);
            this.card.getChildren().add(t);
            if (subtitle != null && !subtitle.isBlank()) {
                Label s = new Label(subtitle);
                s.getStyleClass().add("overlay-subtitle");
                s.setWrapText(true);
                this.card.getChildren().add(s);
            }
            return this;
        }

        /** Keeps small review forms centered at their preferred height. Existing overlays are unchanged. */
        public Overlay wide(){this.card.setMaxWidth(760);return this;}
        public Overlay compact(){this.card.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);return this;}

        /** Appends a content row (list, form, …) inside the card. */
        public Overlay content(Node node) {
            VBox.setVgrow(node, Priority.ALWAYS);
            this.card.getChildren().add(node);
            return this;
        }

        /** Appends a fixed-height row that does NOT grow with the card. */
        public Overlay row(Node node) {
            this.card.getChildren().add(node);
            return this;
        }

        /** Adds a card button; the first "primary" one gets the accent look. */
        public Overlay addButton(String text, boolean primary, Runnable action) {
            return addButton(text, primary, null, action);
        }

        /**
         * Adds a card button guarded by a validator: when {@code keepOpen}
         * returns false the overlay stays open (e.g. a form error) and the
         * action never runs.
         */
        public Overlay addButton(String text, boolean primary,
                java.util.function.BooleanSupplier keepOpen, Runnable action) {
            Button button = new Button(text);
            button.getStyleClass().addAll(primary
                    ? new String[]{"install-button", "overlay-primary"}
                    : new String[]{"action-button"});
            button.setOnAction(e -> {
                if (keepOpen != null && !keepOpen.getAsBoolean()) {
                    return; // validation failed: keep the overlay open
                }
                close(action);
            });
            this.buttonRow.getChildren().add(button);
            return this;
        }

        /** Shows the overlay in the shell's layer root. */
        public void show(StackPane layerRoot) {
            if (layerRoot.getChildren().size() > 1) {
                layerRoot.getChildren().remove(1, layerRoot.getChildren().size());
            }
            this.card.getChildren().add(this.buttonRow);
            getChildren().setAll(this.card);
            layerRoot.getChildren().add(this);

            UiMotion.install(this,UiMotion.settings(layerRoot.getScene()==null?null:layerRoot.getScene().getWindow()));
            UiMotion.enter(this,UiMotion.settings(layerRoot.getScene()==null?null:layerRoot.getScene().getWindow()));
        }

        public void busy(boolean value){busy(value,true);}
        /** Keep dismissal locked while leaving an explicit Cancel control usable. */
        public void busy(boolean value,boolean disableControls){busy=value;card.setDisable(value&&disableControls);}
        public void dismiss(){busy(false);close(null);}

        private void close(Runnable action) {
            if (this.resultFired || this.busy) {
                return;
            }
            this.resultFired = true;
            UiMotion.cancel(this);
            // Remove from the layer first so double-clicks can't re-fire.
            if (getParent() instanceof StackPane layer) {
                layer.getChildren().remove(this);
            }
            if (action != null) {
                action.run();
            }
        }
    }

    private OverlayDialogs() {
    }
}
