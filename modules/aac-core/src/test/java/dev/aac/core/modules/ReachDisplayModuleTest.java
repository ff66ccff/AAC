package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the reach display module settings and output. */
final class ReachDisplayModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        ReachDisplayModule module = new ReachDisplayModule();

        assertEquals("reach_display", module.id());
        assertEquals(Category.HUD, module.category());
        assertTrue(module.setting("show_seconds").asBool());
        assertEquals(2.0, module.setting("fade_seconds").asNumber(), 0.0);
        assertEquals(0.5, module.setting("fade_seconds").min(), 0.0);
        assertEquals(10.0, module.setting("fade_seconds").max(), 0.0);
        assertEquals(0.5, module.setting("fade_seconds").step(), 0.0);
        assertEquals(1.0, module.setting("scale").asNumber(), 0.0);
        assertEquals(0.5, module.setting("scale").min(), 0.0);
        assertEquals(2.0, module.setting("scale").max(), 0.0);
        assertEquals(0.05, module.setting("scale").step(), 0.0);
        assertEquals(0xFFFFFFFF, module.color());
    }

    @Test
    void showsReachAfterAttackAndFollowsDisplaySettings() {
        ReachDisplayModule module = new ReachDisplayModule();
        module.setEnabled(true);

        module.onAttack(3.25, 1_000_000_000L);
        assertEquals("Reach 3.25 0.50s", module.line(1_500_000_000L));

        module.setting("show_seconds").setBool(false);
        assertEquals("Reach 3.25", module.line(1_500_000_000L));
    }

    @Test
    void attackEventUsesDistanceColorExpiresAndClearsOnWorldLeave() {
        FakeGame game = new FakeGame();
        ReachDisplayModule module = new ReachDisplayModule();
        module.setEnabled(true);
        module.setting("color_mode").setMode("DISTANCE");
        module.setting("show_seconds").setBool(false);
        game.targetDistanceSq = 12.25;
        module.onAttack(game);
        assertEquals("Reach 3.50", module.line(System.nanoTime()));
        assertEquals(0xFFFF5555, module.displayColor());
        module.onWorldLeave(game);
        assertEquals("Reach --", module.line(System.nanoTime()));
        game.targetDistanceSq = Double.NaN;
        module.onAttack(game);
        assertEquals("Reach --", module.line(System.nanoTime()));

        module.setting("fade_seconds").setNumber(0.5);
        module.onAttack(3.25, 100L);
        assertEquals("Reach 3.25", module.line(500000100L));
        assertEquals("Reach --", module.line(500000101L));
        assertEquals(module.color(), module.displayColor());
    }

    @Test
    void returnsEmptyLineWhenDisabled() {
        ReachDisplayModule module = new ReachDisplayModule();

        module.onAttack(3.25, 1_000_000_000L);
        assertEquals("", module.line(1_500_000_000L));
    }

    @Test
    void colorFollowsArgbSetting() {
        ReachDisplayModule module = new ReachDisplayModule();

        module.setting("color").setColor(0x8042A1FE);
        assertEquals(0x8042A1FE, module.color());
    }
}
