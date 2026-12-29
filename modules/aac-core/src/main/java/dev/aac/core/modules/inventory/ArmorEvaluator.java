package dev.aac.core.modules.inventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Compares armor items and selects upgrades without game-specific dependencies. */
public final class ArmorEvaluator {
    private ArmorEvaluator() {
    }

    /** Armor slots in equipment order. */
    public enum Slot { HELMET, CHESTPLATE, LEGGINGS, BOOTS }

    /** Plain armor data used by the evaluator. */
    public static final class Item {
        public final Slot slot;
        public final String name;
        public final int materialTier;
        public final int defensePoints;
        public final int durability;
        public final int maxDurability;
        public final boolean unbreakable;

        public Item(Slot slot, String name, int materialTier, int defensePoints, int durability,
                    int maxDurability, boolean unbreakable) {
            this.slot = slot;
            this.name = name;
            this.materialTier = materialTier;
            this.defensePoints = defensePoints;
            this.durability = durability;
            this.maxDurability = maxDurability;
            this.unbreakable = unbreakable;
        }
    }

    /** Returns the numeric quality score of an item, or -1 for null. */
    public static double score(Item item) {
        if (item == null) {
            return -1.0D;
        }
        double ratio = item.maxDurability <= 0 ? 1.0D
                : clamp((double) item.durability / item.maxDurability, 0.0D, 1.0D);
        return item.defensePoints * 10.0D + item.materialTier * 6.0D + ratio * 8.0D
                + (item.unbreakable ? 20.0D : 0.0D);
    }

    /** Returns whether candidate is a meaningful upgrade over current in the same slot. */
    public static boolean isBetter(Item candidate, Item current) {
        if (current == null) {
            return candidate != null;
        }
        if (candidate == null || candidate.slot != current.slot) {
            return false;
        }
        return score(candidate) > score(current) + 1.0e-9D;
    }

    /** Compares items by descending score, treating null as the worst item. */
    public static int compare(Item a, Item b) {
        if (a == null) {
            return b == null ? 0 : 1;
        }
        if (b == null) {
            return -1;
        }
        return Double.compare(score(b), score(a));
    }

    /** Selects the best item for each slot present in the input. */
    public static Map<Slot, Item> bestLoadout(List<Item> items) {
        EnumMap<Slot, Item> result = new EnumMap<Slot, Item>(Slot.class);
        if (items != null) {
            for (Item item : items) {
                if (item == null || item.slot == null) {
                    continue;
                }
                Item current = result.get(item.slot);
                if (current == null || isBetter(item, current)) {
                    result.put(item.slot, item);
                }
            }
        }
        return Collections.unmodifiableMap(new EnumMap<Slot, Item>(result));
    }

    /** Returns the best eligible upgrade for each slot in slot order. */
    public static List<Item> upgradePlan(Map<Slot, Item> equipped, List<Item> inventory) {
        EnumMap<Slot, Item> upgrades = new EnumMap<Slot, Item>(Slot.class);
        if (inventory != null) {
            for (Item item : inventory) {
                if (item == null || item.slot == null) {
                    continue;
                }
                Item current = equipped == null ? null : equipped.get(item.slot);
                if (current != null && !isBetter(item, current)) {
                    continue;
                }
                Item selected = upgrades.get(item.slot);
                if (selected == null || isBetter(item, selected)) {
                    upgrades.put(item.slot, item);
                }
            }
        }
        List<Item> result = new ArrayList<Item>();
        for (Slot slot : Slot.values()) {
            Item item = upgrades.get(slot);
            if (item != null) {
                result.add(item);
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
