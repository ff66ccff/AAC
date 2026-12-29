package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks death screen timing, probability and lifecycle behavior. */
class AutoRespawnModuleTest {
    private final AutoRespawnModule module = new AutoRespawnModule();
    private final FakeGame game = new FakeGame();

    @Test
    void registersWorldModuleAndSettings() {
        assertEquals("auto_respawn", module.id());
        assertEquals(Category.WORLD, module.category());
        assertEquals(3, module.settings().size());
        Setting mode = module.setting("mode");
        assertEquals(Setting.Kind.MODE, mode.kind());
        assertArrayEquals(new String[] {"LEGIT", "INSTANT"}, mode.modes());
        assertEquals("LEGIT", mode.asModeName());
        Setting delay = module.setting("delay");
        assertEquals(Setting.Kind.NUMBER, delay.kind());
        assertEquals(1.0, delay.asNumber());
        assertEquals(0.0, delay.min());
        assertEquals(20.0, delay.max());
        assertEquals(1.0, delay.step());
        Setting chance = module.setting("chance");
        assertEquals(Setting.Kind.NUMBER, chance.kind());
        assertEquals(100.0, chance.asNumber());
        assertEquals(0.0, chance.min());
        assertEquals(100.0, chance.max());
        assertEquals(5.0, chance.step());
    }

    @Test
    void requiresEnabledModuleAndWorld() {
        game.tick();
        assertFalse(module.shouldRespawn(true, 0L, game));
        module.setEnabled(true);
        assertFalse(module.shouldRespawn(true, 0L, null));
        game.inWorld = false;
        assertFalse(module.shouldRespawn(true, 0L, game));
    }

    @Test
    void requiresOpenScreenAndNonNegativeOpeningTick() {
        module.setEnabled(true);
        game.tick();
        assertFalse(module.shouldRespawn(false, 0L, game));
        assertFalse(module.shouldRespawn(true, -1L, game));
    }

    @Test
    void defaultDelayWaitsExactlyOneTickFromOpening() {
        module.setEnabled(true);
        game.ticks = 42L;
        assertFalse(module.shouldRespawn(true, 42L, game));
        game.tick();
        assertTrue(module.shouldRespawn(true, 42L, game));
        game.tick();
        assertTrue(module.shouldRespawn(true, 42L, game));
    }

    @Test
    void zeroDelayAllowsOpeningTickButRejectsFutureTick() {
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        assertFalse(module.shouldRespawn(true, 1L, game));
        assertTrue(module.shouldRespawn(true, 0L, game));
    }

    @Test
    void instantModeStillChecksConfiguredDelayAndChance() {
        module.setEnabled(true);
        module.setting("mode").setMode("INSTANT");
        module.setting("delay").setNumber(20.0);
        game.ticks = 119L;
        assertFalse(module.shouldRespawn(true, 100L, game));
        game.tick();
        assertTrue(module.shouldRespawn(true, 100L, game));
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldRespawn(true, 100L, game));
    }

    @Test
    void rollsPercentageOnlyAfterDelay() {
        module.setEnabled(true);
        module.setting("chance").setNumber(35.0);
        module.setRngForTests(new Rng(42L));
        Rng expected = new Rng(42L);
        assertFalse(module.shouldRespawn(true, 0L, game));
        for (int i = 0; i < 20; i++) {
            game.tick();
            assertEquals(expected.chance(0.35), module.shouldRespawn(true, 0L, game));
        }
    }

    @Test
    void disablingResetsRandomSourceAndKeepsSettings() {
        module.setEnabled(true);
        Rng previous = new Rng(17L);
        module.setRngForTests(previous);
        module.setting("chance").setNumber(50.0);
        module.setEnabled(false);
        module.setEnabled(true);
        assertReset(previous);
    }

    @Test
    void leavingWorldResetsRandomSourceAndKeepsSettings() {
        module.setEnabled(true);
        Rng previous = new Rng(17L);
        module.setRngForTests(previous);
        module.setting("chance").setNumber(50.0);
        module.onWorldLeave(game);
        assertReset(previous);
    }

    private void assertReset(Rng previous) {
        assertEquals(50.0, module.setting("chance").asNumber());
        game.tick();
        module.shouldRespawn(true, 0L, game);
        assertEquals(new Rng(17L).nextDouble(), previous.nextDouble());
    }
}
