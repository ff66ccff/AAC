package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers debuff selection, throw eligibility, and cooldown state. */
class ThrowDebuffModuleTest {
    private final ThrowDebuffModule module = new ThrowDebuffModule();
    private final FakeGame game = new FakeGame();

    @Test
    void registersInventoryModuleAndSettings() {
        assertEquals("throw_debuff", module.id());
        assertEquals(Category.INVENTORY, module.category());
        assertEquals(10, module.settings().size());
        Setting mode = module.setting("mode");
        assertArrayEquals(new String[] {"LEGIT", "STATIC"}, mode.modes());
        assertEquals("LEGIT", mode.asModeName());
        assertNumber("delay", 4, 0, 20, 1);
        assertNumber("health", 16.0, 1, 20, 0.5);
        assertNumber("chance", 100, 0, 100, 5);
    }

    private void assertNumber(String id, double value, double min, double max, double step) {
        Setting setting = module.setting(id);
        assertEquals(Setting.Kind.NUMBER, setting.kind());
        assertEquals(value, setting.asNumber());
        assertEquals(min, setting.min());
        assertEquals(max, setting.max());
        assertEquals(step, setting.step());
    }

    @Test
    void requiresEnabledModuleAndWorld() {
        assertFalse(module.shouldThrow("poison", 5, 20, false, game));
        module.setEnabled(true);
        assertFalse(module.shouldThrow("poison", 5, 20, false, null));
        game.inWorld = false;
        assertFalse(module.shouldThrow("poison", 5, 20, false, game));
        game.inWorld = true;
        assertTrue(module.shouldThrow("poison", 5, 20, false, game));
    }

    @Test
    void matchesAllFiveKeywordsIgnoringCaseAndAllowsZeroDelay() {
        module.setEnabled(true);
        module.setting("delay").setNumber(0);
        for (String keyword : new String[] {"POISON", "Slowness", "Weakness", "Harming", "WiThEr"}) {
            assertTrue(module.shouldThrow("Splash Potion of " + keyword + " II", 5, 20, false, game), keyword);
        }
    }

    @Test
    void rejectsMissingOrUnrelatedPotionsAndAlreadyDebuffedEnemies() {
        module.setEnabled(true);
        assertFalse(module.shouldThrow(null, 5, 20, false, game));
        assertFalse(module.shouldThrow("", 5, 20, false, game));
        assertFalse(module.shouldThrow("Splash Potion of Healing", 5, 20, false, game));
        assertFalse(module.shouldThrow("poison", 5, 20, true, game));
        assertTrue(module.shouldThrow("poison", 5, 20, false, game));
    }

    @Test
    void requiresPositiveDistanceUpToTwelveInclusive() {
        module.setEnabled(true);
        assertFalse(module.shouldThrow("poison", -1, 20, false, game));
        assertFalse(module.shouldThrow("poison", 0, 20, false, game));
        assertFalse(module.shouldThrow("poison", 12.01, 20, false, game));
        assertTrue(module.shouldThrow("poison", 12, 20, false, game));
    }

    @Test
    void acceptsHealthAtTheConfiguredMinimumInBothModes() {
        module.setEnabled(true);
        assertFalse(module.shouldThrow("wither", 5, 15.9, false, game));
        assertTrue(module.shouldThrow("wither", 5, 16, false, game));
        game.ticks = 4;
        module.setting("mode").setMode("STATIC");
        module.setting("health").setNumber(12.5);
        assertFalse(module.shouldThrow("wither", 5, 12, false, game));
        assertTrue(module.shouldThrow("wither", 5, 12.5, false, game));
    }

    @Test
    void cooldownStartsAtTickZeroAndExpiresExactlyAfterDelay() {
        module.setEnabled(true);
        assertTrue(module.shouldThrow("poison", 5, 20, false, game));
        assertFalse(module.shouldThrow("slowness", 5, 20, false, game));
        game.ticks = 3;
        assertFalse(module.shouldThrow("slowness", 5, 20, false, game));
        game.tick();
        assertTrue(module.shouldThrow("slowness", 5, 20, false, game));
        game.tick();
        assertFalse(module.shouldThrow("slowness", 5, 20, false, game));
    }

    @Test
    void failedChanceDoesNotStartCooldown() {
        module.setEnabled(true);
        module.setting("chance").setNumber(0);
        assertFalse(module.shouldThrow("weakness", 5, 20, false, game));
        module.setting("chance").setNumber(100);
        assertTrue(module.shouldThrow("weakness", 5, 20, false, game));
    }

    @Test
    void usesSeededPercentageOnlyForEligiblePotions() {
        module.setRngForTests(new Rng(42L));
        Rng expected = new Rng(42L);
        module.setEnabled(true);
        module.setting("chance").setNumber(35);
        module.setting("delay").setNumber(0);
        for (int i = 0; i < 20; i++) {
            assertFalse(module.shouldThrow("healing", 5, 20, false, game));
            assertEquals(expected.chance(0.35), module.shouldThrow("harming", 5, 20, false, game));
        }
    }

    @Test
    void leavingWorldOrDisablingClearsCooldown() {
        module.setEnabled(true);
        assertTrue(module.shouldThrow("poison", 5, 20, false, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldThrow("poison", 5, 20, false, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldThrow("poison", 5, 20, false, game));
    }
}
