package dev.freebuff.core.event;

/**
 * Published on raw key state transitions (press and release) from the input
 * hook. Cancellation stops the vanilla key-binding handler from seeing the
 * press — the ClickGUI uses this to swallow keys while open.
 */
public final class EventKeyInput extends Event implements Cancellable {

    /** Platform key code (GLFW code on 1.21.x, Keyboard code on 1.8.9). */
    public int key;

    /** GLFW-style scancode; 0 when the backend does not provide one. */
    public int scancode;

    /** 0 = release, 1 = press, 2 = repeat (GLFW action semantics). */
    public int action;

    /** GLFW-style modifier bitfield. */
    public int modifiers;
}
