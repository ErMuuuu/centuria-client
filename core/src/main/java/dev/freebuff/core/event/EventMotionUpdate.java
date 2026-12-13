package dev.freebuff.core.event;

/**
 * Published around the player motion/tick update.
 *
 * <p>{@code phase == PRE} fires before the game reads the player's rotations —
 * mutating {@link #yaw} / {@link #pitch} here redirects the send.
 * {@code POST} fires after vanilla motion logic completes.</p>
 */
public final class EventMotionUpdate extends Event implements Cancellable {

    public enum Phase { PRE, POST }

    /** Which side of vanilla motion logic this dispatch is on. */
    public Phase phase;

    /** Player yaw that will be sent this tick (mutable in PRE). */
    public float yaw;

    /** Player pitch that will be sent this tick (mutable in PRE). */
    public float pitch;

    /** Whether the player is considered on-ground this tick. */
    public boolean onGround;

    /** Whether the client believes it is sprinting. */
    public boolean sprinting;
}
