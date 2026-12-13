package dev.freebuff.core.event;

import java.lang.invoke.MethodHandles;

/**
 * Client-wide event facade. Modules, HUD elements and adapter hooks all
 * register against this single bus — one lookup object, one dispatch
 * pipeline, zero per-dispatch allocation.
 */
public final class EventManager {

    private static final EventBus BUS = new EventBus(MethodHandles.lookup());

    private EventManager() {
    }

    /** @return the shared bus. */
    public static EventBus bus() {
        return BUS;
    }

    /** Register an object's {@code @Subscribe} methods. */
    public static void register(Object subscriber) {
        BUS.subscribe(subscriber);
    }

    /** Unregister every listener owned by {@code owner}. */
    public static void unregister(Object owner) {
        BUS.unsubscribe(owner);
    }

    /** Dispatch an event instance. */
    public static <E extends Event> E post(E event) {
        return BUS.dispatch(event);
    }

    /** Dispatch the shared singleton instance of {@code eventType}. */
    public static <E extends Event> E post(Class<E> eventType) {
        return BUS.post(eventType);
    }
}
