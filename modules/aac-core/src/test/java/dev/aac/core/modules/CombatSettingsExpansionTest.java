package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

/** Covers the expanded Combat settings and their default-preserving wiring. */
class CombatSettingsExpansionTest {
    @Test
    void aimAssistClickGateAndTargetAccessors() {
        AimAssistModule m = new AimAssistModule();
        m.setTargetProvider(game -> new double[] {20.0, 0.0});
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        m.setting("smooth_speed").setNumber(1.0);
        m.setting("only_while_clicking").setBool(true);
        m.setEnabled(true);
        FakeGame game = new FakeGame();
        for (int i = 0; i < 5; i++) {
            game.tick();
            m.onTick(game);
        }
        assertEquals(0.0f, game.yaw, 0.0f);
        game.attackKey = true;
        game.tick();
        m.onTick(game);
        assertTrue(game.yaw > 0.0f);
        assertFalse(m.aimsThroughWalls());
        assertTrue(m.aimsInvisible());
        assertFalse(m.ignoresTeams());
        assertFalse(m.isWeaponOnly());
    }

    @Test
    void autoClickerChanceBlockHitAndDamageClick() {
        FakeGame game = new FakeGame();
        AutoClickerModule m = new AutoClickerModule();
        m.setNanoClock(() -> game.nanoTime);
        m.setRngForTests(new Rng(12L));
        m.setting("chance").setNumber(0.0);
        m.setEnabled(true);
        game.attackKey = true;
        for (int i = 0; i < 30; i++) {
            game.tick();
            m.onTick(game);
        }
        assertEquals(0, game.leftClicks);
        assertEquals(0, m.clickCount());

        AutoClickerModule blockHit = new AutoClickerModule();
        blockHit.setNanoClock(() -> game.nanoTime);
        blockHit.setRngForTests(new Rng(12L));
        blockHit.setting("humanize").setMode("LINEAR");
        blockHit.setting("cps").setNumber(20.0);
        blockHit.setting("jitter").setNumber(0.0);
        blockHit.setting("block_hit").setNumber(100.0);
        blockHit.setEnabled(true);
        for (int i = 0; i < 20; i++) {
            game.tick();
            blockHit.onTick(game);
        }
        assertTrue(game.rightClicks > 0);
        assertEquals(game.leftClicks, game.rightClicks);

        AutoClickerModule damage = new AutoClickerModule();
        damage.setNanoClock(() -> game.nanoTime);
        damage.setRngForTests(new Rng(5L));
        damage.setting("click_on_damage").setBool(true);
        damage.setEnabled(true);
        int before = game.leftClicks;
        damage.onDamage(game);
        assertEquals(before + 1, game.leftClicks);
        assertTrue(damage.clicksWhileBreaking());
        assertFalse(damage.isWeaponOnly());
    }

    @Test
    void hitSelectNewGates() {
        FakeGame game = new FakeGame();
        HitSelectModule m = new HitSelectModule();
        m.setEnabled(true);
        m.setting("mode").setMode("DYNAMIC");
        game.hurtTime = 10;
        assertFalse(m.shouldAttack(game));
        m.setting("only_while_jumping").setBool(true);
        game.jumpKey = false;
        assertTrue(m.shouldAttack(game));
        game.jumpKey = true;
        assertFalse(m.shouldAttack(game));
        game.jumpKey = false;
        m.setting("only_while_jumping").setBool(false);
        game.health = 4.0f;
        m.setting("disable_on_low_health").setBool(true);
        m.setting("health").setNumber(6.0);
        assertTrue(m.shouldAttack(game));
        assertFalse(m.usesFakeSwing());
    }

    @Test
    void wTapForwardGatePreDelayAndBetweenResetDelay() {
        FakeGame game = new FakeGame();
        game.sprinting = true;
        game.forwardKey = false;
        WTapModule m = new WTapModule();
        m.setRngForTests(new Rng(1L));
        m.setting("chance").setNumber(1.0);
        m.setting("only_while_forward").setBool(false);
        m.setting("mode").setMode("WTAP");
        m.setting("delay").setNumber(1.0);
        m.setting("reset_delay").setNumber(2.0);
        m.setting("delay_between_reset").setNumber(10.0);
        m.setEnabled(true);
        m.onAttack(game);
        assertTrue(m.isPending());
        game.tick();
        m.onTick(game);
        assertTrue(game.sprinting);
        game.tick();
        m.onTick(game);
        assertTrue(game.sprinting);
        game.tick();
        m.onTick(game);
        assertFalse(game.sprinting);
        assertFalse(m.isPending());
        game.sprinting = true;
        m.onAttack(game);
        assertFalse(m.isPending(), "between-reset delay should block an immediate second tap");
        assertFalse(m.isPlayersOnly());
        assertFalse(m.isDisabledWhileChasing());
    }

    @Test
    void velocityHurtMovementAndBackGates() {
        FakeGame game = new FakeGame();
        VelocityModule m = new VelocityModule();
        m.setRngForTests(new Rng(2L));
        m.setEnabled(true);
        m.setting("only_while_hurt").setBool(true);
        assertFalse(m.shouldModify(game));
        game.hurtTime = 5;
        assertTrue(m.shouldModify(game));
        m.setting("only_while_hurt").setBool(false);
        m.setting("min_hurt_time").setNumber(6.0);
        assertFalse(m.shouldModify(game));
        game.hurtTime = 6;
        assertTrue(m.shouldModify(game));
        m.setting("min_hurt_time").setNumber(0.0);
        m.setting("max_hurt_time").setNumber(3.0);
        assertFalse(m.shouldModify(game));
        game.hurtTime = 0;
        m.setting("disable_while_back").setBool(true);
        game.forwardKey = true;
        assertTrue(m.shouldModify(game));
        assertFalse(m.isOnlyWhileTargeting());
    }

    @Test
    void noHitDelayChanceSprintGateAndDamageReset() {
        FakeGame game = new FakeGame();
        NoHitDelayModule m = new NoHitDelayModule();
        m.setRngForTests(new Rng(3L));
        m.setting("delay_ticks").setNumber(4.0);
        m.setEnabled(true);
        m.onAttack(game);
        assertFalse(m.canAttack(game));
        m.setting("chance").setNumber(0.0);
        assertTrue(m.canAttack(game));
        m.setting("chance").setNumber(100.0);
        m.setting("only_while_sprinting").setBool(true);
        assertTrue(m.canAttack(game));
        game.sprinting = true;
        assertFalse(m.canAttack(game));
        m.setting("only_while_sprinting").setBool(false);
        m.setting("reset_on_damage").setBool(true);
        m.onDamage(game);
        assertTrue(m.canAttack(game));
        assertFalse(m.isOnlyWhileTargeting());
        assertFalse(m.isWeaponOnly());
    }

    @Test
    void reachAndLagRangeMovementGates() {
        FakeGame game = new FakeGame();
        ReachModule reach = new ReachModule();
        reach.setEnabled(true);
        reach.setting("mode").setMode("STATIC");
        reach.setting("range").setNumber(3.1);
        reach.setting("sprint_only").setBool(true);
        assertFalse(reach.canReach(3.0, game));
        game.sprinting = true;
        assertTrue(reach.canReach(3.0, game));
        assertFalse(reach.reachesThroughWalls());
        assertFalse(reach.isWeaponOnly());
        assertFalse(reach.isOnlyWhileTargeting());

        LagRangeModule lag = new LagRangeModule();
        lag.setEnabled(true);
        lag.setting("mode").setMode("STATIC");
        lag.setting("range").setNumber(3.5);
        lag.setting("moving_only").setBool(true);
        game.sprinting = false;
        assertFalse(lag.canHit(3.0, game));
        game.forwardKey = true;
        assertTrue(lag.canHit(3.0, game));
        assertEquals(50L, lag.delayMillis());
        assertFalse(lag.isWeaponOnly());
    }

    @Test
    void rightClickerPauseOnAttackAndAccessors() {
        FakeGame game = new FakeGame();
        game.useKey = true;
        game.attackKey = true;
        RightClickerModule m = new RightClickerModule();
        m.setNanoClock(() -> game.nanoTime);
        m.setRngForTests(new Rng(4L));
        m.setting("only_while_use").setBool(false);
        m.setting("pause_on_attack").setBool(true);
        m.setting("jitter").setNumber(0.0);
        m.setEnabled(true);
        for (int i = 0; i < 30; i++) {
            game.tick();
            m.onTick(game);
        }
        assertEquals(0, game.rightClicks);
        assertFalse(m.isBlocksOnly());
        assertEquals(10.0, m.inventoryCps(), 0.0);
    }

    @Test
    void triggerBotMovementGatesAndAccessors() {
        FakeGame game = new FakeGame();
        TriggerBotModule m = new TriggerBotModule();
        m.setRngForTests(new Rng(6L));
        m.setEnabled(true);
        m.setting("only_while_sprinting").setBool(true);
        m.onTarget(true, 2.0, 1L);
        assertFalse(m.shouldAttack(game));
        game.sprinting = true;
        assertTrue(m.shouldAttack(game));
        m.setting("only_while_sprinting").setBool(false);
        m.setting("only_while_moving").setBool(true);
        game.sprinting = false;
        m.onTarget(true, 2.0, 2L);
        assertFalse(m.shouldAttack(game));
        assertFalse(m.isWeaponOnly());
        assertFalse(m.isPlayersOnly());
    }

    @Test
    void antiBotDetectionToggles() {
        AntiBotModule m = new AntiBotModule();
        m.setEnabled(true);
        FakeGame game = new FakeGame();
        AntiBotModule.Candidate noPing = new AntiBotModule.Candidate("Target", true, 20, true, false, false, true);
        assertTrue(m.isBot(noPing, game));
        m.setting("check_ping").setBool(false);
        assertFalse(m.isBot(noPing, game));
        m.setting("min_ticks").setNumber(30.0);
        AntiBotModule.Candidate young = new AntiBotModule.Candidate("Target", true, 20, true, true, false, true);
        assertTrue(m.isBot(young, game));
        m.setting("check_ticks").setBool(false);
        assertFalse(m.isBot(young, game));
        m.setting("check_name").setBool(false);
        AntiBotModule.Candidate badName = new AntiBotModule.Candidate("Target", false, 40, true, true, false, true);
        assertFalse(m.isBot(badName, game));
        m.setting("mode").setMode("HYPIXEL_2");
        m.setting("check_armor").setBool(false);
        m.setting("check_duplicate").setBool(false);
        AntiBotModule.Candidate unarmored = new AntiBotModule.Candidate("Target", true, 40, false, true, true, true);
        assertFalse(m.isBot(unarmored, game));
    }

    @Test
    void antiFireballSpeedWindowAndHoldingGate() {
        FakeGame game = new FakeGame();
        AntiFireballModule m = new AntiFireballModule();
        m.setRngForTests(new Rng(8L));
        m.setting("delay").setNumber(0.0);
        m.setEnabled(true);
        m.setting("min_speed").setNumber(2.0);
        assertFalse(m.shouldAttack(3.0, 1.0, game));
        assertTrue(m.shouldAttack(3.0, 2.5, game));
        m.setting("min_speed").setNumber(0.0);
        m.setting("max_speed").setNumber(1.0);
        assertFalse(m.shouldAttack(3.0, 2.5, game));
        m.setting("max_speed").setNumber(0.0);
        m.setting("only_while_holding").setBool(true);
        assertFalse(m.shouldAttack(3.0, 1.0, game));
        game.attackKey = true;
        assertTrue(m.shouldAttack(3.0, 1.0, game));
        assertFalse(m.isWeaponOnly());
        assertFalse(m.hitsThroughWalls());
    }

    @Test
    void backtrackInterpolationVerticalPauseAndAccessors() {
        BacktrackModule m = new BacktrackModule();
        m.setting("mode").setMode("STATIC");
        m.setting("delay").setNumber(50.0);
        m.setting("interpolate").setBool(true);
        m.setting("chance").setNumber(100.0);
        m.record(0L, 0.0, 0.0, 0.0);
        m.record(100_000_000L, 10.0, 10.0, 10.0);
        double[] mid = m.delayedPosition(100_000_000L);
        assertEquals(5.0, mid[0], 1e-6);
        assertEquals(5.0, mid[1], 1e-6);
        assertEquals(5.0, mid[2], 1e-6);

        m.setting("interpolate").setBool(false);
        m.setting("vertical").setBool(false);
        double[] flat = m.delayedPosition(100_000_000L);
        assertEquals(0.0, flat[0], 0.0);
        assertEquals(10.0, flat[1], 0.0);

        m.setting("vertical").setBool(true);
        m.setting("pause_on_damage").setBool(true);
        FakeGame game = new FakeGame();
        m.setEnabled(true);
        m.onDamage(game);
        double[] paused = m.delayedPosition(100_000_000L);
        assertEquals(10.0, paused[0], 0.0);
        assertFalse(m.isOnlyWhileTargeting());
        assertFalse(m.isWeaponOnly());
    }

    @Test
    void jumpResetHurtAndSprintGates() {
        FakeGame game = new FakeGame();
        JumpResetModule m = new JumpResetModule();
        m.setRngForTests(new Rng(9L));
        m.setEnabled(true);
        m.setting("only_while_hurt").setBool(true);
        assertFalse(m.shouldJump(true, true, game));
        game.hurtTime = 3;
        assertTrue(m.shouldJump(true, true, game));
        m.setting("only_while_hurt").setBool(false);
        m.setting("delay").setNumber(0.0);
        m.setting("only_while_sprinting").setBool(true);
        assertFalse(m.shouldJump(true, true, game));
        game.sprinting = true;
        assertTrue(m.shouldJump(true, true, game));
        assertFalse(m.isOnlyWhileTargeting());
        assertFalse(m.isWeaponOnly());
    }

    @Test
    void autoBlockHurtRangeAndClickGates() {
        FakeGame game = new FakeGame();
        AutoBlockModule m = new AutoBlockModule();
        m.setRngForTests(new Rng(10L));
        m.setting("delay").setNumber(0.0);
        m.setEnabled(true);
        m.setting("min_range").setNumber(2.0);
        assertFalse(m.shouldBlock(true, 1.5, false, game));
        assertTrue(m.shouldBlock(true, 2.5, false, game));
        m.setting("min_range").setNumber(0.0);
        m.setting("only_while_left_clicking").setBool(true);
        assertFalse(m.shouldBlock(true, 2.5, false, game));
        game.attackKey = true;
        assertTrue(m.shouldBlock(true, 2.5, false, game));
        m.setting("only_while_left_clicking").setBool(false);
        game.hurtTime = 10;
        m.setting("max_hurt_time").setNumber(5.0);
        assertFalse(m.shouldBlock(true, 2.5, false, game));
        m.setting("max_hurt_time").setNumber(10.0);
        m.setting("only_while_hurt").setBool(true);
        assertTrue(m.shouldBlock(true, 2.5, false, game));
        game.hurtTime = 0;
        assertFalse(m.shouldBlock(true, 2.5, false, game));
        assertFalse(m.isPlayersOnly());
    }

    @Test
    void sprintResetForwardAndLowHealthGates() {
        FakeGame game = new FakeGame();
        SprintResetModule m = new SprintResetModule();
        m.setRngForTests(new Rng(11L));
        m.setting("delay").setNumber(0.0);
        m.setEnabled(true);
        m.setting("only_while_forward").setBool(false);
        assertTrue(m.shouldReset(true, false, true, game));
        m.setting("only_while_forward").setBool(true);
        assertFalse(m.shouldReset(true, false, true, game));
        m.setting("disable_on_low_health").setBool(true);
        m.setting("health").setNumber(10.0);
        game.health = 8.0f;
        assertFalse(m.shouldReset(true, true, true, game));
        game.health = 15.0f;
        assertTrue(m.shouldReset(true, true, true, game));
        assertFalse(m.isOnlyWhileTargeting());
        assertFalse(m.isWeaponOnly());
    }

    @Test
    void autoWeaponDamageSlotWindowAndChance() {
        FakeGame game = new FakeGame();
        AutoWeaponModule m = new AutoWeaponModule();
        m.setRngForTests(new Rng(13L));
        m.setEnabled(true);
        int[] kinds = new int[] {1, 2, 1};
        double[] damage = new double[] {5.0, 9.0, 7.0};
        assertEquals(1, m.bestSlot(kinds, damage, 0));
        m.setting("min_damage").setNumber(8.0);
        assertEquals(1, m.bestSlot(kinds, damage, 0));
        m.setting("min_damage").setNumber(0.0);
        m.setting("min_slot").setNumber(2.0);
        assertEquals(2, m.bestSlot(kinds, damage, 0));
        m.setting("max_slot").setNumber(2.0);
        m.setting("min_slot").setNumber(0.0);
        m.setting("max_slot").setNumber(0.0);
        assertEquals(0, m.bestSlot(kinds, damage, 0));
        m.setting("max_slot").setNumber(8.0);
        m.setting("chance").setNumber(0.0);
        assertFalse(m.shouldSwitch(2, 0, game));
        assertFalse(m.isOnlyWhileTargeting());
    }

    @Test
    void silentAuraHealthClickRotationAndAccessors() {
        FakeGame game = new FakeGame();
        SilentAuraModule m = new SilentAuraModule();
        m.setEnabled(true);
        m.setting("min_health").setNumber(5.0);
        assertFalse(m.shouldAttack("Alex", 0, 0, 3, 4, true, 0, 0, 0, 0, 0, game));
        m.setting("min_health").setNumber(0.0);
        m.setting("max_health").setNumber(10.0);
        assertFalse(m.shouldAttack("Alex", 0, 0, 3, 20, true, 0, 0, 0, 0, 0, game));
        m.setting("max_health").setNumber(40.0);
        m.setting("only_while_clicking").setBool(true);
        assertFalse(m.shouldAttack("Alex", 0, 0, 3, 20, true, 0, 0, 0, 0, 0, game));
        game.attackKey = true;
        m.setting("rotation").setMode("VISIBLE");
        assertTrue(m.shouldAttack("Alex", 3, 0, 0, 20, true, 0, 0, 0, 0, 0, game));
        assertTrue(game.yaw < 0.0f && game.yaw >= -18.0f);
        assertTrue(Math.abs(game.pitch) <= 10.0f);
        assertTrue(m.aimsInvisible());
        assertFalse(m.hitsThroughWalls());
    }
}
