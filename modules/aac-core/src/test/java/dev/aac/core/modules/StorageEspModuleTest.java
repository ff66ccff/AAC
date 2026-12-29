package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests storage ESP settings, filtering, colors, and chance decisions. */
final class StorageEspModuleTest {
    @Test
    void exposesIdentityAndExpectedDefaults() {
        StorageEspModule module = new StorageEspModule();

        assertEquals("storage_esp", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals(Setting.Kind.MODE, module.setting("mode").kind());
        assertEquals("BOTH", module.setting("mode").asModeName());
        assertEquals(48.0, module.setting("distance").asNumber(), 0.0);
        assertEquals(8.0, module.setting("distance").min(), 0.0);
        assertEquals(128.0, module.setting("distance").max(), 0.0);
        assertEquals(8.0, module.setting("distance").step(), 0.0);
        assertFalse(module.setting("tracers").asBool());
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertEquals(0.0, module.setting("chance").min(), 0.0);
        assertEquals(100.0, module.setting("chance").max(), 0.0);
        assertEquals(5.0, module.setting("chance").step(), 0.0);
    }

    @Test
    void rejectsDisabledUnknownAndOutOfRangeCandidates() {
        StorageEspModule module = new StorageEspModule();
        assertFalse(module.shouldDraw("minecraft:chest", 1.0));

        module.setEnabled(true);
        assertFalse(module.shouldDraw("minecraft:chest", 0.0));
        assertFalse(module.shouldDraw("minecraft:chest", -1.0));
        assertFalse(module.shouldDraw("minecraft:chest", Double.NaN));
        assertFalse(module.shouldDraw("minecraft:chest", 48.1));
        assertTrue(module.shouldDraw("minecraft:chest", 48.0));
        assertFalse(module.shouldDraw("minecraft:barrel", 10.0));
        assertFalse(module.shouldDraw(null, 10.0));
    }

    @Test
    void matchesStorageBlockIdsAndUsesModelColors() {
        StorageEspModule module = new StorageEspModule();
        module.setEnabled(true);

        assertTrue(module.shouldDraw("MINECRAFT:TRAPPED CHEST", 10.0));
        assertEquals(0xFFFFAA00, module.colorFor("minecraft:chest"));
        assertEquals(0xFFFFAA00, module.colorFor("minecraft:trapped_chest"));
        assertEquals(0xFF00CCCC, module.colorFor("minecraft:ender_chest"));
        assertEquals(0xFFFFFFFF, module.colorFor("minecraft:furnace"));
    }

    @Test
    void chanceZeroAlwaysRejectsAndChanceOneHundredAlwaysAccepts() {
        StorageEspModule module = new StorageEspModule();
        module.setEnabled(true);
        module.setRngForTests(new Rng(1L));

        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldDraw("minecraft:chest", 10.0));

        module.setting("chance").setNumber(100.0);
        for (int i = 0; i < 20; i++) {
            assertTrue(module.shouldDraw("minecraft:chest", 10.0));
        }
    }

    @Test
    void chanceUsesTheInjectedRandomSource() {
        StorageEspModule module = new StorageEspModule();
        module.setEnabled(true);
        module.setting("chance").setNumber(50.0);

        Rng expected = new Rng(77L);
        module.setRngForTests(new Rng(77L));
        assertEquals(expected.chance(0.5), module.shouldDraw("minecraft:chest", 10.0));
        assertEquals(expected.chance(0.5), module.shouldDraw("minecraft:chest", 10.0));
    }
}
