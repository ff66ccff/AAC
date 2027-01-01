package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class WTapModuleTest {
    private static WTapModule enabled(long seed) {
        WTapModule m = new WTapModule();
        m.setRngForTests(new Rng(seed));
        m.setEnabled(true);
        return m;
    }

    @Test
    void attackWhileSprintingAndForwardResetsSprintWithinWindow() {
        WTapModule m = enabled(1L);
        m.setting("chance").setNumber(1.0);
        m.setting("mode").setMode("WTAP");
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        assertFalse(m.isPending());
        m.onAttack(g);
        assertTrue(m.isPending());
        m.onTick(g);
        assertFalse(g.sprinting);
        assertTrue(m.isPending(), "WTAP default window lasts more than one tick");
        assertEquals(1, g.sprintSetCalls);
        m.onTick(g);
        assertTrue(g.sprinting || !m.isPending());
    }

    @Test
    void afterDelayExpiresCanSprintAgain() {
        WTapModule m = enabled(2L);
        m.setting("chance").setNumber(1.0);
        m.setting("mode").setMode("WTAP");
        m.setting("delay").setNumber(3.0);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        m.onAttack(g);
        for (int i = 0; i < 3; i++) {
            m.onTick(g);
        }
        assertFalse(m.isPending());
        assertEquals(1, g.sprintSetCalls);
        g.sprinting = true;
        m.onAttack(g);
        assertTrue(m.isPending(), "a new tap may start after expiry");
        m.onTick(g);
        assertFalse(g.sprinting);
        assertEquals(2, g.sprintSetCalls);
    }

    @Test
    void sprintResetModeUsesSingleTickWindow() {
        WTapModule m = enabled(3L);
        m.setting("chance").setNumber(1.0);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        m.onAttack(g);
        m.onTick(g);
        assertFalse(g.sprinting);
        assertFalse(m.isPending());
    }

    @Test
    void zeroChanceNeverTriggers() {
        WTapModule m = enabled(4L);
        m.setting("chance").setNumber(0.0);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        m.onAttack(g);
        assertFalse(m.isPending());
        m.onTick(g);
        assertTrue(g.sprinting);
        assertEquals(0, g.sprintSetCalls);
    }

    @Test
    void notForwardOrNotSprintingDoesNotTrigger() {
        WTapModule m = enabled(5L);
        m.setting("chance").setNumber(1.0);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = false;
        m.onAttack(g);
        assertFalse(m.isPending());
        g.forwardKey = true;
        g.sprinting = false;
        m.onAttack(g);
        assertFalse(m.isPending());
    }

    @Test
    void disabledModuleIgnoresAttackAndTick() {
        WTapModule m = new WTapModule();
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        m.onAttack(g);
        assertFalse(m.isPending());
        m.onTick(g);
        assertTrue(g.sprinting);
        assertEquals(0, g.sprintSetCalls);
    }

    @Test
    void worldLeaveClearsPendingTap() {
        WTapModule m = enabled(6L);
        m.setting("chance").setNumber(1.0);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        m.onAttack(g);
        m.onWorldLeave(g);
        assertFalse(m.isPending());
        m.onTick(g);
        assertTrue(g.sprinting);
    }

    @Test
    void silentModeRequestsPacketResetWithoutChangingClientSprint() {
        WTapModule m = enabled(8L);
        m.setting("chance").setNumber(1.0);
        m.setting("mode").setMode("SILENT");
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        m.onAttack(g);
        assertTrue(m.isPending());
        m.onTick(g);
        assertTrue(g.sprinting, "silent mode keeps client sprinting");
        assertTrue(m.consumeSilentReset(), "one packet reset should be consumed");
        assertFalse(m.consumeSilentReset());
        assertFalse(m.isPending());
        assertTrue(g.sprinting);
        assertEquals(0, g.sprintSetCalls);
    }

    @Test
    void silentModeHonorsChanceAndResetDelay() {
        WTapModule m = enabled(9L);
        m.setting("mode").setMode("SILENT");
        m.setting("reset_delay").setNumber(2.0);
        m.setting("chance").setNumber(0.0);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        m.onAttack(g);
        assertFalse(m.isPending());
        m.onTick(g);
        assertFalse(m.consumeSilentReset());

        m.setting("chance").setNumber(1.0);
        m.onAttack(g);
        assertTrue(m.isPending());
        m.onTick(g);
        assertTrue(g.sprinting);
        assertFalse(m.consumeSilentReset(), "reset_delay holds the packet reset");
        m.onTick(g);
        assertTrue(g.sprinting);
        assertFalse(m.consumeSilentReset(), "second reset_delay tick still holds");
        m.onTick(g);
        assertTrue(m.consumeSilentReset());
        assertTrue(g.sprinting);
        assertEquals(0, g.sprintSetCalls);
    }

    @Test
    void setSprintingFalseCalledOnlyOncePerTap() {
        WTapModule m = enabled(7L);
        m.setting("chance").setNumber(1.0);
        m.setting("mode").setMode("WTAP");
        m.setting("delay").setNumber(5.0);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        m.onAttack(g);
        for (int i = 0; i < 5; i++) {
            m.onTick(g);
        }
        assertEquals(1, g.sprintSetCalls);
        assertFalse(m.isPending());
    }

    @Test
    void playersOnlyRequiresHittablePlayerTarget() {
        WTapModule m = enabled(10L);
        m.setting("chance").setNumber(1.0);
        m.setting("players_only").setBool(true);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        // Mob/non-player target is rejected even when alive.
        g.targetIsPlayer = false;
        m.onAttack(g);
        assertFalse(m.isPending());
        // A player still inside the hittable hurt window (Raven default 3) is accepted.
        g.targetIsPlayer = true;
        g.targetHurtTime = 3;
        m.onAttack(g);
        assertTrue(m.isPending());
        m.onWorldLeave(g);
        // A player with a longer hurt time is skipped.
        g.targetHurtTime = 4;
        m.onAttack(g);
        assertFalse(m.isPending());
        // Without players_only the same player is irrelevant; a non-living target is skipped.
        WTapModule all = enabled(11L);
        all.setting("chance").setNumber(1.0);
        g.targetIsLiving = false;
        all.onAttack(g);
        assertFalse(all.isPending());
        g.targetIsLiving = true;
        g.targetHurtTime = 9;
        all.onAttack(g);
        assertTrue(all.isPending());
    }

    @Test
    void disableWhileChasingSkipsFarTargetsNotFacingPlayer() {
        WTapModule m = enabled(12L);
        m.setting("chance").setNumber(1.0);
        m.setting("disable_while_chasing").setBool(true);
        FakeGame g = new FakeGame();
        g.sprinting = true;
        g.forwardKey = true;
        // Target more than 1 block away and not facing the player -> treated as chasing.
        g.targetDistanceSq = 4.0;
        g.targetFacingPlayer = false;
        m.onAttack(g);
        assertFalse(m.isPending());
        // Facing the player within 90 degrees -> tap is allowed.
        g.targetFacingPlayer = true;
        m.onAttack(g);
        assertTrue(m.isPending());
        m.onWorldLeave(g);
        // Adjacent target (distanceSq <= 1) is never considered "away", even if not facing.
        g.targetDistanceSq = 0.5;
        g.targetFacingPlayer = false;
        m.onAttack(g);
        assertTrue(m.isPending());
        // Without disable_while_chasing the same away target is allowed.
        WTapModule all = enabled(13L);
        all.setting("chance").setNumber(1.0);
        FakeGame away = new FakeGame();
        away.sprinting = true;
        away.forwardKey = true;
        away.targetDistanceSq = 9.0;
        away.targetFacingPlayer = false;
        all.onAttack(away);
        assertTrue(all.isPending());
    }
}
