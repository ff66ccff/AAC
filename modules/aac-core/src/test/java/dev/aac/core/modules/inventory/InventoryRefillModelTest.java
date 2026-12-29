package dev.aac.core.modules.inventory;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests inventory refill slot selection. */
public final class InventoryRefillModelTest {
    private static final List<String> INVENTORY = Arrays.asList(
            null, "Cobblestone", "Oak Planks", "cObBlEsToNe Block", ""
    );
    private static final List<String> HOTBAR = Arrays.asList(
            "Cobblestone", null, "", "Torch"
    );

    @Test
    public void returnsNoSlotWhenHotbarHasEnoughMatches() {
        assertEquals(-1, InventoryRefillModel.findInventorySlot(
                INVENTORY, HOTBAR, "stone", 1));
        assertFalse(InventoryRefillModel.needsRefill(INVENTORY, HOTBAR, "STONE", 1));
    }

    @Test
    public void returnsFirstInventoryMatchWhenHotbarIsShort() {
        assertEquals(1, InventoryRefillModel.findInventorySlot(
                INVENTORY, HOTBAR, "stone", 2));
        assertTrue(InventoryRefillModel.needsRefill(INVENTORY, HOTBAR, "stone", 2));
    }

    @Test
    public void returnsNoSlotWhenInventoryHasNoMatch() {
        assertEquals(-1, InventoryRefillModel.findInventorySlot(
                Collections.singletonList("Torch"), HOTBAR, "stone", 2));
        assertFalse(InventoryRefillModel.needsRefill(
                Collections.singletonList("Torch"), HOTBAR, "stone", 2));
    }

    @Test
    public void matchesIgnoreCaseAndSkipsNullOrEmptyNames() {
        assertEquals(2, InventoryRefillModel.countMatching(INVENTORY, "STONE"));
        assertEquals(1, InventoryRefillModel.countMatching(HOTBAR, "stone"));
        assertEquals(0, InventoryRefillModel.countMatching(
                Arrays.asList(null, "", "Torch"), "stone"));
    }

    @Test
    public void treatsNonPositiveMinimumAsOne() {
        assertEquals(-1, InventoryRefillModel.findInventorySlot(
                INVENTORY, HOTBAR, "stone", 0));
        assertEquals(1, InventoryRefillModel.findInventorySlot(
                INVENTORY, Collections.<String>emptyList(), "stone", -3));
    }

    @Test
    public void treatsNullAndEmptyKeywordAsNoMatch() {
        assertEquals(-1, InventoryRefillModel.findInventorySlot(
                INVENTORY, Collections.<String>emptyList(), null, 1));
        assertEquals(-1, InventoryRefillModel.findInventorySlot(
                INVENTORY, Collections.<String>emptyList(), "", 1));
        assertEquals(0, InventoryRefillModel.countMatching(INVENTORY, null));
        assertEquals(0, InventoryRefillModel.countMatching(INVENTORY, ""));
    }
}

