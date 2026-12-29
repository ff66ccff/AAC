package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

class AutoGapModuleTest {
    private final AutoGapModule module = new AutoGapModule();
    private final FakeGame game = new FakeGame();

    @Test
    void registersInventoryModuleAndSettings() {
        assertEquals("auto_gap", module.id());
        assertEquals(Category.INVENTORY, module.category());
        Setting mode = module.setting("mode");
        assertArrayEquals(new String[] {"LEGIT", "STATIC"}, mode.modes());
        assertEquals("LEGIT", mode.asModeName());
        assertNumber("health", 8.0, 1.0, 20.0, 0.5);
        assertNumber("delay", 3.0, 0.0, 20.0, 1.0);
        assertNumber("chance", 100.0, 0.0, 100.0, 5.0);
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
    void requiresEnabledModuleAndActiveWorld() {
        assertFalse(module.shouldEat(5.0f, 1, game));
        module.setEnabled(true);
        assertFalse(module.shouldEat(5.0f, 1, null));
        game.inWorld = false;
        assertFalse(module.shouldEat(5.0f, 1, game));
        game.inWorld = true;
        assertTrue(module.shouldEat(5.0f, 1, game));
    }

    @Test
    void acceptsHealthAtOrBelowThresholdButAboveZero() {
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        assertFalse(module.shouldEat(-1.0f, 1, game));
        assertFalse(module.shouldEat(0.0f, 1, game));
        assertTrue(module.shouldEat(0.5f, 1, game));
        assertTrue(module.shouldEat(8.0f, 1, game));
        assertFalse(module.shouldEat(8.5f, 1, game));
        module.setting("health").setNumber(8.5);
        assertTrue(module.shouldEat(8.5f, 1, game));
        assertFalse(module.shouldEat(8.75f, 1, game));
        module.setting("health").setNumber(20.0);
        assertTrue(module.shouldEat(20.0f, 1, game));
        assertFalse(module.shouldEat(20.5f, 1, game));
    }

    @Test
    void rejectsNaNWithoutStartingCooldown() {
        module.setEnabled(true);
        assertFalse(module.shouldEat(Float.NaN, 1, game));
        assertTrue(module.shouldEat(5.0f, 1, game));
    }

    @Test
    void requiresAtLeastOneGoldenApple() {
        module.setEnabled(true);
        assertFalse(module.shouldEat(5.0f, -1, game));
        assertFalse(module.shouldEat(5.0f, 0, game));
        assertTrue(module.shouldEat(5.0f, 1, game));
    }

    @Test
    void cooldownRunsFromSuccessAndExpiresAtExactDelay() {
        module.setEnabled(true);
        assertTrue(module.shouldEat(5.0f, 1, game));
        assertFalse(module.shouldEat(5.0f, 1, game));
        game.ticks = 2L;
        assertFalse(module.shouldEat(5.0f, 1, game));
        game.ticks = 3L;
        assertTrue(module.shouldEat(5.0f, 1, game));
        assertFalse(module.shouldEat(5.0f, 1, game));
    }

    @Test
    void zeroDelayAllowsRepeatedDecisionsInBothModes() {
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        for (String mode : module.setting("mode").modes()) {
            module.setting("mode").setMode(mode);
            assertTrue(module.shouldEat(5.0f, 1, game));
            assertTrue(module.shouldEat(5.0f, 1, game));
        }
    }

    @Test
    void failedChanceDoesNotStartCooldown() {
        module.setEnabled(true);
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldEat(5.0f, 1, game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldEat(5.0f, 1, game));
    }

    @Test
    void rollsConfiguredChanceOnlyForEligibleAttempts() {
        module.setEnabled(true);
        module.setting("chance").setNumber(35.0);
        module.setting("delay").setNumber(2.0);
        module.setRngForTests(new Rng(42L));
        Rng expected = new Rng(42L);
        for (int i = 0; i < 32; i++) {
            assertFalse(module.shouldEat(9.0f, 1, game));
            boolean success = expected.nextDouble() < 0.35;
            assertEquals(success, module.shouldEat(5.0f, 1, game));
            if (success) {
                game.tick();
                assertFalse(module.shouldEat(5.0f, 1, game));
                game.tick();
            }
        }
    }

    @Test
    void leavingWorldAndDisablingClearCooldown() {
        module.setEnabled(true);
        assertTrue(module.shouldEat(5.0f, 1, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldEat(5.0f, 1, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldEat(5.0f, 1, game));
    }
}
