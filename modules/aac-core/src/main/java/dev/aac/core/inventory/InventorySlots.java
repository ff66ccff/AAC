package dev.aac.core.inventory;

/** Provides constants and coordinate helpers for player inventory slots. */
public final class InventorySlots {
    public static final int HOTBAR_SIZE = 9;
    public static final int MAIN_SIZE = 36;
    public static final int ARMOR_SIZE = 4;
    public static final int CRAFT_SIZE = 5;

    private InventorySlots() {
    }

    /** Returns whether the slot is one of the nine hotbar slots, 0 through 8. */
    public static boolean isHotbar(int slot) {
        return slot >= 0 && slot < HOTBAR_SIZE;
    }

    /** Returns whether the slot is in the main inventory, 9 through 35. */
    public static boolean isMainInventory(int slot) {
        return slot >= HOTBAR_SIZE && slot < MAIN_SIZE;
    }

    /** Returns whether the slot is one of the four armor slots, 36 through 39. */
    public static boolean isArmor(int slot) {
        return slot >= MAIN_SIZE && slot < MAIN_SIZE + ARMOR_SIZE;
    }

    /**
     * Maps a hotbar index to its player inventory container slot.
     * Minecraft uses container slots 36 through 44 for the hotbar, 9 through
     * 35 for the main inventory, and 5 through 8 for armor slots.
     */
    public static int containerSlotForHotbar(int hotbarIndex) {
        return hotbarIndex + 36;
    }

    /** Returns the center coordinates of a hotbar slot at the bottom of a screen. */
    public static double[] hotbarCenter(int index, double screenX, double screenY,
                                        double slotPx) {
        double x = screenX / 2.0D + (index - 4) * slotPx;
        double y = screenY - slotPx / 2.0D;
        return new double[] {x, y};
    }

    /** Returns the absolute slot distance between two inventory positions. */
    public static int distanceToSlot(int slot, int currentSlot) {
        return Math.abs(slot - currentSlot);
    }
}
