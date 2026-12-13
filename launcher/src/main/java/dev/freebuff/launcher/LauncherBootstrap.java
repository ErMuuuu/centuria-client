package dev.freebuff.launcher;

import javafx.application.Application;

/**
 * Bootstrap entrypoint for packaged launches (jpackage .exe, installDist
 * scripts). The JDK launcher refuses to start a class that extends
 * {@link javafx.application.Application} when JavaFX is on the classpath
 * ("JavaFX runtime components are missing") — packaged builds run without
 * a module path, so {@code main} must live on a plain class and hand off
 * through {@link Application#launch}. {@code :launcher:run} keeps working:
 * Gradle's run task resolves the real application main class, which
 * remains {@link LauncherApp}.
 */
public final class LauncherBootstrap {

    public static void main(String[] args) {
        dev.freebuff.launcher.ui.DesktopIdentity.beforeToolkit();
        Application.launch(LauncherApp.class, args);
    }

    private LauncherBootstrap() {
    }
}
