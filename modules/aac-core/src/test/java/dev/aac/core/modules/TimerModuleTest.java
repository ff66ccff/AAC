package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class TimerModuleTest {
    @Test
    void disabledOrOutOfWorldReturnsOne() {
        TimerModule module = new TimerModule();
        FakeGame game = new FakeGame();

        assertEquals(1.0f, module.speedMultiplier(game));
        module.setEnabled(true);
        game.inWorld = false;
        assertEquals(1.0f, module.speedMultiplier(game));
        assertEquals(1.0f, module.speedMultiplier(null));
    }

    @Test
    void staticModeReturnsConfiguredSpeed() {
        TimerModule module = new TimerModule();
        module.setRngForTests(new Rng(1L));
        module.setting("mode").setMode("STATIC");
        module.setting("speed").setNumber(1.5);
        module.setEnabled(true);

        assertEquals(1.5f, module.speedMultiplier(new FakeGame()));
    }

    @Test
    void legitModeStaysWithinConfiguredRange() {
        TimerModule module = new TimerModule();
        module.setRngForTests(new Rng(2L));
        module.setting("min").setNumber(0.8);
        module.setting("max").setNumber(1.2);
        module.setEnabled(true);
        FakeGame game = new FakeGame();

        for (int i = 0; i < 100; i++) {
            float multiplier = module.speedMultiplier(game);
            assertTrue(multiplier >= 0.8f && multiplier <= 1.2f,
                    "multiplier outside configured range: " + multiplier);
        }
    }

    @Test
    void zeroChanceAlwaysReturnsOne() {
        TimerModule module = new TimerModule();
        module.setRngForTests(new Rng(3L));
        module.setting("mode").setMode("STATIC");
        module.setting("speed").setNumber(2.0);
        module.setting("chance").setNumber(0.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();

        for (int i = 0; i < 20; i++) {
            assertEquals(1.0f, module.speedMultiplier(game));
        }
    }
}
