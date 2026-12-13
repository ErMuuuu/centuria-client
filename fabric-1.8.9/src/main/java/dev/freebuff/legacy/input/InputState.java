package dev.freebuff.legacy.input;

/**
 * Tracks click timestamps for CPS. Fixed-size ring buffers, zero allocation
 * in the click path.
 */
public final class InputState {

    private static final int WINDOW_MS = 1000;

    private final long[] leftClicks = new long[32];
    private int leftIdx;
    private final long[] rightClicks = new long[32];
    private int rightIdx;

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
