package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class VelocityModuleTest {
    @Test
    void disabledOrNullGameDoesNotModify() {
        VelocityModule module = new VelocityModule();
        FakeGame game = new FakeGame();
        module.setRngForTests(new Rng(1L));
        assertFalse(module.shouldModify(game));
        assertFalse(module.shouldModify(null));
    }

    @Test
    void zeroChanceNeverModifies() {
        VelocityModule module = new VelocityModule();
        module.setRngForTests(new Rng(2L));
        module.setting("chance").setNumber(0.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        for (int i = 0; i < 20; i++) {
            assertFalse(module.shouldModify(game));
        }
    }

    @Test
    void fullChanceAlwaysModifies() {
        VelocityModule module = new VelocityModule();
        module.setRngForTests(new Rng(3L));
        module.setting("chance").setNumber(100.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        for (int i = 0; i < 20; i++) {
            assertTrue(module.shouldModify(game));
        }
    }

    @Test
    void staticModeScalesHorizontalAndVerticalMotion() {
        VelocityModule module = new VelocityModule();
        module.setting("mode").setMode("STATIC");
        module.setting("horizontal").setNumber(75.0);
        module.setting("vertical").setNumber(100.0);
        assertArrayEquals(new double[] {0.75, 0.75, 1.0}, module.modify(1.0, 1.0, 1.0), 0.0);
        assertArrayEquals(new double[] {0.75, 1.0}, module.currentMultiplier(), 0.0);
    }

    @Test
    void legitModeKeepsHorizontalMultiplierWithinConfiguredJitter() {
        VelocityModule module = new VelocityModule();
        module.setRngForTests(new Rng(4L));
        module.setting("mode").setMode("LEGIT");
        for (int i = 0; i < 40; i++) {
            double[] multiplier = module.currentMultiplier();
            assertTrue(multiplier[0] >= 0.72 && multiplier[0] <= 0.78);
            assertTrue(multiplier[1] >= 0.0 && multiplier[1] <= 1.0);
        }
    }

    @Test
    void legitAndStaticModesProduceDifferentHorizontalFactors() {
        VelocityModule legit = new VelocityModule();
        legit.setRngForTests(new Rng(5L));
        legit.setting("mode").setMode("LEGIT");
        VelocityModule stat = new VelocityModule();
        stat.setRngForTests(new Rng(5L));
        stat.setting("mode").setMode("STATIC");
        assertTrue(legit.currentMultiplier()[0] != stat.currentMultiplier()[0]);
    }

    @Test
    void worldLeaveReseedsWithoutThrowing() {
        VelocityModule module = new VelocityModule();
        assertDoesNotThrow(() -> module.onWorldLeave(new FakeGame()));
    }
}
