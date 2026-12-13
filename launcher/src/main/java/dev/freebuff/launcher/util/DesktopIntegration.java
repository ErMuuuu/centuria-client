package dev.freebuff.launcher.util;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;

/** Opens the user's default browser/file manager, including KDE and Wayland sessions. */
public final class DesktopIntegration {
    private DesktopIntegration() {}
    public static void browse(URI uri) throws IOException {
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme()))
            throw new IOException("Unsupported browser address");
        if (Os.current() == Os.LINUX) { xdgOpen(uri.toASCIIString()); return; }
        Desktop.getDesktop().browse(uri);
    }
    public static void open(Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        if (Os.current() == Os.LINUX) { xdgOpen(absolute.toString()); return; }
        Desktop.getDesktop().open(absolute.toFile());
    }
    private static void xdgOpen(String target) throws IOException {
        new ProcessBuilder("xdg-open", target).redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
    }
}
