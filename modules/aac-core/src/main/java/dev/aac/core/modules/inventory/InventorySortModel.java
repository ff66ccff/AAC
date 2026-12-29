package dev.aac.core.modules.inventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sorts inventory items and plans which repeated names to discard. */
public final class InventorySortModel {
    /** Immutable inventory item data. */
    public static final class Item {
        public final String name;
        public final String category;
        public final int count;
        public final double durabilityPercent;

        public Item(String name, String category, int count, double durabilityPercent) {
            this.name = name == null ? "" : name;
            this.category = category == null ? "" : category;
            this.count = Math.max(0, count);
            this.durabilityPercent = Double.isNaN(durabilityPercent) ? 0.0
                    : Math.max(0.0, Math.min(100.0, durabilityPercent));
        }
    }

    /** Returns the configured priority for an item's category. */
    public static int priority(Item item) {
        if (item == null) {
            return 1;
        }
        if ("weapon".equalsIgnoreCase(item.category)) {
            return 3;
        }
        if ("armor".equalsIgnoreCase(item.category)) {
            return 2;
        }
        if ("junk".equalsIgnoreCase(item.category)) {
            return 0;
        }
        return 1;
    }

    /** Compares two items using the sort order, putting null entries last. */
    public static int compare(Item left, Item right) {
        if (left == right) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        int comparison = Integer.compare(priority(right), priority(left));
        if (comparison != 0) {
            return comparison;
        }
        comparison = left.name.compareTo(right.name);
        if (comparison != 0) {
            return comparison;
        }
        comparison = Integer.compare(right.count, left.count);
        if (comparison != 0) {
            return comparison;
        }
        return Double.compare(right.durabilityPercent, left.durabilityPercent);
    }

    /** Returns a sorted copy without changing the supplied list. */
    public List<Item> sort(List<Item> items) {
        List<Item> result = new ArrayList<Item>();
        if (items == null) {
            return result;
        }
        result.addAll(items);
        Collections.sort(result, new Comparator<Item>() {
            @Override
            public int compare(Item left, Item right) {
                return InventorySortModel.compare(left, right);
            }
        });
        return result;
    }

    /** Returns input indexes beyond the per-name retention limit in ascending order. */
    public List<Integer> dropPlan(List<Item> items, int keepPerType) {
        List<Integer> result = new ArrayList<Integer>();
        if (items == null) {
            return result;
        }
        int keepLimit = Math.max(0, keepPerType);
        Map<String, Integer> seen = new HashMap<String, Integer>();
        for (int index = 0; index < items.size(); index++) {
            Item item = items.get(index);
            String name = item == null ? "" : item.name;
            Integer previous = seen.get(name);
            int occurrence = previous == null ? 1 : previous.intValue() + 1;
            seen.put(name, Integer.valueOf(occurrence));
            if (occurrence > keepLimit) {
                result.add(Integer.valueOf(index));
            }
        }
        return result;
    }
}
