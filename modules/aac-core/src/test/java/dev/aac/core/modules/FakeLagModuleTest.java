package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FakeLagModuleTest {
    @Test
    void staticAndDynamicModesReturnConfiguredBounds() {
        FakeLagModule module = new FakeLagModule();
        module.setting("mode").setMode("STATIC");
        module.setting("delay").setNumber(450.0D);
        assertTrue(module.setting("delay").isVisible());
        assertFalse(module.setting("min").isVisible());
        org.junit.jupiter.api.Assertions.assertEquals(450L, module.lagMillis());
        module.setting("mode").setMode("DYNAMIC");
        module.setRngForTests(new Rng(27L));
        assertFalse(module.setting("delay").isVisible());
        assertTrue(module.setting("min").isVisible());
        assertTrue(module.setting("max").isVisible());
        for (int i = 0; i < 20; i++) {
            long value = module.lagMillis();
            assertTrue(value >= 200L && value <= 600L);
        }
    }

    @Test
    void combatAndChanceFilterLagDecision() {
        FakeLagModule module = new FakeLagModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("only_while_combat").setBool(true);
        assertFalse(module.shouldLag(false, game));
        module.setting("chance").setNumber(0.0D);
        assertFalse(module.shouldLag(true, game));
        module.setting("chance").setNumber(100.0D);
        assertTrue(module.shouldLag(true, game));
    }

    @Test
    void rejectsDisabledAndOutOfWorldStates() {
        FakeLagModule module = new FakeLagModule();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldLag(true, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldLag(true, game));
    }
}
