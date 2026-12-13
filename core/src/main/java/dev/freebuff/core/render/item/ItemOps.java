package dev.freebuff.core.render.item;

/**
 * Version-agnostic item rendering hooks for HUD elements (ArmorStatus).
 */
public interface ItemOps {

    /**
     * Draws an inventory slot's stack at design-pixel coordinates.
     * A null or empty stack draws nothing.
     *
     * @param slot vanilla slot index (armor slots are 5..8 on both targets)
     * @param overlayCount true to draw the vanilla durability/count overlay
     */
    void drawArmorSlot(int slot, float x, float y, float size, boolean overlayCount);

    /** @return true if the armor slot holds a non-empty stack. */
    boolean hasArmorSlot(int slot);

    /**
     * @return durability fraction [0,1] of the stack in the armor slot, or -1
     * when the slot is empty or the item is not damageable.
     */
    float armorSlotDurability(int slot);
}
