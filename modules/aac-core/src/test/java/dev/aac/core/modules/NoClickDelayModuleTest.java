package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoClickDelayModuleTest {
    @Test
    void exposesExpectedIdentityAndDefaults() {
        NoClickDelayModule module = new NoClickDelayModule();

        assertEquals("no_click_delay", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(8, module.setting("min_clicks").asInt());
        assertEquals(12, module.setting("max_clicks").asInt());
        assertTrue(module.setting("enabled_delay").asBool());
        assertEquals(1.0, module.setting("min_clicks").min());
        assertEquals(30.0, module.setting("min_clicks").max());
        assertEquals(1.0, module.setting("min_clicks").step());
    }

    @Test
    void disabledModuleAndDelaySettingPassClicksThrough() {
        NoClickDelayModule module = new NoClickDelayModule();
        module.setRngForTests(new Rng(1L));

        assertTrue(module.canClick(0L));
        assertTrue(module.onClick(0L));
        module.setEnabled(true);
        module.setting("min_clicks").setNumber(8);
        module.setting("max_clicks").setNumber(8);
        assertTrue(module.onClick(1_000_000_000L));
        module.setting("enabled_delay").setBool(false);
        assertTrue(module.canClick(1_000_000_001L));
        assertTrue(module.onClick(1_000_000_001L));
        assertEquals(0, module.clicksUntilNext(1_000_000_001L));
    }

    @Test
    void enforcesCooldownAndSynchronizesRangeSettings() {
        NoClickDelayModule module = new NoClickDelayModule();
        module.setRngForTests(new Rng(2L));
        module.setting("min_clicks").setNumber(8);
        module.setting("max_clicks").setNumber(8);
        module.setEnabled(true);

        long start = 2_000_000_000L;
        assertTrue(module.onClick(start));
        assertFalse(module.canClick(start + 399_000_000L));
        assertEquals(1, module.clicksUntilNext(start + 399_000_000L));
        assertFalse(module.onClick(start + 399_000_000L));
        assertTrue(module.canClick(start + 400_000_000L));
        assertTrue(module.onClick(start + 400_000_000L));

        module.setting("min_clicks").setNumber(10);
        module.setting("max_clicks").setNumber(10);
        assertTrue(module.onClick(start + 800_000_000L));
        assertFalse(module.canClick(start + 1_299_000_000L));
        assertTrue(module.canClick(start + 1_300_000_000L));
    }

    @Test
    void disablingResetsPendingCooldown() {
        NoClickDelayModule module = new NoClickDelayModule();
        module.setRngForTests(new Rng(3L));
        module.setting("min_clicks").setNumber(8);
        module.setting("max_clicks").setNumber(8);
        module.setEnabled(true);

        assertTrue(module.onClick(3_000_000_000L));
        assertFalse(module.canClick(3_000_000_001L));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.canClick(3_000_000_001L));
    }
}
