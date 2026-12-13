package dev.freebuff.core.event;

/**
 * Base type for every Centuria event.
 *
 * <p>Instances are <b>singletons</b> (one per event type, owned by
 * {@link EventBus#singletonFor(Class)}): listeners must read, never cache or
 * mutate state across calls. This zero-allocation design is deliberate — the
 * event bus never allocates during a tick or frame.</p>
 */
public abstract class Event {

    private boolean cancelled;

    /**
     * @return true if this event was cancelled by a listener with
     * {@link #cancel()}. Cancellation only has meaning for events that support
     * it; for others it is ignored.
     */
    public final boolean isCancelled() {
        return this.cancelled;
    }

    /** Cancels the event (no-op for events that do not support cancellation). */
    public final void cancel() {
        this.cancelled = true;
    }

    /** Clears cancellation; called by publishers before re-dispatching the singleton. */
    public final Event revive() {
        this.cancelled = false;
        return this;
    }
}
