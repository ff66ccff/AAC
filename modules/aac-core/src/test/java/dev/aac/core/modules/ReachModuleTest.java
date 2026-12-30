package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class ReachModuleTest {
    @Test
    void disabledAndOutOfWorldCannotReach() {
        ReachModule module = new ReachModule();
        FakeGame game = new FakeGame();
        module.setting("mode").setMode("STATIC");
        assertFalse(module.canReach(3.0, game));
        module.setEnabled(true);
        game.inWorld = false;
        assertFalse(module.canReach(3.0, game));
    }

    @Test
    void staticReachIncludesBoundaryAndRejectsDistanceBeyondIt() {
        ReachModule module = new ReachModule();
        FakeGame game = new FakeGame();
        module.setting("mode").setMode("STATIC");
        module.setting("range").setNumber(3.1);
        module.setEnabled(true);
        assertTrue(module.canReach(3.1, game));
        assertFalse(module.canReach(3.11, game));
        assertFalse(module.canReach(0.0, game));
        assertFalse(module.canReach(-1.0, game));
    }

    @Test
    void legitReachSamplesWithinConfiguredBounds() {
        ReachModule module = new ReachModule();
        module.setting("min").setNumber(3.1);
        module.setting("max").setNumber(3.6);
        module.setRngForTests(new Rng(194L));
        for (int i = 0; i < 100; i++) {
            double reach = module.effectiveReach();
            assertTrue(reach >= 3.1 && reach <= 3.6);
        }
    }

    @Test
    void rayReachHonorsConditionsAndSamplesLegitRange() {
        ReachModule module = new ReachModule();
        FakeGame game = new FakeGame();
        module.setting("mode").setMode("STATIC");
        module.setting("range").setNumber(3.4);
        assertEquals(-1.0, module.rayReach(game), 1e-9);
        module.setEnabled(true);
        assertEquals(3.4, module.rayReach(game), 1e-9);

        module.setting("sprint_only").setBool(true);
        game.sprinting = false;
        assertEquals(-1.0, module.rayReach(game), 1e-9);
        game.sprinting = true;
        assertEquals(3.4, module.rayReach(game), 1e-9);
        module.setting("sprint_only").setBool(false);

        module.setting("moving_only").setBool(true);
        game.sprinting = false;
        game.forwardKey = false;
        assertEquals(-1.0, module.rayReach(game), 1e-9);
        game.forwardKey = true;
        assertEquals(3.4, module.rayReach(game), 1e-9);
        module.setting("moving_only").setBool(false);

        module.setting("weapon_only").setBool(true);
        game.holdingWeapon = false;
        assertEquals(-1.0, module.rayReach(game), 1e-9);
        game.holdingWeapon = true;
        assertEquals(3.4, module.rayReach(game), 1e-9);

        module.setting("mode").setMode("LEGIT");
        module.setting("min").setNumber(3.1);
        module.setting("max").setNumber(3.5);
        module.setRngForTests(new Rng(77L));
        for (int i = 0; i < 40; i++) {
            double d = module.rayReach(game);
            assertTrue(d >= 3.1 && d <= 3.5);
        }
    }

    @Test
    void zeroChanceAlwaysRejects() {
        ReachModule module = new ReachModule();
        FakeGame game = new FakeGame();
        module.setEnabled(true);
        module.setting("chance").setNumber(0.0);
        module.setRngForTests(new Rng(8L));
        for (int i = 0; i < 20; i++) {
            assertFalse(module.canReach(3.0, game));
        }
    }
}
