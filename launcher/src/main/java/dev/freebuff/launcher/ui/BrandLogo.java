package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.config.SettingsStore;
import javafx.beans.binding.Bindings;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

/** The supplied Centuria artwork, following the resolved application theme. */
public final class BrandLogo extends StackPane {
    private static final Image DARK = load("dark");
    private static final Image LIGHT = load("light");

    public BrandLogo(SettingsStore settings) { this(settings, 80); }

    public BrandLogo(SettingsStore settings, double size) {
        ImageView image = new ImageView();
        image.setFitWidth(size);
        image.setFitHeight(size);
        image.setPreserveRatio(true);
        image.setSmooth(true);
        var dark = Theme.darkMode(settings);
        image.imageProperty().bind(Bindings.createObjectBinding(
                () -> dark.get() ? DARK : LIGHT, dark));
        getChildren().add(image);
        setMinSize(size, size);
        setPrefSize(size, size);
        setMaxSize(size, size);
        getStyleClass().add("brand-logo");
    }

    private static Image load(String theme) {
        return new Image(BrandLogo.class.getResourceAsStream("/images/centuria-logo-" + theme + ".png"));
    }

    public static Image markImage(boolean dark) { return dark ? DARK : LIGHT; }
}