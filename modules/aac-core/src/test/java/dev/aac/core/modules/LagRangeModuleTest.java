package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class LagRangeModuleTest {
    @Test
    void identityAndDefaultSettingsMatchContract() {
        LagRangeModule module = new LagRangeModule();
        assertEquals("lag_range", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertArrayEquals(new String[] {"LEGIT", "STATIC"}, module.setting("mode").modes());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(3.3, module.setting("range").asNumber(), 0.0);
        assertEquals(3.0, module.setting("min").asNumber(), 0.0);
        assertEquals(3.3, module.setting("max").asNumber(), 0.0);
        assertEquals(50.0, module.setting("delay").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
    }

    @Test
    void modeSettingsHaveReachStyleVisibility() {
        LagRangeModule module = new LagRangeModule();
        assertFalse(module.setting("range").isVisible());
        assertTrue(module.setting("min").isVisible());
        assertTrue(module.setting("max").isVisible());
        module.setting("mode").setMode("STATIC");
        assertTrue(module.setting("range").isVisible());
        assertFalse(module.setting("min").isVisible());
        assertFalse(module.setting("max").isVisible());
    }

    @Test
    void disabledAndOutOfWorldCannotHit() {
        LagRangeModule module = new LagRangeModule();
        FakeGame game = new FakeGame();
        module.setting("mode").setMode("STATIC");
        assertFalse(module.canHit(3.0, game));
        module.setEnabled(true);
        assertFalse(module.canHit(3.0, null));
        game.inWorld = false;
        assertFalse(module.canHit(3.0, game));
        assertFalse(module.canHit(0.0, game));
        assertFalse(module.canHit(-1.0, game));
    }

    @Test
    void staticRangeIncludesBoundaryAndRejectsDistanceBeyondIt() {
        LagRangeModule module = new LagRangeModule();
        FakeGame game = new FakeGame();
        module.setting("mode").setMode("STATIC");
        module.setting("range").setNumber(3.1);
        module.setEnabled(true);
        assertEquals(3.1, module.effectiveRange(), 0.0);
        assertTrue(module.canHit(3.1, game));
        assertFalse(module.canHit(3.11, game));
    }

    @Test
    void legitRangeSamplesWithinConfiguredBounds() {
        LagRangeModule module = new LagRangeModule();
        module.setting("min").setNumber(3.1);
        module.setting("max").setNumber(3.6);
        module.setRngForTests(new Rng(194L));
        for (int i = 0; i < 100; i++) {
            double range = module.effectiveRange();
            assertTrue(range >= 3.1 && range <= 3.6);
        }
    }

    @Test
    void zeroChanceAlwaysRejects() {
        LagRangeModule module = new LagRangeModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("chance").setNumber(0.0);
        module.setRngForTests(new Rng(8L));
        for (int i = 0; i < 20; i++) {
            assertFalse(module.canHit(3.0, game));
        }
    }
}
