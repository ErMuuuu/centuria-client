package dev.freebuff.modern.input;

/**
 * Tracks click timestamps for CPS and jump state. Zero-allocation: fixed-size
 * ring buffers indexed by modulo arithmetic.
 */
public final class InputState {

    private static final int WINDOW_MS = 1000;

    private final long[] leftClicks = new long[32];
    private int leftIdx;
    private final long[] rightClicks = new long[32];
    private int rightIdx;
    private boolean jumpHeld;

    /** Records a left click now. */
    public void recordLeftClick() {
        this.leftClicks[this.leftIdx++ % this.leftClicks.length] = System.currentTimeMillis();
    }

    /** Records a right click now. */
    public void recordRightClick() {
        this.rightClicks[this.rightIdx++ % this.rightClicks.length] = System.currentTimeMillis();
    }

    /** @return clicks in the last second on the left button. */
    public int cpsLeft() {
        return this.countRecent(this.leftClicks);
    }

    /** @return clicks in the last second on the right button. */
    public int cpsRight() {
        return this.countRecent(this.rightClicks);
    }

    public void setJumpHeld(boolean held) {
        this.jumpHeld = held;
    }

    public boolean jumpHeld() {
        return this.jumpHeld;
    }

    private int countRecent(long[] ring) {
        long cutoff = System.currentTimeMillis() - WINDOW_MS;
        int count = 0;
        for (long t : ring) {
            if (t > cutoff) {
                count++;
            }
        }
        return count;
    }
}
