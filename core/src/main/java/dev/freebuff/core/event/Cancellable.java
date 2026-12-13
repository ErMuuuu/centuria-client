package dev.freebuff.core.event;

/**
 * Marker interface: an event whose {@link Event#cancel()} actually changes
 * what the publisher does next (e.g. skip a packet, skip vanilla logic).
 *
 * <p>Publishers are expected to check {@code isCancelled()} after dispatch.
 * The bus also short-circuits dispatch once a {@code Cancellable} event is
 * cancelled to give listeners a strict priority contract.</p>
 */
public interface Cancellable {
}
