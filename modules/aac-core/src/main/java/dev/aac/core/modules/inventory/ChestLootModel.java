package dev.aac.core.modules.inventory;

import java.util.Locale;

/** Applies value, junk, slot, and selection limits to chest loot. */
public final class ChestLootModel {
    private static final String[] JUNK_KEYWORDS = {
        "dirt", "cobblestone", "seeds", "feather", "rotten_flesh", "stick", "string"
    };

    private boolean takeJunk;
    private int minValue = 1;
    private int maxSlots = 8;
    private int taken;

    /** Enables or disables taking items that match the junk keywords. */
    public void setTakeJunk(boolean takeJunk) {
        this.takeJunk = takeJunk;
    }

    /** Sets the minimum item value, clamped to the range 0 through 100. */
    public void setMinValue(int value) {
        minValue = clamp(value, 0, 100);
    }

    /** Sets the maximum number of items, clamped to the range 1 through 36. */
    public void setMaxSlots(int n) {
        maxSlots = clamp(n, 1, 36);
    }

    /** Returns whether an item can be taken and records it when accepted. */
    public boolean shouldTake(String itemName, int slotIndex, int slotsFree, int value) {
        if (itemName == null || itemName.trim().isEmpty()) {
            return false;
        }
        if (slotsFree <= 0 || slotIndex < 0 || slotIndex >= 36) {
            return false;
        }
        if (value < minValue || taken >= maxSlots) {
            return false;
        }

        String name = itemName.toLowerCase(Locale.ROOT);
        if (!takeJunk && containsJunkKeyword(name)) {
            return false;
        }
        taken++;
        return true;
    }

    /** Returns the number of items accepted since the last reset. */
    public int taken() {
        return taken;
    }

    /** Clears the number of accepted items. */
    public void reset() {
        taken = 0;
    }

    private static boolean containsJunkKeyword(String name) {
        for (String keyword : JUNK_KEYWORDS) {
            if (name.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
