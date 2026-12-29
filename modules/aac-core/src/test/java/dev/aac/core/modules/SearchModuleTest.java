package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests search block matching, range, chance, and drawing mode behavior. */
class SearchModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        SearchModule module = new SearchModule();

        assertEquals("search", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("BOX", module.setting("mode").asModeName());
        assertEquals("minecraft:diamond_ore,minecraft:emerald_ore", module.setting("list").asText());
        assertEquals(64.0, module.setting("distance").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
    }

    @Test
    void matchesConfiguredIdsIgnoringCaseAndOptionalMinecraftPrefix() {
        SearchModule module = enabledModule();
        module.setting("list").setText("  diamond_ore , MINECRAFT:Emerald_Ore  ");

        assertTrue(module.matches("minecraft:DIAMOND_ORE"));
        assertTrue(module.matches("emerald_ore"));
        assertFalse(module.matches("minecraft:gold_ore"));
        assertFalse(module.matches(null));
        assertFalse(module.matches("   "));
    }

    @Test
    void requiresEnabledModuleAndPositiveDistanceWithinLimit() {
        SearchModule module = new SearchModule();
        assertFalse(module.matches("minecraft:diamond_ore"));
        assertFalse(module.shouldShow("minecraft:diamond_ore", 4.0));

        module.setEnabled(true);
        assertFalse(module.shouldShow("minecraft:diamond_ore", 0.0));
        assertFalse(module.shouldShow("minecraft:diamond_ore", -1.0));
        assertFalse(module.shouldShow("minecraft:diamond_ore", Double.NaN));
        assertTrue(module.shouldShow("minecraft:diamond_ore", 64.0));
        assertFalse(module.shouldShow("minecraft:diamond_ore", 68.0));

        module.setEnabled(false);
        assertFalse(module.shouldShow("minecraft:diamond_ore", 10.0));
    }

    @Test
    void appliesChanceUsingInjectedRandomSource() {
        SearchModule module = enabledModule();
        module.setting("chance").setNumber(0.0);
        module.setRngForTests(new Rng(77L));
        assertFalse(module.shouldShow("minecraft:diamond_ore", 10.0));

        module.setting("chance").setNumber(100.0);
        module.setRngForTests(new Rng(77L));
        assertTrue(module.shouldShow("minecraft:diamond_ore", 10.0));

        module.setting("chance").setNumber(50.0);
        Rng expected = new Rng(123L);
        module.setRngForTests(new Rng(123L));
        assertEquals(expected.chance(0.5), module.shouldShow("minecraft:diamond_ore", 10.0));
    }

    @Test
    void drawingFlagsFollowMode() {
        SearchModule module = new SearchModule();

        assertTrue(module.drawBox());
        assertFalse(module.drawTracer());
        module.setting("mode").setMode("TRACER");
        assertFalse(module.drawBox());
        assertTrue(module.drawTracer());
        module.setting("mode").setMode("BOTH");
        assertTrue(module.drawBox());
        assertTrue(module.drawTracer());
    }

    private static SearchModule enabledModule() {
        SearchModule module = new SearchModule();
        module.setEnabled(true);
        return module;
    }
}
