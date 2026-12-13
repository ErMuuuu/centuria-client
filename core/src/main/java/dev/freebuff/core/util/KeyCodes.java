package dev.freebuff.core.util;

import java.util.HashMap;
import java.util.Map;

/**
 * GLFW key codes used for keybinds (and names for the GUI).
 *
 * <p>The core only ever uses these constants; the legacy adapter translates
 * 1.8.9's LWJGL Keyboard codes to GLFW codes on input, so binds are portable
 * across targets and configs.</p>
 */
public final class KeyCodes {

    public static final int NONE = -1;
    public static final int A = 65;
    public static final int B = 66;
    public static final int C = 67;
    public static final int D = 68;
    public static final int E = 69;
    public static final int F = 70;
    public static final int G = 71;
    public static final int H = 72;
    public static final int I = 73;
    public static final int J = 74;
    public static final int K = 75;
    public static final int L = 76;
    public static final int M = 77;
    public static final int N = 78;
    public static final int O = 79;
    public static final int P = 80;
    public static final int Q = 81;
    public static final int R = 82;
    public static final int S = 83;
    public static final int T = 84;
    public static final int U = 85;
    public static final int V = 86;
    public static final int W = 87;
    public static final int X = 88;
    public static final int Y = 89;
    public static final int Z = 90;

    public static final int RIGHT_SHIFT = 344;
    public static final int RIGHT_CONTROL = 345;
    public static final int LEFT_ALT = 342;
    public static final int GRAVE = 96;

    private static final Map<Integer, String> NAMES;

    static {
        Map<Integer, String> m = new HashMap<>();
        String letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        for (int i = 0; i < letters.length(); i++) {
            m.put(A + i, letters.substring(i, i + 1));
        }
        m.put(RIGHT_SHIFT, "RSHIFT");
        m.put(RIGHT_CONTROL, "RCTRL");
        m.put(LEFT_ALT, "LALT");
        m.put(GRAVE, "GRAVE");
        NAMES = java.util.Collections.unmodifiableMap(m);
    }

    private KeyCodes() {
    }

    /** @return friendly name for a GLFW code, or null if unknown. */
    public static String name(int code) {
        String n = NAMES.get(code);
        return n == null ? null : n;
    }
}
