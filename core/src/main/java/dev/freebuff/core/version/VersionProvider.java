package dev.freebuff.core.version;

/**
 * Registry for the active {@link MinecraftAdapter}.
 *
 * <p>Each adapter project contains an {@code Activator} entrypoint that calls
 * {@link #install(MinecraftAdapter)} before any core subsystem boots. Core
 * code resolves the adapter through {@link #get()}.</p>
 */
public final class VersionProvider {

    private static volatile MinecraftAdapter adapter;

    private VersionProvider() {
    }

    public static void install(MinecraftAdapter impl) {
        if (impl == null) {
            throw new IllegalArgumentException("adapter must not be null");
        }
        if (adapter != null && adapter.getClass() != impl.getClass()) {
            throw new IllegalStateException(
                    "Centuria adapter already installed: " + adapter.getClass().getName());
        }
        adapter = impl;
    }

    /** @return the installed adapter. */
    public static MinecraftAdapter get() {
        MinecraftAdapter a = adapter;
        if (a == null) {
            throw new IllegalStateException(
                    "Centuria adapter not installed yet — was ClientBootstrap.run() invoked on init?");
        }
        return a;
    }

    /** @return true once an adapter is installed (used by early-render guards). */
    public static boolean isReady() {
        return adapter != null;
    }
}
