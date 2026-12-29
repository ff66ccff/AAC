package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoFallModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        NoFallModule module = new NoFallModule();

        assertEquals("no_fall", module.id());
        assertEquals(Category.MOVEMENT, module.category());
        Setting mode = module.setting("mode");
        assertEquals(Setting.Kind.MODE, mode.kind());
        assertArrayEquals(new String[] {"LEGIT", "STATIC"}, mode.modes());
        assertEquals("LEGIT", mode.asModeName());
        assertEquals(3.0, module.setting("min_height").asNumber(), 0.0);
        assertEquals(1.0, module.setting("min_height").min(), 0.0);
        assertEquals(10.0, module.setting("min_height").max(), 0.0);
        assertEquals(0.5, module.setting("min_height").step(), 0.0);
        assertEquals(0.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(0.0, module.setting("delay").min(), 0.0);
        assertEquals(10.0, module.setting("delay").max(), 0.0);
        assertEquals(1.0, module.setting("delay").step(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertEquals(0.0, module.setting("chance").min(), 0.0);
        assertEquals(100.0, module.setting("chance").max(), 0.0);
        assertEquals(5.0, module.setting("chance").step(), 0.0);
    }

    @Test
    void requiresEnabledWorldAndSufficientAirborneFall() {
        NoFallModule module = new NoFallModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldReset(false, 3.0, game));
        module.setEnabled(true);
        assertFalse(module.shouldReset(false, 3.0, null));
        game.inWorld = false;
        assertFalse(module.shouldReset(false, 3.0, game));
        game.inWorld = true;
        assertFalse(module.shouldReset(true, 4.0, game));
        assertFalse(module.shouldReset(false, 2.5, game));
        assertFalse(module.shouldReset(false, Double.NaN, game));
        assertTrue(module.shouldReset(false, 3.0, game));
    }

    @Test
    void enforcesDelayFromSuccessfulDecisionTick() {
        NoFallModule module = new NoFallModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("delay").setNumber(2.0);

        assertTrue(module.shouldReset(false, 4.0, game));
        assertFalse(module.shouldReset(false, 4.0, game));
        game.ticks = 1L;
        assertFalse(module.shouldReset(false, 4.0, game));
        game.ticks = 2L;
        assertTrue(module.shouldReset(false, 4.0, game));
    }

    @Test
    void failedChanceDoesNotStartCooldown() {
        NoFallModule module = new NoFallModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("delay").setNumber(10.0);
        module.setting("chance").setNumber(0.0);

        assertFalse(module.shouldReset(false, 4.0, game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldReset(false, 4.0, game));
    }

    @Test
    void usesPinnedRandomSourceForChance() {
        NoFallModule module = new NoFallModule();
        FakeGame game = new FakeGame();
        Rng expected = new Rng(77L);
        module.setRngForTests(new Rng(77L));
        module.setEnabled(true);
        module.setting("chance").setNumber(50.0);

        assertEquals(expected.chance(0.5), module.shouldReset(false, 4.0, game));
        game.ticks = 1L;
        assertEquals(expected.chance(0.5), module.shouldReset(false, 4.0, game));
    }

    @Test
    void disablingAndLeavingWorldResetCooldown() {
        NoFallModule module = new NoFallModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("delay").setNumber(10.0);

        assertTrue(module.shouldReset(false, 4.0, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldReset(false, 4.0, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldReset(false, 4.0, game));
    }
}
