package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BridgeAssistModuleTest {
    @Test
    void normalModeRequiresBackwardsOnly() {
        BridgeAssistModule module = enabled();
        FakeGame game = new FakeGame();
        assertTrue(module.shouldSneak(true, true, false, game));
        assertFalse(module.shouldSneak(true, false, true, game));
        assertFalse(module.shouldSneak(true, true, true, game));
    }

    @Test
    void reverseModeRequiresForwardOnly() {
        BridgeAssistModule module = enabled();
        module.setting("mode").setMode("REVERSE");
        FakeGame game = new FakeGame();
        assertTrue(module.shouldSneak(true, false, true, game));
        assertFalse(module.shouldSneak(true, true, false, game));
        assertFalse(module.shouldSneak(true, true, true, game));
    }

    @Test
    void disabledAirborneAndOutOfWorldCallsAreRejected() {
        BridgeAssistModule module = new BridgeAssistModule();
        FakeGame game = new FakeGame();
        assertFalse(module.shouldSneak(true, true, false, game));
        module.setEnabled(true);
        assertFalse(module.shouldSneak(false, true, false, game));
        game.inWorld = false;
        assertFalse(module.shouldSneak(true, true, false, game));
        assertFalse(module.placeEnabled(game));
    }

    @Test
    void sneakSettingAndDelayControlAvailability() {
        BridgeAssistModule module = enabled();
        FakeGame game = new FakeGame();
        module.setting("sneak").setBool(false);
        assertFalse(module.shouldSneak(true, true, false, game));
        module.setting("sneak").setBool(true);
        module.setting("delay").setNumber(2.0);
        assertTrue(module.shouldSneak(true, true, false, game));
        game.tick();
        assertFalse(module.shouldSneak(true, true, false, game));
        game.tick();
        assertTrue(module.shouldSneak(true, true, false, game));
    }

    private static BridgeAssistModule enabled() {
        BridgeAssistModule module = new BridgeAssistModule();
        module.setEnabled(true);
        return module;
    }
}
