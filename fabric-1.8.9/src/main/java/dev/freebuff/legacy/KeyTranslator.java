package dev.freebuff.legacy;

import org.lwjgl.input.Keyboard;

/**
 * Translates 1.8.9's LWJGL 2 {@link Keyboard} codes to GLFW codes so keybinds
 * are portable between the legacy and modern adapters (one config, two
 * targets).
 *
 * <p>Letters and digits already share codes; the table maps the special keys
 * Freebuff binds by default.</p>
 */
public final class KeyTranslator {

    private static final int[] LWJGL2_TO_GLFW = build();

    private KeyTranslator() {
    }

    private static int[] build() {
        int[] t = new int[256];
        java.util.Arrays.fill(t, -1);
        // Letters: KEY_A(32)..KEY_Z(57) -> GLFW 'A'(65).. 'Z'(90).
        for (int i = 0; i < 26; i++) {
            t[Keyboard.KEY_A + i] = 65 + i;
        }
        // Digits top row: KEY_0(11)..KEY_9(2 reversed order) map to 48..57.
        for (int i = 0; i < 10; i++) {
            t[Keyboard.KEY_0 + i] = 48 + i;
        }
        // Special keys (LWJGL2 -> GLFW).
        t[Keyboard.KEY_BACK] = 259;        // BACKSPACE
        t[Keyboard.KEY_LCONTROL] = 341;    // LEFT_CONTROL
        t[Keyboard.KEY_RCONTROL] = 345;    // RIGHT_CONTROL
        t[Keyboard.KEY_LSHIFT] = 340;      // LEFT_SHIFT
        t[Keyboard.KEY_RSHIFT] = 344;      // RIGHT_SHIFT
        t[Keyboard.KEY_LMENU] = 342;       // LEFT_ALT
        t[Keyboard.KEY_RMENU] = 346;       // RIGHT_ALT
        t[Keyboard.KEY_LMETA] = 343;       // LEFT_SUPER
        t[Keyboard.KEY_GRAVE] = 96;        // GRAVE
        t[Keyboard.KEY_TAB] = 258;
        t[Keyboard.KEY_RETURN] = 257;
        t[Keyboard.KEY_ESCAPE] = 256;
        t[Keyboard.KEY_UP] = 265;
        t[Keyboard.KEY_DOWN] = 264;
        t[Keyboard.KEY_LEFT] = 263;
        t[Keyboard.KEY_RIGHT] = 262;
        t[Keyboard.KEY_SPACE] = 32;
        return t;
    }

    /** @return the GLFW code for an LWJGL2 key code, or -1 if unknown. */
    public static int toGlfw(int lwjgl2Key) {
        return lwjgl2Key >= 0 && lwjgl2Key < LWJGL2_TO_GLFW.length
                ? LWJGL2_TO_GLFW[lwjgl2Key]
                : -1;
    }
}
