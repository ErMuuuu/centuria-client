package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.util.Os;
import javafx.animation.PauseTransition;
import javafx.beans.InvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.stage.Window;

/** Linux hints stay inside their scene so compositors never manage a tooltip window. */
final class Hints {
    private static final Object TEXT = new Object(), REGISTERED = new Object(), HOST = new Object();
    private Hints() {}

    static void set(Control control, Tooltip tooltip) {
        control.setTooltip(tooltip); // Preserve accessible tooltip metadata and bindings.
        if (Os.current() == Os.LINUX) {
            if (tooltip != null) Tooltip.uninstall(control, tooltip);
            register(control, tooltip);
        }
    }
    static void install(Node node, Tooltip tooltip) {
        if (Os.current() == Os.LINUX) register(node, tooltip);
        else Tooltip.install(node, tooltip);
    }
    private static void register(Node node, Tooltip tooltip) {
        if (tooltip == null) node.getProperties().remove(TEXT);
        else node.getProperties().put(TEXT, tooltip);
        if (node.getProperties().putIfAbsent(REGISTERED, Boolean.TRUE) == null)
            node.sceneProperty().addListener((o, old, scene) -> attach(scene));
        attach(node.getScene());
    }
    private static void attach(Scene scene) {
        if (scene != null && !scene.getProperties().containsKey(HOST))
            scene.getProperties().put(HOST, new Host(scene));
    }

    private static final class Host {
        final Scene scene;
        final Label bubble = new Label();
        final PauseTransition delay = new PauseTransition(), expiry = new PauseTransition();
        Node owner;
        Tooltip tooltip;
        double mouseX, mouseY;
        Window window;
        final InvalidationListener detached = o -> checkOwner();
        final ChangeListener<Boolean> focus = (o, old, focused) -> { if (!focused) hide(); };
        final ChangeListener<Boolean> showing = (o, old, visible) -> { if (!visible) hide(); };

        Host(Scene scene) {
            this.scene = scene;
            bubble.getStyleClass().add("scene-hint");
            bubble.setManaged(false); bubble.setMouseTransparent(true);
            bubble.setWrapText(true); bubble.setVisible(false);
            delay.setOnFinished(e -> show());
            expiry.setOnFinished(e -> hide());
            scene.addEventFilter(MouseEvent.MOUSE_MOVED, this::hover);
            scene.addEventFilter(MouseEvent.MOUSE_EXITED, e -> hide());
            scene.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> hide());
            scene.addEventFilter(ScrollEvent.ANY, e -> hide());
            scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> hide());
            scene.widthProperty().addListener(o -> hide());
            scene.heightProperty().addListener(o -> hide());
            scene.rootProperty().addListener(o -> hide());
            scene.windowProperty().addListener((o, old, next) -> attachWindow(next));
            attachWindow(scene.getWindow());
        }
        void checkOwner() {
            if (owner != null && (owner.getScene() != scene || !owner.isVisible())) hide();
        }
        void attachWindow(Window next) {
            hide();
            if (window != null) {
                window.focusedProperty().removeListener(focus);
                window.showingProperty().removeListener(showing);
            }
            window = next;
            if (window != null) {
                window.focusedProperty().addListener(focus);
                window.showingProperty().addListener(showing);
            }
        }
        void hover(MouseEvent event) {
            Node target = event.getTarget() instanceof Node node ? node : null;
            Tooltip found = null;
            while (target != null) {
                Object value = target.getProperties().get(TEXT);
                if (value instanceof Tooltip hint && hint.getText() != null && !hint.getText().isBlank()) {
                    found = hint; break;
                }
                target = target.getParent();
            }
            mouseX = event.getSceneX(); mouseY = event.getSceneY();
            if (target == owner && found == tooltip) return;
            hide();
            if (found == null) return;
            owner = target; tooltip = found;
            owner.sceneProperty().addListener(detached);
            owner.visibleProperty().addListener(detached);
            delay.setDuration(tooltip.getShowDelay()); delay.playFromStart();
        }
        void show() {
            if (owner == null || owner.getScene() != scene || !owner.isVisible()
                    || window == null || !window.isShowing() || !window.isFocused()
                    || !(scene.getRoot() instanceof Pane root)) { hide(); return; }
            bubble.textProperty().bind(tooltip.textProperty());
            root.getChildren().add(bubble);
            bubble.setVisible(true); bubble.toFront(); bubble.applyCss();
            double maxWidth = Math.max(1, root.getWidth() - 16);
            double width = Math.min(Math.min(380, maxWidth), bubble.prefWidth(-1));
            double height = Math.min(Math.max(1, root.getHeight() - 16), bubble.prefHeight(width));
            Point2D point = root.sceneToLocal(mouseX, mouseY);
            double x = Math.max(8, Math.min(point.getX() + 12, root.getWidth() - width - 8));
            double y = point.getY() + 18;
            if (y + height > root.getHeight() - 8) y = point.getY() - height - 10;
            y = Math.max(8, Math.min(y, root.getHeight() - height - 8));
            bubble.resizeRelocate(x, y, width, height);
            expiry.setDuration(tooltip.getShowDuration()); expiry.playFromStart();
        }
        void hide() {
            delay.stop(); expiry.stop();
            if (owner != null) {
                owner.sceneProperty().removeListener(detached);
                owner.visibleProperty().removeListener(detached);
            }
            owner = null; tooltip = null;
            bubble.textProperty().unbind(); bubble.setText(""); bubble.setVisible(false);
            if (bubble.getParent() instanceof Pane root) root.getChildren().remove(bubble);
        }
    }
}
