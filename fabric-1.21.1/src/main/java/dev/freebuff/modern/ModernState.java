package dev.freebuff.modern;

/**
 * Adapter-scoped mutable state shared between the entrypoint, hooks and
 * mixins. Kept in one place so mixins never depend on core internals.
 */
public final class ModernState {

    /** True once ClientBootstrap.start completed (set by the Activator). */
    public static boolean started;

    private ModernState() {
    }
}
