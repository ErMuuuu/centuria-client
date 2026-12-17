package dev.freebuff.launcher.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.slf4j.LoggerFactory;

/** Per-user menu registration for complete portable packages; never changes game data. */
public final class DesktopRegistration {
    private DesktopRegistration() {}

    public static void registerPortable() {
        if (Boolean.getBoolean("centuria.development")
                || System.getProperty("centuria.dataRoot") != null
                || System.getenv("CENTURIA_DATA_ROOT") != null
                || !Boolean.parseBoolean(System.getProperty("centuria.desktopIntegration", "true"))) return;
        String executable = System.getProperty("jpackage.app-path");
        if (executable == null || executable.isBlank()) return;
        try {
            boolean windows = System.getProperty("os.name", "").startsWith("Windows");
            boolean linux = System.getProperty("os.name", "").startsWith("Linux");
            if (!windows && !linux) return;
            Path exe = Path.of(executable).toAbsolutePath().normalize();
            Path app = windows ? exe.getParent() : exe.getParent().getParent();
            Path root = app.getParent();
            // System-managed and bare app images have their own installation mechanisms.
            if (!Files.isRegularFile(root.resolve("release-info.json"))) return;
            Path helper = root.resolve(windows ? "Install-Shortcuts.ps1" : "Install-Shortcuts.sh");
            if (!Files.isRegularFile(helper)) return;
            ProcessBuilder builder;
            if (windows) {
                Path powershell = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
                builder = new ProcessBuilder(powershell.toString(), "-NoProfile", "-NonInteractive",
                        "-ExecutionPolicy", "Bypass", "-File", helper.toString(), "-MenuOnly");
            } else {
                builder = new ProcessBuilder("/usr/bin/bash", helper.toString(), "--menu-only");
            }
            Process process = builder.redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new java.io.IOException("Shortcut registration timed out");
            }
            if (process.exitValue() != 0) throw new java.io.IOException("Shortcut helper failed");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception unavailable) {
            LoggerFactory.getLogger(DesktopRegistration.class).warn("Could not register application menu shortcut; run Install-Shortcuts manually");
        }
    }
}
