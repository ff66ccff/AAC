package dev.aac.core.modules.inventory;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks missing slot lists and the distinction between slot zero and no match. */
class InventoryRefillEdgeTest {
    private final List<String> items = Arrays.asList("Stone", "Stone Bricks");

    @Test
    void missingInventoryCannotSupplyAnEmptyHotbar() {
        assertEquals(0, InventoryRefillModel.countMatching(null, "stone"));
        assertEquals(-1, InventoryRefillModel.findInventorySlot(null, null, "stone", 1));
        assertFalse(InventoryRefillModel.needsRefill(null, items, "stone", 3));
    }

    @Test
    void missingHotbarAllowsRefillFromSlotZero() {
        assertEquals(0, InventoryRefillModel.findInventorySlot(items, null, "stone", 1));
        assertTrue(InventoryRefillModel.needsRefill(items, null, "stone", 1));
    }

    @Test
    void countsMatchingSlotsRatherThanOccurrencesWithinNames() {
        List<String> hotbar = Arrays.asList("Stone Stone", null, "Redstone");
        assertFalse(InventoryRefillModel.needsRefill(items, hotbar, "stone", 2));
        assertTrue(InventoryRefillModel.needsRefill(items, hotbar, "stone", 3));
    }
}
