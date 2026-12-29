package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

class AutoEatModuleTest {
    private final AutoEatModule module = new AutoEatModule();
    private final FakeGame game = new FakeGame();

    @Test
    void registersInventoryModuleAndSettings() {
        assertEquals("auto_eat", module.id());
        assertEquals(Category.INVENTORY, module.category());
        Setting mode = module.setting("mode");
        assertArrayEquals(new String[] {"LEGIT", "SMART"}, mode.modes());
        assertEquals("SMART", mode.asModeName());
        assertNumber("hunger", 14, 1, 20, 1);
        assertNumber("delay", 4, 0, 20, 1);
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
    void requiresEnabledModuleAndActiveWorld() {
        assertFalse(module.shouldEat(10, 1, true, game));
        module.setEnabled(true);
        assertFalse(module.shouldEat(10, 1, true, null));
        game.inWorld = false;
        assertFalse(module.shouldEat(10, 1, true, game));
        game.inWorld = true;
        assertTrue(module.shouldEat(10, 1, true, game));
    }

    @Test
    void acceptsOnlyPositiveFoodLevelsUpToTheConfiguredThreshold() {
        module.setEnabled(true);
        module.setting("delay").setNumber(0);
        assertFalse(module.shouldEat(-1, 1, true, game));
        assertFalse(module.shouldEat(0, 1, true, game));
        assertTrue(module.shouldEat(1, 1, true, game));
        assertTrue(module.shouldEat(14, 1, true, game));
        assertFalse(module.shouldEat(15, 1, true, game));
        module.setting("hunger").setNumber(20);
        assertTrue(module.shouldEat(20, 1, true, game));
        assertFalse(module.shouldEat(21, 1, true, game));
    }

    @Test
    void requiresAtLeastOneFoodItem() {
        module.setEnabled(true);
        assertFalse(module.shouldEat(10, -1, true, game));
        assertFalse(module.shouldEat(10, 0, true, game));
        assertTrue(module.shouldEat(10, 1, true, game));
    }

    @Test
    void zeroDelayAllowsBothHoldingStatesInEitherModeOnTheSameTick() {
        module.setEnabled(true);
        module.setting("delay").setNumber(0);
        for (String mode : module.setting("mode").modes()) {
            module.setting("mode").setMode(mode);
            assertTrue(module.shouldEat(10, 1, false, game));
            assertTrue(module.shouldEat(10, 1, true, game));
        }
    }

    @Test
    void cooldownRunsFromEachSuccessAndExpiresAtTheExactDelay() {
        module.setEnabled(true);
        assertTrue(module.shouldEat(10, 1, true, game));
        assertFalse(module.shouldEat(10, 1, true, game));
        game.ticks = 3;
        assertFalse(module.shouldEat(10, 1, true, game));
        game.tick();
        assertTrue(module.shouldEat(10, 1, true, game));
        game.tick();
        assertFalse(module.shouldEat(10, 1, true, game));
    }

    @Test
    void failedChanceDoesNotStartCooldown() {
        module.setEnabled(true);
        module.setting("chance").setNumber(0);
        assertFalse(module.shouldEat(10, 1, true, game));
        module.setting("chance").setNumber(100);
        assertTrue(module.shouldEat(10, 1, true, game));
    }

    @Test
    void rollsConfiguredPercentageOnlyOnEligibleAttempts() {
        module.setEnabled(true);
        module.setting("chance").setNumber(35);
        module.setting("delay").setNumber(2);
        module.setRngForTests(new Rng(42L));
        Rng expected = new Rng(42L);
        for (int i = 0; i < 32; i++) {
            assertFalse(module.shouldEat(15, 1, true, game));
            boolean success = expected.chance(0.35);
            assertEquals(success, module.shouldEat(10, 1, true, game));
            if (success) {
                game.tick();
                assertFalse(module.shouldEat(10, 1, true, game));
                game.tick();
            }
        }
    }

    @Test
    void leavingWorldClearsCooldown() {
        module.setEnabled(true);
        game.ticks = 100;
        assertTrue(module.shouldEat(10, 1, true, game));
        module.onWorldLeave(game);
        game.ticks = 0;
        assertTrue(module.shouldEat(10, 1, true, game));
    }

    @Test
    void disablingClearsCooldown() {
        module.setEnabled(true);
        assertTrue(module.shouldEat(10, 1, true, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldEat(10, 1, true, game));
    }
}
