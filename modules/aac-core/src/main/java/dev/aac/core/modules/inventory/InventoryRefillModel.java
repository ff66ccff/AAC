package dev.aac.core.modules.inventory;

import java.util.List;
import java.util.Locale;

/** Selects inventory slots that can refill a hotbar item group. */
public final class InventoryRefillModel {
    private InventoryRefillModel() {
    }

    /**
     * Returns the first matching inventory slot when the hotbar is below the required count.
     * A null or empty keyword never matches, and a non-positive minimum count is treated as one.
     */
    public static int findInventorySlot(List<String> inventorySlots, List<String> hotbarSlots,
                                        String keyword, int minHotbarCount) {
        if (keyword == null || keyword.isEmpty()) {
            return -1;
        }
        int minimum = minHotbarCount <= 0 ? 1 : minHotbarCount;
        if (countMatching(hotbarSlots, keyword) >= minimum || inventorySlots == null) {
            return -1;
        }
        String key = keyword.toLowerCase(Locale.ROOT);
        for (int i = 0; i < inventorySlots.size(); i++) {
            String name = inventorySlots.get(i);
            if (name != null && !name.isEmpty()
                    && name.toLowerCase(Locale.ROOT).contains(key)) {
                return i;
            }
        }
        return -1;
    }

    /** Returns whether a matching inventory slot is needed to refill the hotbar. */
    public static boolean needsRefill(List<String> inventorySlots, List<String> hotbarSlots,
                                      String keyword, int minHotbarCount) {
        return findInventorySlot(inventorySlots, hotbarSlots, keyword, minHotbarCount) != -1;
    }

    /** Counts non-empty slots whose names contain the keyword, ignoring case. */
    public static int countMatching(List<String> slots, String keyword) {
        if (slots == null || keyword == null || keyword.isEmpty()) {
            return 0;
        }
        String key = keyword.toLowerCase(Locale.ROOT);
        int count = 0;
        for (String name : slots) {
            if (name != null && !name.isEmpty()
                    && name.toLowerCase(Locale.ROOT).contains(key)) {
                count++;
            }
        }
        return count;
    }
}
