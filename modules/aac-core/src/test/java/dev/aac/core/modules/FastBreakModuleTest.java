package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FastBreakModuleTest {
    @Test
    void exposesExpectedIdentityAndSettings() {
        FastBreakModule module = new FastBreakModule();

        assertEquals("fastbreak", module.id());
        assertEquals(Category.WORLD, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(0, module.setting("delay").asInt());
        assertEquals(100.0, module.setting("chance").asNumber());
        assertTrue(module.setting("delay").isVisible());
        assertEquals(0.0, module.setting("delay").min());
        assertEquals(4.0, module.setting("delay").max());
        assertEquals(1.0, module.setting("delay").step());
        assertEquals(0.0, module.setting("chance").min());
        assertEquals(100.0, module.setting("chance").max());
        assertEquals(5.0, module.setting("chance").step());
    }

    @Test
    void legitModeAllowsMiningAtExactDelayBoundary() {
        FastBreakModule module = new FastBreakModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(2.0);
        module.setEnabled(true);

        module.onMine(game);
        assertFalse(module.canMine(game));
        assertEquals(0L, module.ticksSinceMine(game));

        game.tick();
        assertFalse(module.canMine(game));
        assertEquals(1L, module.ticksSinceMine(game));

        game.tick();
        assertTrue(module.canMine(game));
        assertEquals(2L, module.ticksSinceMine(game));
    }

    @Test
    void legitModeHonorsEverySupportedDelayValue() {
        for (int delay = 0; delay <= 4; delay++) {
            FastBreakModule module = new FastBreakModule();
            FakeGame game = new FakeGame();
            module.setting("delay").setNumber(delay);
            module.setEnabled(true);
            module.onMine(game);

            for (int elapsed = 0; elapsed < delay; elapsed++) {
                assertFalse(module.canMine(game), "delay=" + delay + ", elapsed=" + elapsed);
                game.tick();
            }
            assertTrue(module.canMine(game), "delay=" + delay);
        }
    }

    @Test
    void zeroDelayAllowsMiningImmediatelyAndStaticModeIgnoresDelay() {
        FastBreakModule module = new FastBreakModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);

        module.onMine(game);
        assertTrue(module.canMine(game));

        module.setting("delay").setNumber(4.0);
        module.setting("mode").setMode("STATIC");
        assertFalse(module.setting("delay").isVisible());
        assertTrue(module.canMine(game));
    }

    @Test
    void disabledOrOutOfWorldModuleAllowsMining() {
        FastBreakModule module = new FastBreakModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(4.0);

        assertTrue(module.canMine(game));
        module.setEnabled(true);
        module.onMine(game);
        assertFalse(module.canMine(game));

        game.inWorld = false;
        assertTrue(module.canMine(game));
        assertTrue(module.canMine(null));
    }

    @Test
    void disableAndWorldLeaveResetLastMineTick() {
        FastBreakModule module = new FastBreakModule();
        FakeGame game = new FakeGame();
        module.setting("delay").setNumber(4.0);
        module.setEnabled(true);
        module.onMine(game);

        module.setEnabled(false);
        assertEquals(Long.MAX_VALUE, module.ticksSinceMine(game));
        module.setEnabled(true);
        module.onMine(game);

        module.onWorldLeave(game);
        assertEquals(Long.MAX_VALUE, module.ticksSinceMine(game));
        assertTrue(module.canMine(game));
    }

    @Test
    void unrecordedMineAndNullGameHaveNoElapsedTickValue() {
        FastBreakModule module = new FastBreakModule();

        assertEquals(Long.MAX_VALUE, module.ticksSinceMine(new FakeGame()));
        assertEquals(Long.MAX_VALUE, module.ticksSinceMine(null));
        module.onMine(null);
        assertEquals(Long.MAX_VALUE, module.ticksSinceMine(new FakeGame()));
    }
}
