package dev.aac.core.modules.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests chest loot filtering, limits, and selection accounting. */
public class ChestLootModelTest {
    @Test
    public void acceptsValuableItemsAndEnforcesTheDefaultLimit() {
        ChestLootModel model = new ChestLootModel();

        for (int slot = 0; slot < 8; slot++) {
            assertTrue(model.shouldTake("diamond", slot, 1, 1));
        }
        assertFalse(model.shouldTake("diamond", 8, 1, 1));
        assertEquals(8, model.taken());
    }

    @Test
    public void rejectsMissingNamesInvalidSlotsNoSpaceAndLowValues() {
        ChestLootModel model = new ChestLootModel();

        assertFalse(model.shouldTake(null, 0, 1, 1));
        assertFalse(model.shouldTake("", 0, 1, 1));
        assertFalse(model.shouldTake("   ", 0, 1, 1));
        assertFalse(model.shouldTake("diamond", 0, 0, 1));
        assertFalse(model.shouldTake("diamond", 0, -1, 1));
        assertFalse(model.shouldTake("diamond", -1, 1, 1));
        assertFalse(model.shouldTake("diamond", 36, 1, 1));
        assertFalse(model.shouldTake("diamond", 0, 1, 0));
        assertEquals(0, model.taken());
    }

    @Test
    public void rejectsAllConfiguredJunkByDefaultAndAllowsItWhenEnabled() {
        String[] junk = {
            "dirt", "cobblestone", "seeds", "feather", "rotten_flesh", "stick", "string"
        };
        ChestLootModel model = new ChestLootModel();

        for (int slot = 0; slot < junk.length; slot++) {
            assertFalse(model.shouldTake(junk[slot], slot, 1, 1));
        }
        assertEquals(0, model.taken());

        model.setTakeJunk(true);
        for (int slot = 0; slot < junk.length; slot++) {
            assertTrue(model.shouldTake(junk[slot].toUpperCase(), slot, 1, 1));
        }
        assertEquals(junk.length, model.taken());
    }

    @Test
    public void usesTheConfiguredMinimumValueInclusively() {
        ChestLootModel model = new ChestLootModel();
        model.setMinValue(50);

        assertFalse(model.shouldTake("diamond", 0, 1, 49));
        assertTrue(model.shouldTake("diamond", 0, 1, 50));
        assertEquals(1, model.taken());
    }

    @Test
    public void clampsMinimumValueAndMaximumSlots() {
        ChestLootModel model = new ChestLootModel();
        model.setMinValue(-10);
        assertTrue(model.shouldTake("diamond", 0, 1, 0));

        model.reset();
        model.setMinValue(200);
        assertFalse(model.shouldTake("diamond", 0, 1, 99));
        assertTrue(model.shouldTake("diamond", 0, 1, 100));

        model.reset();
        model.setMinValue(0);
        model.setMaxSlots(0);
        assertTrue(model.shouldTake("diamond", 0, 1, 1));
        assertFalse(model.shouldTake("diamond", 1, 1, 1));

        model.reset();
        model.setMaxSlots(100);
        for (int slot = 0; slot < 36; slot++) {
            assertTrue(model.shouldTake("diamond", slot, 1, 1));
        }
        assertFalse(model.shouldTake("diamond", 0, 1, 1));
        assertEquals(36, model.taken());
    }

    @Test
    public void resetClearsSelectionCountAndAllowsNewSelections() {
        ChestLootModel model = new ChestLootModel();

        assertTrue(model.shouldTake("diamond", 0, 1, 1));
        assertEquals(1, model.taken());
        model.reset();
        assertEquals(0, model.taken());
        assertTrue(model.shouldTake("diamond", 1, 1, 1));
        assertEquals(1, model.taken());
    }
}
