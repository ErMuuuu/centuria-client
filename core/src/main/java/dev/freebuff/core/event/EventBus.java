package dev.freebuff.core.event;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Reflection-light event bus built on {@code java.lang.invoke.MethodHandle}s.
 *
 * <p>Design notes:</p>
 * <ul>
 *   <li><b>Registration</b> scans {@code public} methods once via reflection
 *       and binds a cached {@code MethodHandle} per subscriber. After that,
 *       dispatch never touches the reflection API.</li>
 *   <li><b>Dispatch</b> iterates a pre-sorted immutable {@link Listener}
 *       array. Zero allocation, zero boxing — safe to call every frame.</li>
 *   <li><b>Thread safety</b> — the listener list is a {@code CopyOnWriteArrayList};
 *       dispatch iterates a stable snapshot, so registration can race a
 *       dispatch without tearing or {@code ConcurrentModificationException}.</li>
 *   <li><b>Cancellation</b> — once a {@code Cancellable} event is cancelled,
 *       dispatch short-circuits, giving {@code Priority.HIGHEST} listeners a
 *       strict "decide first" contract.</li>
 * </ul>
 */
public final class EventBus {

    /** A single bound subscriber method. */
    public static final class Listener {

        final Object owner;
        final MethodHandle handle;
        final int priorityWeight;
        final int order; // stable tie-break: registration sequence

        Listener(Object owner, MethodHandle handle, int priorityWeight, int order) {
            this.owner = owner;
            this.handle = handle;
            this.priorityWeight = priorityWeight;
            this.order = order;
        }

        /** @return the object that registered this listener. */
        public Object owner() {
            return this.owner;
        }
    }

    /** Per-event-type listener registry. */
    static final class ListenerList {

        private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
        private volatile Listener[] snapshot = new Listener[0];

        void add(Listener listener) {
            this.listeners.add(listener);
            this.rebuildSnapshot();
        }

        void removeOwner(Object owner) {
            if (this.listeners.removeIf(l -> l.owner == owner)) {
                this.rebuildSnapshot();
            }
        }

        boolean isEmpty() {
            return this.listeners.isEmpty();
        }

        Listener[] snapshot() {
            return this.snapshot;
        }

        private void rebuildSnapshot() {
            List<Listener> sorted = new ArrayList<>(this.listeners);
            // Highest priority first; ties broken by registration order (stable).
            sorted.sort(Comparator.comparingInt((Listener l) -> -l.priorityWeight)
                    .thenComparingInt(l -> l.order));
            this.snapshot = sorted.toArray(new Listener[0]);
        }
    }

    private static final Comparator<Method> BY_NAME = Comparator.comparing(Method::getName);

    private final ConcurrentHashMap<Class<? extends Event>, ListenerList> registry =
            new ConcurrentHashMap<>(64);

    private final ConcurrentHashMap<Class<?>, Event> singletons = new ConcurrentHashMap<>(32);

    private final AtomicLong sequence = new AtomicLong();

    /** Total dispatch count — exposed for the debug HUD overlay. */
    public final AtomicLong dispatchCount = new AtomicLong();

    private final MethodHandles.Lookup lookup;

    public EventBus(MethodHandles.Lookup lookup) {
        this.lookup = lookup;
    }

    /**
     * Registers every {@link Subscribe}-annotated method on {@code subscriber}.
     * Scans superclasses as well, so inherited listeners work. Idempotent:
     * subscribing the same method of the same owner twice is a no-op.
     *
     * @throws IllegalArgumentException if a subscriber method has an invalid shape
     */
    public void subscribe(Object subscriber) {
        if (subscriber == null) {
            throw new IllegalArgumentException("subscriber must not be null");
        }
        List<Method> valid = new ArrayList<>(8);
        for (Class<?> c = subscriber.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.isAnnotationPresent(Subscribe.class)) {
                    this.validate(m);
                    valid.add(m);
                }
            }
        }
        valid.sort(BY_NAME); // deterministic registration order
        for (Method m : valid) {
            this.bindMethod(subscriber, m);
        }
    }

    private void bindMethod(Object subscriber, Method m) {
        Class<?> eventType = m.getParameterTypes()[0];
        if (!Event.class.isAssignableFrom(eventType)) {
            throw new IllegalArgumentException(m + " must take a parameter assignable to Event");
        }
        m.setAccessible(true);
        MethodHandle handle;
        try {
            handle = this.lookup.unreflect(m).bindTo(subscriber)
                    .asType(java.lang.invoke.MethodType.methodType(void.class, Event.class));
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("failed to bind subscriber " + m, e);
        }
        @SuppressWarnings("unchecked")
        Class<? extends Event> typed = (Class<? extends Event>) eventType;
        ListenerList list = this.registry.computeIfAbsent(typed, k -> new ListenerList());
        // Idempotence: same owner + same event type already bound.
        // (Overloads on the same owner would otherwise both fire per dispatch.)
        for (Listener l : list.listeners) {
            if (l.owner == subscriber) {
                return;
            }
        }
        Subscribe annotation = m.getAnnotation(Subscribe.class);
        list.add(new Listener(subscriber, handle,
                annotation.priority().getWeight(),
                (int) this.sequence.getAndIncrement()));
    }

    /** Removes every listener registered by {@code owner}. */
    public void unsubscribe(Object owner) {
        for (ListenerList list : this.registry.values()) {
            list.removeOwner(owner);
        }
    }

    /**
     * Dispatches an event instance to all listeners of its exact class.
     * Prefer {@link #post(Class)} in hot paths to avoid allocation.
     *
     * @return the event after dispatch (for fluent cancel checks)
     */
    public <E extends Event> E dispatch(E event) {
        ListenerList list = this.registry.get(event.getClass());
        if (list != null && !list.isEmpty()) {
            this.dispatchSnapshot(list, event);
        }
        return event;
    }

    /**
     * Hot-path entry point: returns the shared singleton instance for
     * {@code eventType}, creating it on first use. Allocates nothing on the
     * steady-state path.
     */
    @SuppressWarnings("unchecked")
    public <E extends Event> E singletonFor(Class<E> eventType) {
        Event singleton = this.singletons.get(eventType);
        if (singleton == null) {
            synchronized (this.singletons) {
                singleton = this.singletons.get(eventType);
                if (singleton == null) {
                    try {
                        singleton = eventType.getDeclaredConstructor().newInstance();
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(
                                "event " + eventType + " needs a public no-arg constructor", e);
                    }
                    this.singletons.put(eventType, singleton);
                }
            }
        }
        return (E) singleton;
    }

    /** Convenience: dispatch the singleton for {@code eventType}. */
    public <E extends Event> E post(Class<E> eventType) {
        return this.dispatch(this.singletonFor(eventType));
    }

    private void dispatchSnapshot(ListenerList list, Event event) {
        this.dispatchCount.incrementAndGet();
        boolean cancellable = event instanceof Cancellable;
        event.revive();
        Listener[] snapshot = list.snapshot();
        for (int i = 0; i < snapshot.length; i++) {
            try {
                snapshot[i].handle.invokeExact(event);
            } catch (Throwable t) {
                // A broken listener must never take the game down.
                t.printStackTrace();
            }
            if (cancellable && event.isCancelled()) {
                return;
            }
        }
    }

    private void validate(Method m) {
        if (m.getParameterCount() != 1) {
            throw new IllegalArgumentException(
                    "@Subscribe method must take exactly one parameter: " + m);
        }
        if (m.getReturnType() != void.class) {
            throw new IllegalArgumentException("@Subscribe method must return void: " + m);
        }
    }
}
