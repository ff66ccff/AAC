package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HitSelectModuleTest {
    private static HitSelectModule enabled() {
        HitSelectModule m = new HitSelectModule();
        m.setEnabled(true);
        return m;
    }

    @Test
    void hurtWithinWaitWindowHoldsAttackBack() {
        HitSelectModule m = enabled();
        m.setting("wait_ticks").setNumber(3.0);
        FakeGame g = new FakeGame();
        g.hurtTime = 10;
        assertFalse(m.shouldAttack(g));
        g.hurtTime = 9;
        assertFalse(m.shouldAttack(g));
        g.hurtTime = 8;
        assertFalse(m.shouldAttack(g));
        g.hurtTime = 7;
        assertTrue(m.shouldAttack(g));
        g.hurtTime = 1;
        assertTrue(m.shouldAttack(g));
        g.hurtTime = 0;
        assertTrue(m.shouldAttack(g));
    }

    @Test
    void notHurtAllowsAttack() {
        HitSelectModule m = enabled();
        FakeGame g = new FakeGame();
        g.hurtTime = 0;
        assertTrue(m.shouldAttack(g));
    }

    @Test
    void neverModeAlwaysBlocksAndAlwaysModeAlwaysAllows() {
        HitSelectModule m = enabled();
        m.setting("mode").setMode("NEVER");
        FakeGame g = new FakeGame();
        assertFalse(m.shouldAttack(g));
        m.setting("mode").setMode("ALWAYS");
        g.hurtTime = 10;
        assertTrue(m.shouldAttack(g));
    }

    @Test
    void onlyWhileHurtUsesDamageHookTickWindow() {
        HitSelectModule m = enabled();
        m.setting("only_while_hurt").setBool(false);
        m.setting("wait_ticks").setNumber(3.0);
        FakeGame g = new FakeGame();
        g.ticks = 100;
        m.onDamage(g);
        for (long t = 100; t < 103; t++) {
            g.ticks = t;
            assertFalse(m.shouldAttack(g), "tick " + t + " should be delayed");
        }
        g.ticks = 103;
        assertTrue(m.shouldAttack(g));
    }

    @Test
    void enabledCheckBeforeMode() {
        HitSelectModule m = new HitSelectModule();
        m.setting("mode").setMode("NEVER");
        FakeGame g = new FakeGame();
        assertTrue(m.shouldAttack(g));
    }

    @Test
    void settingVisibilityOnlyInDynamicMode() {
        HitSelectModule m = new HitSelectModule();
        assertTrue(m.setting("wait_ticks").isVisible());
        assertTrue(m.setting("only_while_hurt").isVisible());
        m.setting("mode").setMode("ALWAYS");
        assertFalse(m.setting("wait_ticks").isVisible());
        assertFalse(m.setting("only_while_hurt").isVisible());
    }

    @Test
    void worldLeaveResetsDamageTracking() {
        HitSelectModule m = enabled();
        m.setting("only_while_hurt").setBool(false);
        FakeGame g = new FakeGame();
        g.ticks = 50;
        m.onDamage(g);
        m.onWorldLeave(g);
        g.ticks = 51;
        assertTrue(m.shouldAttack(g));
    }

    @Test
    void notInWorldAllowsAttack() {
        HitSelectModule m = enabled();
        FakeGame g = new FakeGame();
        g.hurtTime = 10;
        g.inWorld = false;
        assertTrue(m.shouldAttack(g));
    }
}
