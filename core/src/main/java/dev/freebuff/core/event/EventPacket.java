package dev.freebuff.core.event;

/**
 * Published for every clientbound packet read and serverbound packet write.
 * Cancellation drops the packet before vanilla processing (RECEIVE) or before
 * it hits the socket (SEND).
 */
public final class EventPacket extends Event implements Cancellable {

    public enum Direction { SEND, RECEIVE }

    /** Which direction the packet travels. */
    public Direction direction;

    /**
     * The raw packet object in the running version's namespace
     * ({@code net.minecraft.network.packet...} on 1.21.1,
     * {@code net.minecraft.network.play...} on 1.8.9). Cast it in a listener
     * guarded by a version check.
     */
    public Object packet;

    /** Human-readable class simple name — avoids version-specific instanceof chains in HUDs. */
    public String packetName;

    /**
     * Convenience flag set by the adapter when the packet is one of the
     * movement/state packets (the most commonly filtered family).
     */
    public boolean movementRelated;
}
