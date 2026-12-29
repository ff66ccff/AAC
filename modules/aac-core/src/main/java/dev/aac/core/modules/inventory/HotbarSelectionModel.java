package dev.aac.core.modules.inventory;

import java.util.List;
import java.util.Locale;

/** Selects hotbar slots by item name and remaining durability. */
public final class HotbarSelectionModel {
    private HotbarSelectionModel() {
    }

    /** Immutable snapshot of one hotbar slot. */
    public static final class Slot {
        public final String name;
        public final int count;
        public final int durability;
        public final int maxDurability;

        /** Replaces a missing name with an empty string and clamps negative values to zero. */
        public Slot(String name, int count, int durability, int maxDurability) {
            this.name = name == null ? "" : name;
            this.count = Math.max(0, count);
            this.durability = Math.max(0, durability);
            this.maxDurability = Math.max(0, maxDurability);
        }
    }

    /**
     * Keeps a usable current match, otherwise selects the most durable match.
     * A null or blank keyword keeps any valid current index, or returns -1.
     * Spaces in a nonblank keyword are part of the case-insensitive substring.
     */
    public static int find(List<Slot> slots, String keyword, int currentSlot) {
        if (slots == null || slots.isEmpty()) {
            return -1;
        }
        if (currentSlot < 0 || currentSlot >= slots.size()) {
            currentSlot = -1;
        }
        if (keyword == null || keyword.codePoints().allMatch(Character::isWhitespace)) {
            return currentSlot;
        }
        String key = keyword.toLowerCase(Locale.ROOT);
        if (currentSlot >= 0 && matches(slots.get(currentSlot), key)) {
            return currentSlot;
        }

        int best = -1;
        long bestRemaining = 0;
        long bestMax = 1;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (!matches(slot, key)) {
                continue;
            }
            // Compare exact fractions, counting items without durability as 1/1.
            long remaining = slot.maxDurability == 0 ? 1 : slot.durability;
            long max = slot.maxDurability == 0 ? 1 : slot.maxDurability;
            if (remaining * bestMax > bestRemaining * max) {
                best = i;
                bestRemaining = remaining;
                bestMax = max;
            }
        }
        return best;
    }

    /** Returns the first missing, unnamed or depleted slot, or -1 if none exists. */
    public static int emptySlot(List<Slot> slots) {
        if (slots == null) {
            return -1;
        }
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot == null || slot.name.isEmpty() || slot.count == 0) {
                return i;
            }
        }
        return -1;
    }

    /** Returns the first match with the highest durability ratio, or -1 if none exists. */
    public static int bestDurability(List<Slot> slots, String keyword) {
        return find(slots, keyword, -1);
    }

    private static boolean matches(Slot slot, String key) {
        return slot != null && slot.count > 0
                && (slot.maxDurability == 0 || slot.durability > 0)
                && slot.name.toLowerCase(Locale.ROOT).contains(key);
    }
}
