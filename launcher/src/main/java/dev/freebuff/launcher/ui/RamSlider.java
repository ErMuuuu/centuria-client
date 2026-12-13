package dev.freebuff.launcher.ui;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;

/**
 * Custom RAM limiter bar: a self-drawn track + accent fill + thumb on a
 * <b>fixed-size</b> {@link Canvas}. It replaces the JavaFX {@code Slider}
 * whose skin kept escaping its layout row — its track painted across the
 * entire window, over the sidebar, blocking tab clicks. A Canvas paints
 * strictly inside its own pixel buffer and its size is pinned
 * (min = pref = max), so that overflow failure mode is structurally
 * impossible.
 *
 * <p>Interaction: click anywhere on the bar to jump, drag the thumb,
 * or focus it and use the arrow keys (±512 MB). Values snap to
 * {@code step} increments. The fill follows the user's accent color via
 * {@link #setAccent}.</p>
 */
public final class RamSlider extends Canvas {

    private static final double WIDTH = 420;
    private static final double HEIGHT = 26;
    private static final double THUMB_R = 8.5;
    private static final double TRACK_H = 7;

    private final double min;
    private final double max;
    private final double step;

    private final DoubleProperty value = new SimpleDoubleProperty();
    private final javafx.beans.property.BooleanProperty valueChanging=new javafx.beans.property.SimpleBooleanProperty();
    public javafx.beans.property.BooleanProperty valueChangingProperty(){return valueChanging;}
    public boolean isValueChanging(){return valueChanging.get();}
    private final ObjectProperty<Color> accent = new SimpleObjectProperty<>(Color.web("#7c6cff"));

    /** @param step snap increment in the same units as min/max (MB). */
    public RamSlider(double min, double max, double value, double step) {
        super(WIDTH, HEIGHT);
        getStyleClass().add("ram-slider");
        this.min = min;
        this.max = max;
        this.step = step;

        // Canvas is non-resizable by default: layout parents place it at
        // its fixed 420x26 buffer size and can never stretch it — the
        // overflow failure mode of the old Slider skin is impossible here.
        setCursor(Cursor.HAND);
        setFocusTraversable(true);

        this.value.addListener((obs, old, val) -> draw());
        this.accent.addListener((obs, old, val) -> draw());
        widthProperty().addListener((obs,old,width)->draw());

        addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
            valueChanging.set(true);
            trackToValue(e.getX());
            requestFocus();
            e.consume();
        });
        addEventHandler(MouseEvent.MOUSE_DRAGGED, e -> trackToValue(e.getX()));
        addEventHandler(MouseEvent.MOUSE_RELEASED,e->valueChanging.set(false));
        focusedProperty().addListener((o,old,focused)->{if(!focused)valueChanging.set(false);});
        sceneProperty().addListener((o,old,scene)->{if(scene==null)valueChanging.set(false);});
        setOnKeyPressed(this::onKey);

        this.value.set(clampSnap(value));
        draw();
    }

    /** The selected value (already snapped), observable for bindings. */
    public DoubleProperty valueProperty() {
        return this.value;
    }

    public double getValue() {
        return this.value.get();
    }

    public void setValue(double newValue) {
        this.value.set(clampSnap(newValue));
    }

    /** Sets the fill color (the user's accent theme color). */
    public void setAccent(Color color) {
        this.accent.set(color);
    }

    private void onKey(KeyEvent e) {
        double delta = 0;
        if (e.getCode() == KeyCode.LEFT || e.getCode() == KeyCode.DOWN) {
            delta = -this.step;
        } else if (e.getCode() == KeyCode.RIGHT || e.getCode() == KeyCode.UP) {
            delta = this.step;
        }
        if (delta != 0) {
            this.value.set(clampSnap(getValue() + delta));
            e.consume();
        }
    }

    /** Maps a click/drag X inside the bar to a snapped value. */
    private void trackToValue(double x) {
        double usable = Math.max(1,getWidth() - 2 * THUMB_R);
        double fraction = (x - THUMB_R) / usable;
        this.value.set(clampSnap(this.min + fraction * (this.max - this.min)));
    }

    private double clampSnap(double raw) {
        double clamped = Math.max(this.min, Math.min(this.max, raw));
        double snapped = Math.round((clamped - this.min) / this.step) * this.step + this.min;
        return Math.max(this.min, Math.min(this.max, snapped));
    }

    // ------------------------------------------------------------------
    // Painting (never leaves this node's 420x26 buffer)
    // ------------------------------------------------------------------

    private void draw() {
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), HEIGHT);

        double cy = HEIGHT / 2.0;
        double usable = Math.max(1,getWidth() - 2 * THUMB_R);
        double fraction = this.max > this.min
                ? (getValue() - this.min) / (this.max - this.min) : 0;
        fraction = Math.max(0, Math.min(1, fraction));

        Color accentColor = this.accent.get();
        Color track = accentColor.deriveColor(0, 0.4, 0.24, 1);   // dark tinted
        Color trackEdge = accentColor.deriveColor(0, 0.4, 0.15, 1);
        Color fill = accentColor;

        // Track.
        g.setFill(track);
        roundRect(g, THUMB_R, cy - TRACK_H / 2, usable, TRACK_H, TRACK_H / 2);
        g.fill();
        g.setStroke(trackEdge);
        g.setLineWidth(1);
        roundRect(g, THUMB_R + 0.5, cy - TRACK_H / 2 + 0.5, usable - 1, TRACK_H - 1, TRACK_H / 2);
        g.stroke();

        // Fill up to the thumb.
        if (fraction > 0) {
            g.setFill(fill);
            roundRect(g, THUMB_R, cy - TRACK_H / 2,
                    Math.max(TRACK_H, usable * fraction), TRACK_H, TRACK_H / 2);
            g.fill();
        }

        // Thumb: soft shadow + white circle.
        double tx = THUMB_R + usable * fraction;
        g.setFill(Color.web("rgba(0,0,0,0.35)"));
        g.fillOval(tx - THUMB_R + 1, cy - THUMB_R + 2, THUMB_R * 2, THUMB_R * 2);
        g.setFill(Color.WHITE);
        g.fillOval(tx - THUMB_R, cy - THUMB_R, THUMB_R * 2, THUMB_R * 2);
    }

    /** Rounded-rect path helper for the Canvas GraphicsContext. */
    private static void roundRect(GraphicsContext g, double x, double y,
                                  double width, double height, double radius) {
        double r = Math.min(radius, width / 2);
        g.beginPath();
        g.moveTo(x + r, y);
        g.arcTo(x + width, y, x + width, y + height, r);
        g.arcTo(x + width, y + height, x, y + height, r);
        g.arcTo(x, y + height, x, y, r);
        g.arcTo(x, y, x + width, y, r);
        g.closePath();
    }
}
