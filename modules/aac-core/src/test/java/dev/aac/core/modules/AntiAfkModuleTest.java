package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class AntiAfkModuleTest {
    @Test
    void settingsUseRequestedDefaultsAndBounds() {
        AntiAfkModule module = new AntiAfkModule();

        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(20.0, module.setting("interval").asNumber(), 0.0);
        assertTrue(module.setting("jump").asBool());
        assertTrue(module.setting("swing").asBool());
        assertEquals(15.0, module.setting("rotate").asNumber(), 0.0);
        assertEquals(5.0, module.setting("interval").min(), 0.0);
        assertEquals(60.0, module.setting("interval").max(), 0.0);
        assertEquals(1.0, module.setting("interval").step(), 0.0);
        assertEquals(0.0, module.setting("rotate").min(), 0.0);
        assertEquals(45.0, module.setting("rotate").max(), 0.0);
        assertEquals(5.0, module.setting("rotate").step(), 0.0);
    }

    @Test
    void firstCallDoesNotActAndIntervalControlsLaterCalls() {
        AntiAfkModule module = new AntiAfkModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();

        assertFalse(module.shouldAct(1_000_000_000L, game));
        assertFalse(module.shouldAct(20_999_999_999L, game));
        assertTrue(module.shouldAct(21_000_000_000L, game));
        assertFalse(module.shouldAct(40_999_999_999L, game));
        assertTrue(module.shouldAct(41_000_000_000L, game));
    }

    @Test
    void disabledOrOutOfWorldDoesNotAct() {
        AntiAfkModule module = new AntiAfkModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldAct(1_000_000_000L, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldAct(1_000_000_000L, game));
    }

    @Test
    void disablingAndLeavingWorldResetTheFirstCall() {
        AntiAfkModule module = new AntiAfkModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();

        assertFalse(module.shouldAct(1_000_000_000L, game));
        module.onWorldLeave(game);
        assertFalse(module.shouldAct(21_000_000_000L, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertFalse(module.shouldAct(41_000_000_000L, game));
    }

    @Test
    void legitRotationUsesRandomRangeAndNormalizesWrap() {
        AntiAfkModule module = new AntiAfkModule();
        module.setRngForTests(new Rng(7L));
        float adjusted = module.nextYaw(0.0f, null);

        assertTrue(adjusted >= -15.0f && adjusted <= 15.0f);
        module.setting("rotate").setNumber(0.0);

        assertEquals(180.0f, module.nextYaw(-180.0f, null), 0.0f);
        assertEquals(180.0f, module.nextYaw(540.0f, null), 0.0f);
    }

    @Test
    void staticRotationAddsConfiguredDegreesAndNormalizesWrap() {
        AntiAfkModule module = new AntiAfkModule();
        module.setting("mode").setMode("STATIC");
        module.setting("rotate").setNumber(15.0);

        assertEquals(-175.0f, module.nextYaw(170.0f, new Rng(8L)), 0.0f);
        assertEquals(-155.0f, module.nextYaw(-170.0f, new Rng(9L)), 0.0f);
    }
}
