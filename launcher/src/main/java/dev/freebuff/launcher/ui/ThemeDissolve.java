package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.config.SettingsStore;
import javafx.animation.AnimationTimer;
import javafx.beans.InvalidationListener;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Transform;
import javafx.stage.Stage;

/** One static texture fades into the new theme; a small dust layer drifts over it. */
final class ThemeDissolve {
    private static final Object KEY = new Object();
    private static final long DURATION = 720_000_000L;
    private static final int MAX_PIXELS = 600_000;
    private static final int PARTICLES = 64;
    private record SnapshotRequest() {}
    private final Scene scene;
    private final StackPane root;
    private final SettingsStore settings;
    private final Pane overlay = new Pane();
    private final ImageView previous = new ImageView();
    private final Group dust = new Group();
    private final Rectangle[] particles = new Rectangle[PARTICLES];
    private final double[] delays = new double[PARTICLES];
    private final double[] driftX = new double[PARTICLES], driftY = new double[PARTICLES];
    private WritableImage image;
    private final InvalidationListener resized = ignored -> finish();
    private final InvalidationListener motion = ignored -> motionChanged();
    private final InvalidationListener hidden = ignored -> windowChanged();
    private final AnimationTimer timer;
    private final javafx.stage.Window window;
    private boolean finished, fadeOnly;

    static void cancel(Scene scene) {
        Object old = scene.getProperties().remove(KEY);
        if (old instanceof ThemeDissolve transition) transition.finish();
    }

    static void play(Scene scene, SettingsStore settings, Runnable restyle) {
        // Repeated clicks should never force a new synchronous screenshot each time.
        boolean interrupted = scene.getProperties().containsKey(KEY);
        cancel(scene);
        if (interrupted || !(scene.getRoot() instanceof StackPane root) || scene.getWindow() == null
                || !scene.getWindow().isShowing() || iconified(scene.getWindow()) || settings.reducedMotion()
                || !UiMotion.allowed(root) || root.getWidth() < 1 || root.getHeight() < 1) {
            restyle.run();
            return;
        }
        double width = root.getWidth(), height = root.getHeight();
        javafx.stage.Window owner = scene.getWindow();
        SnapshotRequest request = new SnapshotRequest();
        scene.getProperties().put(KEY, request);
        try {
            // JavaFX captures the old theme on the next pulse; the input handler never
            // waits for a synchronous GPU readback. Rapid changes invalidate this request.
            root.snapshot(result -> {
                if (scene.getProperties().get(KEY) != request) return null;
                scene.getProperties().remove(KEY);
                boolean ready = scene.getRoot() == root && scene.getWindow() == owner
                        && owner.isShowing() && !iconified(owner) && !settings.reducedMotion()
                        && UiMotion.allowed(root) && root.getWidth() == width && root.getHeight() == height;
                ThemeDissolve transition = null;
                if (ready) {
                    try { transition = new ThemeDissolve(scene, root, settings, result.getImage()); }
                    catch (RuntimeException unavailable) { /* Apply the theme without an overlay. */ }
                }
                restyle.run();
                if (transition != null) {
                    scene.getProperties().put(KEY, transition);
                    root.getChildren().add(transition.overlay);
                    transition.watch();
                    transition.timer.start();
                }
                return null;
            }, snapshotParameters(root), null);
        } catch (RuntimeException snapshotUnavailable) {
            if (scene.getProperties().get(KEY) == request) scene.getProperties().remove(KEY);
            restyle.run();
        }
    }

    private static SnapshotParameters snapshotParameters(StackPane root) {
        double width = root.getWidth(), height = root.getHeight();
        double scale = Math.min(1, Math.sqrt(MAX_PIXELS / (width * height)));
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        parameters.setViewport(new javafx.geometry.Rectangle2D(0, 0,
                Math.ceil(width * scale), Math.ceil(height * scale)));
        parameters.setTransform(Transform.scale(scale, scale));
        return parameters;
    }

    private ThemeDissolve(Scene scene, StackPane root, SettingsStore settings, WritableImage snapshot) {
        this.scene = scene;
        this.root = root;
        this.settings = settings;
        window = scene.getWindow();
        double width = root.getWidth(), height = root.getHeight();
        image = snapshot;
        previous.setImage(image);
        previous.setFitWidth(width);
        previous.setFitHeight(height);
        previous.setSmooth(true);
        previous.setManaged(false);
        overlay.setId("theme-dissolve");
        overlay.setManaged(false);
        overlay.setMouseTransparent(true);
        overlay.setFocusTraversable(false);
        overlay.resize(width, height);
        overlay.setClip(new Rectangle(width, height));
        dust.setManaged(false);
        overlay.getChildren().addAll(previous, dust);
        for (int i = 0; i < PARTICLES; i++) {
            double x = noise(i * 3 + 11), y = noise(i * 3 + 73), seed = noise(i * 7 + 101);
            double size = 1.3 + seed * 2.2;
            Rectangle grain = new Rectangle(x * width, y * height, size, size);
            int px = Math.min((int) image.getWidth() - 1, (int) (x * image.getWidth()));
            int py = Math.min((int) image.getHeight() - 1, (int) (y * image.getHeight()));
            grain.setFill(image.getPixelReader().getColor(px, py));
            grain.setOpacity(0);
            grain.setManaged(false);
            particles[i] = grain;
            delays[i] = .08 + .24 * x + .10 * seed;
            driftX[i] = 22 + seed * 58;
            driftY[i] = -(10 + noise(i + 211) * 42);
            dust.getChildren().add(grain);
        }
        timer = new AnimationTimer() {
            long start, last;
            int slowFrames;
            @Override public void handle(long now) {
                if (start == 0) start = now;
                if (now - start >= DURATION) { finish(); return; }
                if (last != 0 && now - last > 45_000_000L && ++slowFrames >= 2) {
                    // Weak/software rendering gets a single-image fade for the remaining time.
                    fadeOnly = true;
                    dust.setVisible(false);
                }
                last = now;
                draw((double) (now - start) / DURATION);
            }
        };
    }

    private void watch() {
        scene.widthProperty().addListener(resized);
        scene.heightProperty().addListener(resized);
        root.widthProperty().addListener(resized);
        root.heightProperty().addListener(resized);
        scene.rootProperty().addListener(resized);
        scene.windowProperty().addListener(resized);
        settings.reducedMotionProperty().addListener(motion);
        window.showingProperty().addListener(hidden);
        if (window instanceof Stage stage) stage.iconifiedProperty().addListener(hidden);
    }

    private static boolean iconified(javafx.stage.Window window) {
        return window instanceof Stage stage && stage.isIconified();
    }

    private void motionChanged() { if (settings.reducedMotion()) finish(); }
    private void windowChanged() {
        if (scene.getWindow() == null || !scene.getWindow().isShowing() || iconified(scene.getWindow())) finish();
    }

    private void draw(double progress) {
        // Only opacity/transform updates; no pixel loops, texture writes or Canvas redraws.
        previous.setOpacity(Math.pow(Math.max(0, 1 - progress), 1.35));
        if (fadeOnly) return;
        for (int i = 0; i < PARTICLES; i++) {
            double age = Math.max(0, Math.min(1, (progress - delays[i]) / (1 - delays[i])));
            particles[i].setOpacity(Math.sin(Math.PI * age) * .7);
            double drift = age * age;
            particles[i].setTranslateX(drift * driftX[i]);
            particles[i].setTranslateY(drift * driftY[i]);
        }
    }

    private static double noise(int index) {
        int hash = index * 0x45d9f3b;
        hash = (hash ^ (hash >>> 16)) * 0x45d9f3b;
        return (hash & 0xffff) / 65535.0;
    }

    private void finish() {
        if (finished) return;
        finished = true;
        timer.stop();
        root.getChildren().remove(overlay);
        previous.setImage(null);
        image = null;
        dust.getChildren().clear();
        overlay.getChildren().clear();
        java.util.Arrays.fill(particles, null);
        scene.widthProperty().removeListener(resized);
        scene.heightProperty().removeListener(resized);
        root.widthProperty().removeListener(resized);
        root.heightProperty().removeListener(resized);
        scene.rootProperty().removeListener(resized);
        scene.windowProperty().removeListener(resized);
        settings.reducedMotionProperty().removeListener(motion);
        if (window != null) {
            window.showingProperty().removeListener(hidden);
            if (window instanceof Stage stage) stage.iconifiedProperty().removeListener(hidden);
        }
        if (scene.getProperties().get(KEY) == this) scene.getProperties().remove(KEY);
    }
}
