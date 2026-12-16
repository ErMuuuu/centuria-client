package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.config.SettingsStore;
import javafx.animation.AnimationTimer;
import javafx.beans.InvalidationListener;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.transform.Transform;

/** A bounded snapshot dissolves into drifting grains, revealing the live new theme below. */
final class ThemeDissolve {
    private static final Object KEY = new Object();
    private static final long DURATION = 1_100_000_000L;
    private final Scene scene;
    private final StackPane root;
    private final SettingsStore settings;
    private final Canvas canvas;
    private WritableImage image, mask;
    private int[] original, fading;
    private double[] delays;
    private final int pixelWidth, pixelHeight;
    private final double width, height, scale;
    private static final int GRAIN = 5;
    private final int columns, rows;
    private final InvalidationListener resized = ignored -> finish();
    private final InvalidationListener motion = ignored -> motionChanged();
    private final InvalidationListener hidden = ignored -> windowChanged();
    private final AnimationTimer timer;
    private final javafx.stage.Window window;
    private boolean finished;

    static void cancel(Scene scene) {
        Object old = scene.getProperties().get(KEY);
        if (old instanceof ThemeDissolve transition) transition.finish();
    }

    static void play(Scene scene, SettingsStore settings, Runnable restyle) {
        cancel(scene);
        if (!(scene.getRoot() instanceof StackPane root) || scene.getWindow() == null
                || !scene.getWindow().isShowing() || settings.reducedMotion()
                || !UiMotion.allowed(root) || root.getWidth() < 1 || root.getHeight() < 1) {
            restyle.run();
            return;
        }
        ThemeDissolve transition;
        try {
            transition = new ThemeDissolve(scene, root, settings);
        } catch (RuntimeException snapshotUnavailable) {
            restyle.run();
            return;
        }
        // Capture before changing any CSS; the screenshot covers the first restyle pulse.
        restyle.run();
        scene.getProperties().put(KEY, transition);
        root.getChildren().add(transition.canvas);
        transition.watch();
        transition.timer.start();
    }

    private ThemeDissolve(Scene scene, StackPane root, SettingsStore settings) {
        this.scene = scene;
        this.root = root;
        this.settings = settings;
        this.window = scene.getWindow();
        width = root.getWidth();
        height = root.getHeight();
        // One capped image upload per frame and at most 900 drifting grains.
        scale = Math.min(1, Math.sqrt(1_500_000 / (width * height)));
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        parameters.setViewport(new javafx.geometry.Rectangle2D(0, 0,
                Math.ceil(width * scale), Math.ceil(height * scale)));
        parameters.setTransform(Transform.scale(scale, scale));
        image = root.snapshot(parameters, null);
        pixelWidth = (int) image.getWidth();
        pixelHeight = (int) image.getHeight();
        columns = (pixelWidth + GRAIN - 1) / GRAIN;
        rows = (pixelHeight + GRAIN - 1) / GRAIN;
        original = new int[pixelWidth * pixelHeight];
        fading = new int[original.length];
        image.getPixelReader().getPixels(0, 0, pixelWidth, pixelHeight,
                javafx.scene.image.PixelFormat.getIntArgbInstance(), original, 0, pixelWidth);
        mask = new WritableImage(pixelWidth, pixelHeight);
        delays = new double[columns * rows];
        for (int i = 0; i < delays.length; i++) {
            // Uneven diagonal front: neighboring grains break apart at different times.
            delays[i] = .37 * (i % columns) / Math.max(1, columns - 1)
                    + .09 * (i / columns) / Math.max(1, rows - 1) + .25 * noise(i);
        }
        canvas = new Canvas(width, height);
        canvas.setId("theme-dissolve");
        canvas.setManaged(false);
        canvas.setMouseTransparent(true);
        canvas.setFocusTraversable(false);
        draw(0);
        timer = new AnimationTimer() {
            long start, last;
            @Override public void handle(long now) {
                if (start == 0) start = now;
                if (now - start >= DURATION) { finish(); return; }
                if (now - last < 30_000_000L) return;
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
    }

    private void motionChanged() { if (settings.reducedMotion()) finish(); }
    private void windowChanged() { if (scene.getWindow() == null || !scene.getWindow().isShowing()) finish(); }

    private void draw(double progress) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, width, height);
        if (progress == 0) { g.drawImage(image, 0, 0, width, height); return; }
        for (int row = 0; row < rows; row++) for (int column = 0; column < columns; column++) {
            int cell = row * columns + column;
            double age = Math.max(0, (progress - delays[cell]) / (1 - delays[cell]));
            int opacity = (int) (255 * (1 - Math.min(1, age * 2.7)));
            int x = column * GRAIN, y = row * GRAIN;
            int right = Math.min(pixelWidth, x + GRAIN), bottom = Math.min(pixelHeight, y + GRAIN);
            for (int py = y; py < bottom; py++) {
                int start = py * pixelWidth + x, end = py * pixelWidth + right;
                if (opacity == 0) java.util.Arrays.fill(fading, start, end, 0);
                else for (int pixel = start; pixel < end; pixel++) {
                    int value = original[pixel];
                    fading[pixel] = (value & 0x00ffffff) | (((value >>> 24) * opacity / 255) << 24);
                }
            }
        }
        mask.getPixelWriter().setPixels(0, 0, pixelWidth, pixelHeight,
                javafx.scene.image.PixelFormat.getIntArgbInstance(), fading, 0, pixelWidth);
        g.drawImage(mask, 0, 0, width, height);
        int grains = Math.min(900, delays.length / 4);
        for (int grain = 0; grain < grains; grain++) {
            int index = (grain * 7919) % delays.length;
            double age = (progress - delays[index]) / (1 - delays[index]);
            if (age <= 0 || age >= 1) continue;
            double seed = noise(index + 101);
            double sx = (index % columns) * GRAIN, sy = (index / columns) * GRAIN;
            double size = (1.5 + seed * 2.5) * (1 - age * .65);
            double drift = age * age;
            g.setGlobalAlpha(Math.min(1, age * 7) * (1 - age));
            g.drawImage(image, sx, sy, Math.min(2, pixelWidth - sx), Math.min(2, pixelHeight - sy),
                    sx / scale + drift * (30 + seed * 110),
                    sy / scale - drift * (12 + seed * 65), size, size);
        }
        g.setGlobalAlpha(1);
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
        root.getChildren().remove(canvas);
        image = null;
        mask = null;
        original = fading = null;
        delays = null;
        scene.widthProperty().removeListener(resized);
        scene.heightProperty().removeListener(resized);
        root.widthProperty().removeListener(resized);
        root.heightProperty().removeListener(resized);
        scene.rootProperty().removeListener(resized);
        scene.windowProperty().removeListener(resized);
        settings.reducedMotionProperty().removeListener(motion);
        window.showingProperty().removeListener(hidden);
        if (scene.getProperties().get(KEY) == this) scene.getProperties().remove(KEY);
    }
}
