package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests inventory manager settings and item filtering. */
class InventoryManagerModuleTest {
    private final InventoryManagerModule module = new InventoryManagerModule();

    @Test
    void registersExpectedIdentityAndDefaults() {
        assertEquals("inventory_manager", module.id());
        assertEquals(Category.INVENTORY, module.category());
        assertArrayEquals(new String[] {"LEGIT", "STATIC"}, module.setting("mode").modes());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertTrue(module.setting("sort").asBool());
        assertTrue(module.setting("drop_junk").asBool());
        assertTrue(module.setting("keep_blocks").asBool());
        assertEquals(2, module.setting("delay").asInt());
        assertEquals(0.0, module.setting("delay").min());
        assertEquals(20.0, module.setting("delay").max());
        assertEquals(1.0, module.setting("delay").step());
    }

    @Test
    void sortsOnlyWhenEnabledAndConfigured() {
        assertFalse(module.shouldSort());
        module.setEnabled(true);
        assertTrue(module.shouldSort());
        module.setting("sort").setBool(false);
        assertFalse(module.shouldSort());
    }

    @Test
    void dropsEachConfiguredJunkNameWithoutKeepingBlocks() {
        module.setEnabled(true);
        module.setting("keep_blocks").setBool(false);
        assertTrue(module.shouldDrop("Dirt", 1, -1));
        assertTrue(module.shouldDrop("cobblestone", 64, -1));
        assertTrue(module.shouldDrop("Rotten_Flesh", 2, -1));
        assertTrue(module.shouldDrop("melon_seeds", 3, -1));
        assertTrue(module.shouldDrop("feather", 1, -1));
        assertTrue(module.shouldDrop("flint", 1, -1));
    }

    @Test
    void keepsBlockItemsWhenConfigured() {
        module.setEnabled(true);
        assertFalse(module.shouldDrop("dirt", 1, -1));
        assertFalse(module.shouldDrop("cobblestone", 1, -1));
        assertFalse(module.shouldDrop("gravel", 1, -1));
        assertTrue(module.shouldDrop("rotten_flesh", 1, -1));
    }

    @Test
    void honorsDropToggleCountAndDurabilityRules() {
        module.setEnabled(true);
        assertFalse(module.shouldDrop("feather", 0, -1));
        assertFalse(module.shouldDrop("feather", -1, -1));
        assertFalse(module.shouldDrop("feather", 1, 0));
        assertFalse(module.shouldDrop("feather", 1, 9.99));
        assertTrue(module.shouldDrop("feather", 1, 10));
        assertTrue(module.shouldDrop("feather", 1, -1));
        module.setting("drop_junk").setBool(false);
        assertFalse(module.shouldDrop("feather", 1, -1));
    }

    @Test
    void disabledModuleAndNullOrUnknownNamesAreNeverDropped() {
        assertFalse(module.shouldDrop("feather", 1, -1));
        module.setEnabled(true);
        assertFalse(module.shouldDrop(null, 1, -1));
        assertFalse(module.shouldDrop("diamond", 1, -1));
        module.setEnabled(false);
        assertFalse(module.shouldDrop("feather", 1, -1));
    }

    @Test
    void actionDelayTracksTicksAndResetsOnDisableOrWorldLeave() {
        module.setEnabled(true);
        module.setting("delay").setNumber(3);
        assertTrue(module.ready(10));
        module.markAction(10);
        assertFalse(module.ready(12));
        assertTrue(module.ready(13));
        module.onWorldLeave(null);
        assertTrue(module.ready(13));
        module.markAction(20);
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.ready(20));
    }
}
