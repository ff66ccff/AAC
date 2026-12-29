package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MLGModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        MLGModule module = new MLGModule();

        assertEquals("mlg", module.id());
        assertEquals(Category.MOVEMENT, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(2.0, module.setting("min_fall").asNumber(), 0.0);
        assertEquals(0.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertSettingBounds(module.setting("min_fall"), 0.5, 10.0, 0.5);
        assertSettingBounds(module.setting("delay"), 0.0, 5.0, 1.0);
        assertSettingBounds(module.setting("chance"), 0.0, 100.0, 5.0);
    }

    @Test
    void rejectsWhenDisabledOutsideWorldOrNotFallingWithBucket() {
        MLGModule module = new MLGModule();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldMLG(false, 3.0, true, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldMLG(false, 3.0, true, game));
        game.inWorld = true;
        assertFalse(module.shouldMLG(true, 3.0, true, game));
        assertFalse(module.shouldMLG(false, 1.5, true, game));
        assertFalse(module.shouldMLG(false, 3.0, false, game));
        module.setEnabled(false);
        assertFalse(module.shouldMLG(false, 3.0, true, game));
    }

    @Test
    void honorsDelayBetweenSuccessfulChecks() {
        MLGModule module = new MLGModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(2.0);
        module.setEnabled(true);

        assertTrue(module.shouldMLG(false, 2.0, true, game));
        assertFalse(module.shouldMLG(false, 2.0, true, game));
        game.tick();
        assertFalse(module.shouldMLG(false, 2.0, true, game));
        game.tick();
        assertTrue(module.shouldMLG(false, 2.0, true, game));
    }

    @Test
    void appliesChanceAndRecordsOnlySuccessfulAttempts() {
        MLGModule module = new MLGModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(3.0);
        module.setting("chance").setNumber(50.0);
        module.setRngForTests(new Rng(7L));
        module.setEnabled(true);

        boolean expected = new Rng(7L).nextDouble() * 100.0 < 50.0;
        assertEquals(expected, module.shouldMLG(false, 3.0, true, game));
        module.setting("chance").setNumber(0.0);
        game.tick();
        game.tick();
        game.tick();
        assertFalse(module.shouldMLG(false, 3.0, true, game));
    }

    @Test
    void resetsCooldownWhenDisabledOrLeavingWorld() {
        MLGModule module = new MLGModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(5.0);
        module.setEnabled(true);
        assertTrue(module.shouldMLG(false, 3.0, true, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldMLG(false, 3.0, true, game));

        module.onWorldLeave(game);
        assertTrue(module.shouldMLG(false, 3.0, true, game));
    }

    private static void assertSettingBounds(Setting setting, double min, double max, double step) {
        assertEquals(min, setting.min(), 0.0);
        assertEquals(max, setting.max(), 0.0);
        assertEquals(step, setting.step(), 0.0);
    }
}
