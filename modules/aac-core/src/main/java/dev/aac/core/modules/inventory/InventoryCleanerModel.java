package dev.aac.core.modules.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Selects inventory entries to keep or discard in input order. */
public final class InventoryCleanerModel {
    private InventoryCleanerModel() {
    }

    /** Immutable stack data and its keep and trash flags. */
    public static final class Entry {
        public final int slot;
        public final String name;
        public final int count;
        public final boolean keep;
        public final boolean trash;

        public Entry(int slot, String name, int count, boolean keep, boolean trash) {
            this.slot = slot;
            this.name = name;
            this.count = count;
            this.keep = keep;
            this.trash = trash;
        }
    }

    /** Returns the slots marked as trash in their original encounter order. */
    public static int[] slotsToDrop(List<Entry> entries, int keepCountPerType) {
        return analyze(entries, keepCountPerType).stream()
                .filter(entry -> entry.trash)
                .mapToInt(entry -> entry.slot)
                .toArray();
    }

    /**
     * Recomputes flags on copies, keeping the first entries per case-insensitive name.
     * Null and empty names share the "?" group. Each stack counts as one entry.
     */
    public static List<Entry> analyze(List<Entry> entries, int keepCountPerType) {
        List<Entry> result = new ArrayList<Entry>();
        if (entries == null) {
            return result;
        }
        Map<String, Integer> seen = new TreeMap<String, Integer>(String.CASE_INSENSITIVE_ORDER);
        for (Entry entry : entries) {
            if (entry == null) {
                continue;
            }
            String key = entry.name == null || entry.name.isEmpty() ? "?" : entry.name;
            int position = seen.merge(key, 1, Integer::sum);
            boolean keep = position <= keepCountPerType;
            result.add(new Entry(entry.slot, entry.name, entry.count, keep, !keep));
        }
        return result;
    }
}
