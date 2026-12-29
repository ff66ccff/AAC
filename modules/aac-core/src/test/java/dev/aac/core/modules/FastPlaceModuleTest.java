package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class FastPlaceModuleTest {
    @Test
    void registersExpectedSettingsAndDefaults() {
        FastPlaceModule module = new FastPlaceModule();

        assertEquals("fast_place", module.id());
        assertEquals(Category.WORLD, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(0, module.setting("delay").asInt());
        assertEquals(100.0, module.setting("chance").asNumber());
        assertEquals(0.0, module.setting("delay").min());
        assertEquals(4.0, module.setting("delay").max());
        assertEquals(1.0, module.setting("delay").step());
        assertEquals(5.0, module.setting("chance").step());
    }

    @Test
    void staticModeAlwaysAllowsPlacementInWorld() {
        FastPlaceModule module = enabledModule();
        FakeGame game = new FakeGame();
        module.setting("mode").setMode("STATIC");
        module.setting("delay").setNumber(4.0);
        module.onUse(game);

        assertTrue(module.canPlace(game));
    }

    @Test
    void legitModeHonorsEachDelayValue() {
        for (int delay = 0; delay <= 4; delay++) {
            FastPlaceModule module = enabledModule();
            FakeGame game = new FakeGame();
            module.setting("delay").setNumber(delay);
            module.onUse(game);

            for (int elapsed = 0; elapsed < delay; elapsed++) {
                assertFalse(module.canPlace(game), "delay=" + delay + ", elapsed=" + elapsed);
                game.tick();
            }
            assertTrue(module.canPlace(game), "delay=" + delay);
        }
    }

    @Test
    void useTickAndDelayBoundaryAreMeasuredPrecisely() {
        FastPlaceModule module = enabledModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(2.0);

        module.onUse(game);
        assertEquals(0L, module.ticksSinceUse(game));
        assertFalse(module.canPlace(game));
        game.tick();
        assertFalse(module.canPlace(game));
        game.tick();
        assertEquals(2L, module.ticksSinceUse(game));
        assertTrue(module.canPlace(game));
    }

    @Test
    void worldLeaveClearsLastUse() {
        FastPlaceModule module = enabledModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(4.0);
        module.onUse(game);
        assertEquals(0L, module.ticksSinceUse(game));

        module.onWorldLeave(game);

        assertEquals(Long.MAX_VALUE, module.ticksSinceUse(game));
        assertTrue(module.canPlace(game));
    }

    @Test
    void disabledModuleAllowsPlacementAndClearsUseState() {
        FastPlaceModule module = enabledModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(4.0);
        module.onUse(game);

        module.setEnabled(false);

        assertTrue(module.canPlace(game));
        assertEquals(Long.MAX_VALUE, module.ticksSinceUse(game));
    }

    @Test
    void leavingWorldAllowsPlacement() {
        FastPlaceModule module = enabledModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(4.0);
        game.inWorld = false;
        module.onUse(game);

        assertTrue(module.canPlace(game));
    }

    private static FastPlaceModule enabledModule() {
        FastPlaceModule module = new FastPlaceModule();
        module.setEnabled(true);
        return module;
    }
}
