package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests target selection, chance and tick-based cooldowns. */
class SilentAuraModuleTest {
    private final SilentAuraModule module = new SilentAuraModule();
    private final FakeGame game = new FakeGame();

    @BeforeEach
    void enableModule() {
        module.setEnabled(true);
    }

    private boolean attackAhead() {
        return module.shouldAttack("Alex", 0, 0, 3, 20, true, 0, 0, 0, 0, 0, game);
    }

    @Test
    void registersCombatSettingsWithExpectedDefaultsAndBounds() {
        assertEquals("silent_aura", module.id());
        assertEquals(Category.COMBAT, module.category());
        assertEquals(13, module.settings().size());
        assertArrayEquals(new String[] {"LEGIT", "STATIC"}, module.setting("mode").modes());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertNumber("range", 4.5, 3, 6, 0.1);
        assertNumber("fov", 90, 10, 360, 5);
        assertNumber("delay", 2, 0, 10, 1);
        assertNumber("chance", 100, 0, 100, 5);
        assertTrue(module.setting("players_only").asBool());
        assertArrayEquals(new String[] {"SILENT", "VISIBLE"}, module.setting("rotation").modes());
        assertEquals("SILENT", module.setting("rotation").asModeName());
        assertTrue(module.rotationSilent());
        assertTrue(module.aimsInvisible());
        assertTrue(!module.hitsThroughWalls());
    }

    private void assertNumber(String id, double value, double min, double max, double step) {
        Setting setting = module.setting(id);
        assertEquals(Setting.Kind.NUMBER, setting.kind());
        assertEquals(value, setting.asNumber());
        assertEquals(min, setting.min());
        assertEquals(max, setting.max());
        assertEquals(step, setting.step());
    }

    @Test
    void requiresEnabledModuleAndWorld() {
        module.setEnabled(false);
        assertFalse(attackAhead());
        module.setEnabled(true);
        assertFalse(module.shouldAttack("Alex", 0, 0, 3, 20, true, 0, 0, 0, 0, 0, null));
        game.inWorld = false;
        assertFalse(attackAhead());
        game.inWorld = true;
        assertTrue(attackAhead());
    }

    @Test
    void acceptsOnlyPositiveDistancesThroughConfiguredRange() {
        module.setting("range").setNumber(5.0);
        assertFalse(module.shouldAttack("Alex", 1, 2, 3, 20, true, 1, 2, 3, 0, 0, game));
        assertFalse(module.shouldAttack("Alex", 1, 5.1, 7, 20, true, 1, 2, 3, 0, 0, game));
        assertTrue(module.shouldAttack("Alex", 1, 5, 7, 20, true, 1, 2, 3, 0, 0, game));
    }

    @Test
    void rejectsTargetsOutsideYawOrPitchUntilViewIsAligned() {
        module.setting("mode").setMode("STATIC");
        module.setting("fov").setNumber(30);
        assertFalse(module.shouldAttack("Alex", 2, 2, 0, 20, true, 0, 0, 0, 0, -45, game));
        assertFalse(module.shouldAttack("Alex", 2, 2, 0, 20, true, 0, 0, 0, -90, 0, game));
        assertTrue(module.shouldAttack("Alex", 2, 2, 0, 20, true, 0, 0, 0, -90, -45, game));
        assertEquals(0.0f, game.yaw);
        assertEquals(0.0f, game.pitch);
        assertEquals(0, game.leftClicks);
    }

    @Test
    void nonPlayersRequireOptingOutOfPlayersOnly() {
        assertFalse(module.shouldAttack("Mob", 0, 0, 3, 20, false, 0, 0, 0, 0, 0, game));
        module.setting("players_only").setBool(false);
        assertTrue(module.shouldAttack("Mob", 0, 0, 3, 20, false, 0, 0, 0, 0, 0, game));
    }

    @Test
    void firstAttackAtTickZeroStartsTwoTickCooldown() {
        assertTrue(attackAhead());
        assertFalse(attackAhead());
        game.tick();
        assertFalse(attackAhead());
        game.tick();
        assertTrue(attackAhead());
    }

    @Test
    void zeroDelayAllowsRepeatedAttacksOnSameTick() {
        module.setting("delay").setNumber(0);
        assertTrue(attackAhead());
        assertTrue(attackAhead());
    }

    @Test
    void zeroChanceRejectsWithoutStartingCooldown() {
        module.setting("chance").setNumber(0);
        assertFalse(attackAhead());
        module.setting("chance").setNumber(100);
        assertTrue(attackAhead());
    }

    @Test
    void usesInjectedRandomSourceForPartialChance() {
        module.setting("delay").setNumber(0);
        module.setting("chance").setNumber(35);
        module.setRngForTests(new Rng(42L));
        Rng expected = new Rng(42L);
        for (int i = 0; i < 20; i++) {
            assertEquals(expected.chance(0.35), attackAhead());
        }
    }

    @Test
    void targetEligibilityFiltersPlayersHealthAndWorld() {
        assertTrue(module.isTargetEligible(true, 20.0, game));
        assertFalse(module.isTargetEligible(false, 20.0, game));
        module.setting("min_health").setNumber(5.0);
        module.setting("max_health").setNumber(15.0);
        assertFalse(module.isTargetEligible(true, 4.9, game));
        assertTrue(module.isTargetEligible(true, 10.0, game));
        assertFalse(module.isTargetEligible(true, 15.1, game));
        assertFalse(module.isTargetEligible(true, Double.NaN, game));
        game.inWorld = false;
        assertFalse(module.isTargetEligible(true, 10.0, game));
    }

    @Test
    void visibleRotationUsesBoundedRandomStepAndSensitivityGrid() {
        module.setting("rotation").setMode("VISIBLE");
        module.setting("fov").setNumber(360.0);
        module.setting("delay").setNumber(0.0);
        module.setRngForTests(new Rng(17L));
        FakeGame first = new FakeGame();
        first.mouseSensitivity = 0.5f;
        assertTrue(module.shouldAttack("Alex", 3, 0, 0, 20.0, true,
                0, 0, 0, 0, 0, first));
        assertTrue(first.yaw < 0.0f && first.yaw >= -18.0f);
        assertTrue(first.pitch >= -10.0f && first.pitch <= 10.0f);

        module.setRngForTests(new Rng(17L));
        FakeGame second = new FakeGame();
        second.mouseSensitivity = 0.5f;
        assertTrue(module.shouldAttack("Alex", 3, 0, 0, 20.0, true,
                0, 0, 0, 0, 0, second));
        assertEquals(first.yaw, second.yaw, 0.0f);
        assertEquals(first.pitch, second.pitch, 0.0f);

        module.setRngForTests(new Rng(17L));
        float[] direct = module.aimRotation(3, 0, 0, 0, 0, 0, 0, 0, first);
        assertEquals(first.yaw, direct[0], 1.0e-5f);
        assertEquals(first.pitch, direct[1], 1.0e-5f);
    }

    @Test
    void swingSettingRunsBeforeBridgeAttackAndStaysOffWhenDisabled() {
        assertTrue(attackAhead());
        assertEquals(0, game.swingCalls);
        module.onWorldLeave(game);
        module.setting("swing").setBool(true);
        assertTrue(attackAhead());
        assertEquals(1, game.swingCalls);
    }

    @Test
    void disablingAndLeavingWorldEachClearCooldown() {
        assertTrue(attackAhead());
        module.setEnabled(false);
        module.setEnabled(true);
        assertTrue(attackAhead());
        module.onWorldLeave(game);
        assertTrue(attackAhead());
    }
}
