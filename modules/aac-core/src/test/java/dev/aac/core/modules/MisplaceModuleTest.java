package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

class MisplaceModuleTest {
    @Test
    void exposesExpectedIdentityAndDefaults() {
        MisplaceModule module = new MisplaceModule();

        assertEquals("misplace", module.id());
        assertEquals(Category.WORLD, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(4.5, module.setting("distance").asNumber(), 0.0);
        assertEquals(100.0, module.setting("place_delay").asNumber(), 0.0);
        assertEquals(100.0, module.setting("chance").asNumber(), 0.0);
        assertTrue(module.autoBlock());
        assertEquals(1.5, module.setting("distance").min(), 0.0);
        assertEquals(8.0, module.setting("distance").max(), 0.0);
        assertEquals(0.5, module.setting("distance").step(), 0.0);
        assertEquals(0.0, module.setting("place_delay").min(), 0.0);
        assertEquals(500.0, module.setting("place_delay").max(), 0.0);
        assertEquals(10.0, module.setting("place_delay").step(), 0.0);
    }

    @Test
    void rejectsDisabledNullGameAndOutOfWorld() {
        MisplaceModule module = new MisplaceModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldPlace(true, true, 2.0, true, 0L, game));
        module.setEnabled(true);
        assertFalse(module.shouldPlace(true, true, 2.0, true, 0L, null));
        game.inWorld = false;
        assertFalse(module.shouldPlace(true, true, 2.0, true, 0L, game));
    }

    @Test
    void rejectsAllInputPreconditions() {
        MisplaceModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertFalse(module.shouldPlace(false, true, 2.0, true, 0L, game));
        assertFalse(module.shouldPlace(true, false, 2.0, true, 0L, game));
        assertFalse(module.shouldPlace(true, true, 0.0, true, 0L, game));
        assertFalse(module.shouldPlace(true, true, -1.0, true, 0L, game));
        assertFalse(module.shouldPlace(true, true, Double.NaN, true, 0L, game));
        assertFalse(module.shouldPlace(true, true, 4.6, true, 0L, game));
        assertFalse(module.shouldPlace(true, true, 2.0, false, 0L, game));
    }

    @Test
    void acceptsDistanceAtConfiguredBoundary() {
        MisplaceModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldPlace(true, true, 4.5, true, 0L, game));
    }

    @Test
    void enforcesMillisecondCooldownAndAllowsExactBoundary() {
        MisplaceModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldPlace(true, true, 2.0, true, 1000L, game));
        assertFalse(module.shouldPlace(true, true, 2.0, true, 1099L, game));
        assertTrue(module.shouldPlace(true, true, 2.0, true, 1100L, game));
    }

    @Test
    void zeroDelayAllowsEveryEligibleCall() {
        MisplaceModule module = enabledModule();
        module.setting("place_delay").setNumber(0.0);
        FakeGame game = new FakeGame();

        assertTrue(module.shouldPlace(true, true, 2.0, true, 0L, game));
        assertTrue(module.shouldPlace(true, true, 2.0, true, 0L, game));
    }

    @Test
    void chanceUsesInjectedRandomSourceAndConsumesCooldownBeforeRoll() {
        MisplaceModule module = enabledModule();
        module.setting("chance").setNumber(50.0);
        Rng actual = new Rng(123L);
        Rng expected = new Rng(123L);
        module.setRngForTests(actual);
        FakeGame game = new FakeGame();

        assertEquals(expected.chance(0.5), module.shouldPlace(true, true, 2.0, true, 100L, game));

        module.setting("chance").setNumber(100.0);
        assertFalse(module.shouldPlace(true, true, 2.0, true, 199L, game));
        assertTrue(module.shouldPlace(true, true, 2.0, true, 200L, game));
    }

    @Test
    void zeroChanceRejectsAndFullChanceAccepts() {
        MisplaceModule rejected = enabledModule();
        rejected.setting("chance").setNumber(0.0);
        rejected.setRngForTests(new Rng(7L));
        assertFalse(rejected.shouldPlace(true, true, 2.0, true, 0L, new FakeGame()));

        MisplaceModule accepted = enabledModule();
        accepted.setting("chance").setNumber(100.0);
        accepted.setRngForTests(new Rng(7L));
        assertTrue(accepted.shouldPlace(true, true, 2.0, true, 0L, new FakeGame()));
    }

    @Test
    void autoBlockCanBeChangedAndNullRandomSourceIsRejected() {
        MisplaceModule module = new MisplaceModule();

        module.setting("auto_block").setBool(false);
        assertFalse(module.autoBlock());
        assertThrows(IllegalArgumentException.class, () -> module.setRngForTests(null));
    }

    @Test
    void worldLeaveAndDisableResetCooldown() {
        MisplaceModule module = enabledModule();
        FakeGame game = new FakeGame();

        assertTrue(module.shouldPlace(true, true, 2.0, true, 0L, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldPlace(true, true, 2.0, true, 0L, game));
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(module.shouldPlace(true, true, 2.0, true, 0L, game));
    }

    private static MisplaceModule enabledModule() {
        MisplaceModule module = new MisplaceModule();
        module.setEnabled(true);
        return module;
    }
}
