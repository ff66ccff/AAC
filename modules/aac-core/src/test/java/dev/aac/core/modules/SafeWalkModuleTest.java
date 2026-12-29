package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafeWalkModuleTest {
    @Test
    void defaultsAndIdentityAreConfigured() {
        SafeWalkModule module = new SafeWalkModule();

        assertEquals("safe_walk", module.id());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(0.5, module.setting("look_ahead").asNumber());
        assertTrue(module.setting("sneak").asBool());
    }

    @Test
    void disabledOrOutOfWorldReturnsFalseWithoutCheckingBlocks() {
        SafeWalkModule module = new SafeWalkModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldSneak(true, 0, 64, 0, 0, (x, y, z) -> {
            throw new AssertionError("Disabled module must not check blocks");
        }, game));

        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.shouldSneak(true, 0, 64, 0, 0, (x, y, z) -> {
            throw new AssertionError("Out-of-world module must not check blocks");
        }, game));
    }

    @Test
    void delegatesToModelWithConfiguredLookAhead() {
        SafeWalkModule module = new SafeWalkModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("look_ahead").setNumber(1.2);
        final double[] sampled = new double[] {-1.0};

        boolean result = module.shouldSneak(true, 0.2, 64, 0, 0,
                (x, y, z) -> {
                    sampled[0] = z;
                    return false;
                }, game);

        assertTrue(result);
        assertEquals(1, sampled[0]);
    }
}
