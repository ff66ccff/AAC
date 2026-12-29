package dev.aac.core.modules.inventory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.aac.core.modules.inventory.InventoryCleanerModel.Entry;

/** Tests per-name retention and the ordering of inventory cleanup decisions. */
public class InventoryCleanerModelTest {
    @Test
    public void keepsOnePerNameAndReturnsInterleavedDropsInInputOrder() {
        List<Entry> entries = Arrays.asList(entry(1, "Bow"), entry(2, "Apple"),
                entry(9, "Apple"), entry(4, "Bow"), entry(7, "Apple"));

        assertArrayEquals(new int[] {9, 4, 7}, InventoryCleanerModel.slotsToDrop(entries, 1));
    }

    @Test
    public void ignoresCaseWhenGroupingNames() {
        List<Entry> entries = Arrays.asList(entry(5, "IRON"), entry(2, "Iron"), entry(8, "iron"));

        assertArrayEquals(new int[] {2, 8}, InventoryCleanerModel.slotsToDrop(entries, 1));
    }

    @Test
    public void keepsTwoStacksPerNameRegardlessOfStackSize() {
        List<Entry> entries = Arrays.asList(new Entry(6, "Stone", 64, false, false),
                entry(2, "Dirt"), entry(7, "Stone"), entry(1, "Stone"), entry(3, "Dirt"));

        assertArrayEquals(new int[] {1}, InventoryCleanerModel.slotsToDrop(entries, 2));
    }

    @Test
    public void zeroAndNegativeLimitsDropEveryEntry() {
        List<Entry> entries = Arrays.asList(entry(4, "Bow"), entry(3, "Arrow"), entry(1, "Bow"));

        assertArrayEquals(new int[] {4, 3, 1}, InventoryCleanerModel.slotsToDrop(entries, 0));
        assertArrayEquals(new int[] {4, 3, 1}, InventoryCleanerModel.slotsToDrop(entries, -1));
    }

    @Test
    public void nullAndEmptyNamesShareTheQuestionMarkGroup() {
        List<Entry> entries = Arrays.asList(entry(1, null), entry(2, ""), entry(3, "?"),
                entry(4, "Bow"), entry(5, null));

        assertArrayEquals(new int[] {2, 3, 5}, InventoryCleanerModel.slotsToDrop(entries, 1));
    }

    @Test
    public void nullEntriesDoNotConsumeTheUnknownNameLimit() {
        List<Entry> entries = Arrays.asList(null, entry(8, null), null, entry(3, "?"));

        List<Entry> result = InventoryCleanerModel.analyze(entries, 1);

        assertEquals(2, result.size());
        assertCopy(entries.get(1), result.get(0), true);
        assertCopy(entries.get(3), result.get(1), false);
        assertArrayEquals(new int[] {3}, InventoryCleanerModel.slotsToDrop(entries, 1));
    }

    @Test
    public void analysisReplacesStaleFlagsOnCopiesAndPreservesInput() {
        Entry first = new Entry(8, "Pearl", 16, false, true);
        Entry second = new Entry(1, "PEARL", 2, true, false);
        List<Entry> entries = Arrays.asList(first, second);

        List<Entry> result = InventoryCleanerModel.analyze(entries, 1);

        assertNotSame(entries, result);
        assertEquals(2, result.size());
        assertCopy(first, result.get(0), true);
        assertCopy(second, result.get(1), false);
        assertSame(first, entries.get(0));
        assertSame(second, entries.get(1));
        assertFalse(first.keep);
        assertTrue(first.trash);
        assertTrue(second.keep);
        assertFalse(second.trash);
    }

    @Test
    public void nullAndEmptyListsProduceNoDecisionsOrDrops() {
        List<Entry> empty = Collections.emptyList();

        assertTrue(InventoryCleanerModel.analyze(null, 1).isEmpty());
        assertTrue(InventoryCleanerModel.analyze(empty, 1).isEmpty());
        assertArrayEquals(new int[0], InventoryCleanerModel.slotsToDrop(null, 1));
        assertArrayEquals(new int[0], InventoryCleanerModel.slotsToDrop(empty, 1));
    }

    private static Entry entry(int slot, String name) {
        return new Entry(slot, name, 1, false, false);
    }

    private static void assertCopy(Entry original, Entry copy, boolean keep) {
        assertNotSame(original, copy);
        assertEquals(original.slot, copy.slot);
        assertEquals(original.name, copy.name);
        assertEquals(original.count, copy.count);
        assertEquals(keep, copy.keep);
        assertEquals(!keep, copy.trash);
    }
}
