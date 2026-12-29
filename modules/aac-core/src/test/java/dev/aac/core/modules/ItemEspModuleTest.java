package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests item ESP settings and visibility rules. */
final class ItemEspModuleTest {
    @Test
    void exposesExpectedIdentityAndDefaults() {
        ItemEspModule module = new ItemEspModule();

        assertEquals("item_esp", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("VALUABLE", module.setting("mode").asModeName());
        assertEquals(32.0, module.setting("distance").asNumber());
        assertFalse(module.setting("tracers").asBool());
        assertEquals(0xFFFFFF00, module.color());
        assertEquals(Setting.Kind.MODE, module.setting("mode").kind());
        assertNotNull(module.setting("tracers"));
    }

    @Test
    void valuableModeShowsOnlyValuableItemsWithinDistance() {
        ItemEspModule module = new ItemEspModule();
        module.setEnabled(true);

        assertTrue(module.shouldShow("minecraft:diamond", 32.0));
        assertFalse(module.shouldShow("minecraft:dirt", 12.0));
        assertFalse(module.shouldShow("minecraft:diamond", 32.1));
        assertFalse(module.shouldShow("minecraft:diamond", 0.0));
        assertFalse(module.shouldShow("minecraft:diamond", Double.NaN));
        assertFalse(module.shouldShow(null, 10.0));
    }

    @Test
    void allModeShowsAnyNonNullItemAndHonorsDistanceSetting() {
        ItemEspModule module = new ItemEspModule();
        module.setting("mode").setMode("ALL");
        module.setting("distance").setNumber(16.0);
        module.setEnabled(true);

        assertTrue(module.shouldShow("minecraft:dirt", 16.0));
        assertFalse(module.shouldShow(null, 8.0));
        assertFalse(module.shouldShow("minecraft:dirt", 20.0));
    }

    @Test
    void disabledModuleNeverShowsItems() {
        ItemEspModule module = new ItemEspModule();

        assertFalse(module.shouldShow("minecraft:diamond", 1.0));
        module.setEnabled(true);
        assertTrue(module.shouldShow("minecraft:diamond", 1.0));
        module.setEnabled(false);
        assertFalse(module.shouldShow("minecraft:diamond", 1.0));
    }

    @Test
    void valuableModeAcceptsBareRegistryIdsFromTheGameBridge() {
        ItemEspModule module = new ItemEspModule();
        module.setEnabled(true);
        assertTrue(module.shouldShow("diamond", 8.0));
        assertTrue(module.shouldShow("ender_pearl", 8.0));
        assertFalse(module.shouldShow("dirt", 8.0));
        assertEquals(32.0, module.distance());
        assertFalse(module.tracers());
        module.setting("tracers").setBool(true);
        assertTrue(module.tracers());
    }
}
