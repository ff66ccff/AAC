package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.inventory.InventoryCleanerModel.Entry;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

/** Regression tests for edge validation, state reset and deterministic timing fixes. */
class ModuleRobustnessTest {

    @Test
    void aimAssistIgnoresNonFiniteProviderTargets() {
        AimAssistModule module = new AimAssistModule();
        final double[][] target = new double[][] {{Double.POSITIVE_INFINITY, 0.0}};
        module.setTargetProvider(game -> target[0]);
        module.setting("humanize").setMode("NONE");
        module.setting("reaction").setNumber(0.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        game.tick();
        module.onTick(game);
        assertEquals(0.0f, game.yaw, 0.0f);
        target[0] = new double[] {0.0, Double.NaN};
        module.onTick(game);
        assertEquals(0.0f, game.pitch, 0.0f);
    }

    @Test
    void silentAuraRejectsNonFiniteHealthAndHandlesReversedHealthBounds() {
        SilentAuraModule module = new SilentAuraModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldAttack("Alex", 0, 0, 3, Double.NaN, true,
                0, 0, 0, 0, 0, game));
        module.setting("min_health").setNumber(15.0);
        module.setting("max_health").setNumber(5.0);
        assertTrue(module.shouldAttack("Alex", 0, 0, 3, 10.0, true,
                0, 0, 0, 0, 0, game));
        assertFalse(module.shouldAttack("Alex", 0, 0, 3, 20.0, true,
                0, 0, 0, 0, 0, game));
    }

    @Test
    void silentAuraVisibleRotationNormalizesYaw() {
        SilentAuraModule module = new SilentAuraModule();
        module.setting("rotation").setMode("VISIBLE");
        module.setting("fov").setNumber(360.0);
        module.setting("delay").setNumber(0.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertTrue(module.shouldAttack("Alex", -1, 0, -1, 20.0, true,
                0, 0, 0, 0, 0, game));
        assertTrue(game.yaw > 0.0f && game.yaw <= 18.0f);
        assertTrue(game.yaw >= -180.0f && game.yaw <= 180.0f);
    }

    @Test
    void autoClickerIdleTicksDoNotConsumeHumanizationRandomness() {
        FakeGame idle = new FakeGame();
        FakeGame active = new FakeGame();
        AutoClickerModule first = new AutoClickerModule();
        AutoClickerModule second = new AutoClickerModule();
        first.setNanoClock(idle.virtualClock);
        second.setNanoClock(active.virtualClock);
        first.setRngForTests(new Rng(77L));
        second.setRngForTests(new Rng(77L));
        first.setEnabled(true);
        second.setEnabled(true);
        for (int i = 0; i < 30; i++) {
            idle.tick();
            first.onTick(idle);
        }
        idle.nanoTime = active.nanoTime;
        idle.ticks = active.ticks;
        idle.attackKey = true;
        active.attackKey = true;
        for (int i = 0; i < 60; i++) {
            idle.tick();
            active.tick();
            first.onTick(idle);
            second.onTick(active);
        }
        assertEquals(second.clickCount(), first.clickCount());
        assertArrayEquals(active.clickTimes.toArray(), idle.clickTimes.toArray());
    }

    @Test
    void autoClickerClearsRecentCpsHistoryWhenDisabled() {
        FakeGame game = new FakeGame();
        AutoClickerModule module = new AutoClickerModule();
        module.setNanoClock(game.virtualClock);
        module.setRngForTests(new Rng(5L));
        module.setEnabled(true);
        game.attackKey = true;
        for (int i = 0; i < 20; i++) {
            game.tick();
            module.onTick(game);
        }
        assertTrue(module.lastCps() > 0.0);
        module.setEnabled(false);
        assertEquals(0.0, module.lastCps(), 0.0);
    }

    @Test
    void velocityHandlesReversedHurtTimeBounds() {
        VelocityModule module = new VelocityModule();
        module.setRngForTests(new Rng(1L));
        module.setting("min_hurt_time").setNumber(8.0);
        module.setting("max_hurt_time").setNumber(2.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        game.hurtTime = 5;
        assertTrue(module.shouldModify(game));
        game.hurtTime = 9;
        assertFalse(module.shouldModify(game));
    }

    @Test
    void reachSamplesReversedLegitBoundsInOrder() {
        ReachModule module = new ReachModule();
        module.setting("min").setNumber(3.6);
        module.setting("max").setNumber(3.1);
        module.setRngForTests(new Rng(19L));
        boolean belowUpper = false;
        for (int i = 0; i < 80; i++) {
            double reach = module.effectiveReach();
            assertTrue(reach >= 3.1 && reach <= 3.6, "reach out of range: " + reach);
            if (reach < 3.59) {
                belowUpper = true;
            }
        }
        assertTrue(belowUpper);
    }

    @Test
    void backtrackIgnoresNonFiniteSamples() {
        BacktrackModule module = new BacktrackModule();
        module.setting("mode").setMode("STATIC");
        module.setting("delay").setNumber(0.0);
        module.setting("chance").setNumber(100.0);
        module.record(0L, 1.0, 2.0, 3.0);
        module.record(1L, Double.NaN, 2.0, 3.0);
        module.record(2L, 1.0, Double.POSITIVE_INFINITY, 3.0);
        double[] position = module.delayedPosition(2L);
        assertArrayEquals(new double[] {1.0, 2.0, 3.0}, position, 0.0);
    }

    @Test
    void triggerBotRejectsNegativeAndNonFiniteTargetDistances() {
        TriggerBotModule module = new TriggerBotModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.onTarget(true, -1.0, 1L);
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, Double.NaN, 2L);
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, Double.POSITIVE_INFINITY, 3L);
        assertFalse(module.shouldAttack(game));
        module.onTarget(true, 0.0, 4L);
        assertTrue(module.shouldAttack(game));
    }

    @Test
    void antiFireballRejectsNonFiniteDistanceAndSpeed() {
        AntiFireballModule module = new AntiFireballModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldAttack(Double.NaN, 1.0, game));
        assertFalse(module.shouldAttack(3.0, Double.NaN, game));
        assertFalse(module.shouldAttack(3.0, Double.POSITIVE_INFINITY, game));
        assertFalse(module.shouldAttack(Double.POSITIVE_INFINITY, 1.0, game));
    }

    @Test
    void autoBlockRejectsNonFiniteTargetDistance() {
        AutoBlockModule module = new AutoBlockModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldBlock(true, Double.NaN, false, game));
        assertFalse(module.shouldBlock(true, Double.POSITIVE_INFINITY, false, game));
    }

    @Test
    void autoWeaponKeepsCurrentSlotOnEqualDamageAndIgnoresNonFiniteDamage() {
        AutoWeaponModule module = new AutoWeaponModule();
        module.setEnabled(true);
        int[] kinds = new int[] {1, 1};
        assertEquals(1, module.bestSlot(kinds, new double[] {10.0, 10.0}, 1));
        assertEquals(1, module.bestSlot(kinds, new double[] {Double.NaN, 4.0}, 0));
        assertEquals(0, module.bestSlot(kinds, new double[] {4.0, Double.POSITIVE_INFINITY}, 0));
    }

    @Test
    void autoToolKeepsCurrentSlotOnEqualDurability() {
        AutoToolModule module = new AutoToolModule();
        module.setEnabled(true);
        assertEquals(1, module.bestSlot(new int[] {3, 3}, new int[] {100, 100}, 1, 1));
        assertEquals(1, module.bestSlot(new int[] {3, 3}, new int[] {80, 100}, 1, 1));
        assertEquals(0, module.bestSlot(new int[] {3, 3}, new int[] {100, 80}, 1, 1));
    }

    @Test
    void scaffoldWorldLeaveResetsCooldownState() {
        ScaffoldModule module = new ScaffoldModule();
        module.setRngForTests(new Rng(9L));
        module.setting("delay").setNumber(3.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertTrue(module.shouldPlace(game));
        game.ticks = 1L;
        assertFalse(module.shouldPlace(game));
        module.onWorldLeave(game);
        assertTrue(module.shouldPlace(game));
    }

    @Test
    void bridgeAssistWorldLeaveResetsCooldownState() {
        BridgeAssistModule module = new BridgeAssistModule();
        module.setting("delay").setNumber(5.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertTrue(module.shouldSneak(true, true, false, game));
        game.ticks = 1L;
        assertFalse(module.shouldSneak(true, true, false, game));
        module.onWorldLeave(game);
        assertTrue(module.shouldSneak(true, true, false, game));
    }

    @Test
    void safeWalkModelRejectsNonFinitePositionsWithoutQueryingBlocks() {
        SafeWalkModel.SolidCheck exploding = (x, y, z) -> {
            throw new AssertionError("Non-finite input must not query blocks");
        };
        assertFalse(SafeWalkModel.isEdge(Double.NaN, 64.0, 0.0, 0.0f, 1.0, exploding));
        assertFalse(SafeWalkModel.isEdge(0.0, Double.POSITIVE_INFINITY, 0.0, 0.0f, 1.0, exploding));
        assertFalse(SafeWalkModel.isEdge(0.0, 64.0, 0.0, 0.0f, Double.NaN, exploding));
        assertFalse(SafeWalkModel.isEdge(0.0, 64.0, 0.0, 0.0f, -1.0, exploding));
    }

    @Test
    void mlgRejectsNonFiniteFallDistance() {
        MLGModule module = new MLGModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldMLG(false, Double.NaN, true, game));
        assertFalse(module.shouldMLG(false, Double.POSITIVE_INFINITY, true, game));
        assertTrue(module.shouldMLG(false, 3.0, true, game));
    }

    @Test
    void noFallRejectsInfiniteFallDistance() {
        NoFallModule module = new NoFallModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldReset(false, Double.POSITIVE_INFINITY, game));
        assertTrue(module.shouldReset(false, 4.0, game));
    }

    @Test
    void antiVoidRejectsNonFinitePositionAndSpeed() {
        AntiVoidModule module = new AntiVoidModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldSave(false, Double.NaN, -1.0, game));
        assertFalse(module.shouldSave(false, 64.0, Double.NEGATIVE_INFINITY, game));
        assertTrue(module.shouldSave(false, 64.0, -1.0, game));
    }

    @Test
    void autoPearlRejectsNonFiniteDistanceAndKeepsSampledRandomCooldown() {
        AutoPearlModule module = new AutoPearlModule();
        module.setting("delay").setNumber(2.0);
        module.setting("max_delay").setNumber(8.0);
        module.setRngForTests(new Rng(41L));
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldThrow(Double.NaN, false, false, 1, game));
        assertFalse(module.shouldThrow(Double.POSITIVE_INFINITY, false, false, 1, game));
        Rng expected = new Rng(41L);
        assertTrue(module.shouldThrow(10.0, false, false, 1, game));
        int firstCooldown = expected.rangeInt(2, 8);
        for (long tick = 1L; tick < firstCooldown; tick++) {
            game.ticks = tick;
            assertFalse(module.shouldThrow(10.0, false, false, 1, game));
        }
        game.ticks = firstCooldown;
        assertTrue(module.shouldThrow(10.0, false, false, 1, game));
        int secondCooldown = expected.rangeInt(2, 8);
        game.ticks = firstCooldown + secondCooldown - 1L;
        assertFalse(module.shouldThrow(10.0, false, false, 1, game));
        game.ticks = firstCooldown + secondCooldown;
        assertTrue(module.shouldThrow(10.0, false, false, 1, game));
    }

    @Test
    void noJumpDelayKeepsSampledRandomWindowAcrossTicks() {
        NoJumpDelayModule module = new NoJumpDelayModule();
        module.setting("mode").setMode("RANDOM");
        module.setting("delay").setNumber(2.0);
        module.setting("max_delay").setNumber(5.0);
        module.setRngForTests(new Rng(11L));
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        game.jumpKey = true;
        Rng expected = new Rng(11L);
        assertTrue(module.canJump(game));
        int firstWindow = expected.rangeInt(2, 5);
        for (long tick = 1L; tick < firstWindow; tick++) {
            game.ticks = tick;
            assertFalse(module.canJump(game));
        }
        game.ticks = firstWindow;
        assertTrue(module.canJump(game));
        int secondWindow = expected.rangeInt(2, 5);
        game.ticks = firstWindow + secondWindow - 1L;
        assertFalse(module.canJump(game));
        game.ticks = firstWindow + secondWindow;
        assertTrue(module.canJump(game));
    }

    @Test
    void antiAfkSamplesRandomIntervalOncePerAction() {
        AntiAfkModule module = new AntiAfkModule();
        module.setting("interval").setNumber(20.0);
        module.setting("max_interval").setNumber(30.0);
        module.setRngForTests(new Rng(3L));
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        Rng expected = new Rng(3L);
        long first = (long) (expected.range(20.0, 30.0) * 1_000_000_000.0);
        assertFalse(module.shouldAct(0L, game));
        assertFalse(module.shouldAct(first - 1L, game));
        assertTrue(module.shouldAct(first, game));
        long second = (long) (expected.range(20.0, 30.0) * 1_000_000_000.0);
        assertFalse(module.shouldAct(first + second - 1L, game));
        assertTrue(module.shouldAct(first + second, game));
    }

    @Test
    void timerSamplesReversedLegitBoundsInOrder() {
        TimerModule module = new TimerModule();
        module.setting("min").setNumber(1.2);
        module.setting("max").setNumber(0.8);
        module.setRngForTests(new Rng(2L));
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        double minimum = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 50; i++) {
            float multiplier = module.speedMultiplier(game);
            assertTrue(multiplier >= 0.8f && multiplier <= 1.2f,
                    "multiplier outside range: " + multiplier);
            if (multiplier < minimum) {
                minimum = multiplier;
            }
        }
        assertTrue(minimum < 1.2, "reversed bounds should still sample the full range");
    }

    @Test
    void rightClickerReleaseResetsTimingInsteadOfBurstingOnNextPress() {
        FakeGame game = new FakeGame();
        RightClickerModule module = new RightClickerModule();
        module.setNanoClock(game.virtualClock);
        module.setRngForTests(new Rng(9L));
        module.setting("cps").setNumber(20.0);
        module.setting("jitter").setNumber(0.0);
        module.setEnabled(true);
        game.useKey = true;
        for (int i = 0; i < 12; i++) {
            game.tick();
            module.onTick(game);
        }
        int before = game.rightClicks;
        assertTrue(before > 0);
        game.useKey = false;
        for (int i = 0; i < 100; i++) {
            game.tick();
            module.onTick(game);
        }
        game.useKey = true;
        game.tick();
        module.onTick(game);
        assertEquals(before, game.rightClicks);
    }

    @Test
    void autoHealRejectsNonFiniteHealth() {
        AutoHealModule module = new AutoHealModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldHeal(Float.NaN, 1, 1, game));
        assertTrue(module.shouldHeal(10.0f, 1, 1, game));
    }

    @Test
    void autoTotemRejectsNonFiniteHealthInSmartMode() {
        AutoTotemModule module = new AutoTotemModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldEquipTotem(Float.NaN, 1, false, game));
        assertTrue(module.shouldEquipTotem(5.0f, 1, false, game));
    }

    @Test
    void autoItemRejectsNonFiniteHealth() {
        AutoItemModule module = new AutoItemModule();
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldUse(null, Double.NaN, true, game));
        assertTrue(module.shouldUse(null, 5.0, true, game));
    }

    @Test
    void throwPotRejectsNonFiniteHealth() {
        ThrowPotModule module = new ThrowPotModule();
        module.setting("delay").setNumber(0.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldThrow(Float.NaN, 1, game));
        assertTrue(module.shouldThrow(10.0f, 1, game));
    }

    @Test
    void throwDebuffRejectsNonFiniteDistanceAndHealth() {
        ThrowDebuffModule module = new ThrowDebuffModule();
        module.setting("delay").setNumber(0.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        assertFalse(module.shouldThrow("poison", Double.NaN, 20.0, false, game));
        assertFalse(module.shouldThrow("poison", 5.0, Double.NaN, false, game));
        assertTrue(module.shouldThrow("poison", 5.0, 20.0, false, game));
    }

    @Test
    void autoArmorAndArmorSwitchTreatNaNHealthAsNotLow() {
        AutoArmorModule armor = new AutoArmorModule();
        armor.setting("only_while_low").setBool(true);
        armor.setEnabled(true);
        ArmorSwitchModule switcher = new ArmorSwitchModule();
        switcher.setting("only_while_low").setBool(true);
        switcher.setEnabled(true);
        FakeGame game = new FakeGame();
        game.health = Float.NaN;
        assertFalse(armor.shouldEquip("Helmet", 0, 3, 10, 10, false, 2, 10, 10, false, game));
        assertFalse(switcher.shouldSwitch(10, 90, true, game));
    }

    @Test
    void inventoryCleanerDoesNotRollChanceDuringCooldown() {
        List<Entry> entries = Arrays.asList(
                new Entry(1, "Stone", 64, false, false),
                new Entry(2, "Stone", 32, false, false));
        InventoryCleanerModule module = new InventoryCleanerModule();
        module.setting("delay").setNumber(2.0);
        module.setEnabled(true);
        FakeGame game = new FakeGame();
        module.onTick(game);
        assertArrayEquals(new int[] {2}, module.slotsToDrop(entries));
        game.ticks = 1L;
        module.onTick(game);
        module.setting("chance").setNumber(50.0);
        long seed = 1L;
        while (new Rng(seed).chance(0.5) == nextChance(seed)) {
            seed++;
        }
        module.setRngForTests(new Rng(seed));
        Rng expected = new Rng(seed);
        assertArrayEquals(new int[0], module.slotsToDrop(entries));
        game.ticks = 2L;
        module.onTick(game);
        int[] slots = module.slotsToDrop(entries);
        boolean success = expected.chance(0.5);
        assertArrayEquals(success ? new int[] {2} : new int[0], slots);
    }

    private static boolean nextChance(long seed) {
        Rng rng = new Rng(seed);
        rng.chance(0.5);
        return rng.chance(0.5);
    }

    @Test
    void aimTargetSelectorRejectsNaNMaxDistance() {
        AimTargetSelector.Candidate target = new AimTargetSelector.Candidate(
                "target", 0.0, 0.0, 1.0, 20.0, true, false);
        assertTrue(AimTargetSelector.best(0.0, 0.0, 0.0, 0.0f, 0.0f,
                Arrays.asList(target), Double.NaN, 90.0, false, false) == null);
    }
}
