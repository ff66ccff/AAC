package dev.aac.core.modules.inventory;

import dev.aac.core.modules.inventory.HotbarSelectionModel.Slot;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static dev.aac.core.modules.inventory.HotbarSelectionModel.bestDurability;
import static dev.aac.core.modules.inventory.HotbarSelectionModel.emptySlot;
import static dev.aac.core.modules.inventory.HotbarSelectionModel.find;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests hotbar selection, durability ranking and empty slot detection. */
final class HotbarSelectionModelTest {
    @Test
    void normalizesMissingNameAndNegativeValues() {
        Slot slot = new Slot(null, -2, -3, -4);
        assertEquals("", slot.name);
        assertEquals(0, slot.count);
        assertEquals(0, slot.durability);
        assertEquals(0, slot.maxDurability);
    }

    @Test
    void keepsCurrentMatchEvenWhenAnotherHasMoreDurability() {
        List<Slot> slots = Arrays.asList(
                new Slot("Steel Sword", 1, 100, 100),
                new Slot("Iron Sword", 1, 1, 100));
        assertEquals(1, find(slots, "sWoR", 1));
        assertEquals(0, bestDurability(slots, "sWoR"));
    }

    @Test
    void skipsMissingDepletedBrokenAndUnrelatedSlots() {
        List<Slot> slots = Arrays.asList(null,
                new Slot("Bow", 0, 100, 100),
                new Slot("Bow", 1, 0, 100),
                new Slot("Arrow", 64, 0, 0),
                new Slot("Longbow", 1, 1, 100));
        for (int current = 0; current < 4; current++) {
            assertEquals(4, find(slots, "bow", current));
        }
        assertEquals(4, bestDurability(slots, "bow"));
    }

    @Test
    void comparesPercentagesAndBreaksTiesByLowestIndex() {
        List<Slot> slots = Arrays.asList(
                new Slot("Pick", 1, 90, 200),
                new Slot("Pick", 1, 3, 4),
                new Slot("Pick", 1, 75, 100));
        assertEquals(1, bestDurability(slots, "pick"));
        assertEquals(1, find(slots, "pick", -2));
        assertEquals(1, find(slots, "pick", slots.size()));
    }

    @Test
    void distinguishesNearlyEqualRatiosAtIntegerLimit() {
        int max = Integer.MAX_VALUE;
        List<Slot> slots = Arrays.asList(
                new Slot("Axe", 1, max - 2, max - 1),
                new Slot("Axe", 1, max - 1, max));
        assertEquals(1, bestDurability(slots, "axe"));
    }

    @Test
    void treatsItemsWithoutDurabilityAsFullyDurable() {
        Slot worn = new Slot("Rod", 1, 99, 100);
        Slot full = new Slot("Rod", 1, 100, 100);
        Slot unlimited = new Slot("Rod", 1, 0, 0);
        assertEquals(1, bestDurability(Arrays.asList(worn, unlimited, full), "rod"));
        assertEquals(0, bestDurability(Arrays.asList(full, unlimited), "rod"));
        assertEquals(1, find(Arrays.asList(full, unlimited), "rod", 1));
    }

    @Test
    void returnsMinusOneWhenNoUsableMatchExists() {
        List<Slot> slots = Arrays.asList(new Slot("Hoe", 1, 0, 50), new Slot("Hoe", 0, 0, 0));
        assertEquals(-1, find(slots, "hoe", 0));
        assertEquals(-1, bestDurability(slots, "hoe"));
        assertEquals(-1, find(Collections.singletonList(new Slot("Stone", 1, 0, 0)), "hoe", 0));
    }

    @Test
    void blankOrNullKeywordKeepsOnlyAValidCurrentIndex() {
        List<Slot> slots = Arrays.asList(null, new Slot("Apple", 1, 0, 0));
        assertEquals(0, find(slots, " \t ", 0));
        assertEquals(1, find(slots, null, 1));
        assertEquals(-1, find(slots, "", -2));
        assertEquals(-1, find(slots, null, slots.size()));
        assertEquals(-1, bestDurability(slots, " "));
        assertEquals(-1, bestDurability(slots, null));
    }

    @Test
    void treatsIdeographicSpaceAsBlank() {
        List<Slot> slots = Collections.singletonList(new Slot("Axe", 1, 1, 10));
        assertEquals(0, find(slots, "\u3000", 0));
    }

    @Test
    void preservesSpacesInNonblankKeywords() {
        List<Slot> slots = Arrays.asList(new Slot("Axe", 1, 10, 10), new Slot("Iron Axe", 1, 1, 10));
        assertEquals(1, find(slots, " Axe", 0));
        assertEquals(-1, bestDurability(slots, "Axe "));
    }

    @Test
    void findsFirstMissingUnnamedOrDepletedSlot() {
        Slot used = new Slot("Stone", 64, 0, 0);
        Slot unnamed = new Slot(null, 1, 0, 0);
        Slot depleted = new Slot("Apple", 0, 0, 0);
        assertEquals(0, emptySlot(Arrays.asList(null, unnamed, depleted)));
        assertEquals(1, emptySlot(Arrays.asList(used, unnamed, depleted)));
        assertEquals(2, emptySlot(Arrays.asList(used, used, depleted)));
        assertEquals(-1, emptySlot(Arrays.asList(used, new Slot("Bow", 1, 0, 10))));
    }

    @Test
    void handlesNullAndEmptyHotbars() {
        List<Slot> empty = Collections.emptyList();
        assertEquals(-1, find(null, "axe", 0));
        assertEquals(-1, find(empty, "", 0));
        assertEquals(-1, bestDurability(null, "axe"));
        assertEquals(-1, bestDurability(empty, "axe"));
        assertEquals(-1, emptySlot(null));
        assertEquals(-1, emptySlot(empty));
    }
}
