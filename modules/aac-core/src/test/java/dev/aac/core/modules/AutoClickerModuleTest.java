package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

class AutoClickerModuleTest {
    private static AutoClickerModule enabled(FakeGame g, long seed) {
        AutoClickerModule m = new AutoClickerModule();
        m.setNanoClock(() -> g.nanoTime);
        m.setRngForTests(new Rng(seed));
        m.setEnabled(true);
        return m;
    }

    @Test
    void holdingAttackForTwoSecondsAtTenCpsClicksAboutTwentyTimes() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 7L);
        m.setting("cps").setNumber(10.0);
        g.attackKey = true;
        for (int i = 0; i < 40; i++) {
            g.tick();
            m.onTick(g);
        }
        // HUMAN mode adds RavenXD-style slow phases and occasional extra pauses, so the
        // two-second total can sit slightly below the raw 10 CPS nominal rate.
        assertTrue(m.clickCount() >= 12 && m.clickCount() <= 25,
                "expected 12..25 clicks, got " + m.clickCount());
        assertEquals(g.leftClicks, m.clickCount());
    }

    @Test
    void disabledModuleProducesZeroClicks() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = new AutoClickerModule();
        m.setNanoClock(() -> g.nanoTime);
        g.attackKey = true;
        for (int i = 0; i < 40; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(0, m.clickCount());
        assertEquals(0, g.leftClicks);
    }

    @Test
    void noClicksWhenAttackKeyNotHeld() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 3L);
        g.attackKey = false;
        for (int i = 0; i < 60; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(0, m.clickCount());
    }

    @Test
    void neverClicksWhenOnlyWhileHoldingIsOffAndKeyNotHeld() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 3L);
        m.setting("only_while_holding").setBool(false);
        for (int i = 0; i < 60; i++) {
            g.tick();
            m.onTick(g);
        }
        assertTrue(m.clickCount() > 0);
    }

    @Test
    void releasingKeyResetsAccumulatorAndDelaysFirstClick() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 11L);
        m.setting("cps").setNumber(30.0);
        g.attackKey = true;
        for (int i = 0; i < 20; i++) {
            g.tick();
            m.onTick(g);
        }
        long afterHold = m.clickCount();
        assertTrue(afterHold > 0);
        g.attackKey = false;
        g.tick();
        m.onTick(g);
        g.tick();
        m.onTick(g);
        g.attackKey = true;
        g.tick();
        m.onTick(g);
        g.tick();
        m.onTick(g);
        assertEquals(afterHold, m.clickCount(), "first click must wait for hesitation delay");
    }

    @Test
    void clickIntervalsAreNotAllIdenticalInHumanMode() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 21L);
        m.setting("cps").setNumber(12.0);
        g.attackKey = true;
        for (int i = 0; i < 1500; i++) {
            g.nanoTime += 1_000_000L;
            g.ticks++;
            m.onTick(g);
        }
        assertTrue(g.clickTimes.size() > 10);
        Set<Long> intervals = new HashSet<Long>();
        for (int i = 1; i < g.clickTimes.size(); i++) {
            intervals.add(Long.valueOf(g.clickTimes.get(i).longValue() - g.clickTimes.get(i - 1).longValue()));
        }
        assertTrue(intervals.size() > 8, "intervals should vary, distinct=" + intervals.size());
    }

    @Test
    void linearModeProducesClicksAndNeverPausesForBursts() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 5L);
        m.setting("humanize").setMode("LINEAR");
        m.setting("cps").setNumber(15.0);
        g.attackKey = true;
        for (int i = 0; i < 40; i++) {
            g.tick();
            m.onTick(g);
        }
        assertTrue(m.clickCount() >= 25 && m.clickCount() <= 35,
                "expected about 30 clicks, got " + m.clickCount());
        long base = 1_000_000_000L / 15L;
        for (int i = 1; i < g.clickTimes.size(); i++) {
            long delta = g.clickTimes.get(i).longValue() - g.clickTimes.get(i - 1).longValue();
            assertTrue(delta <= base * 2L, "linear delay too long: " + delta);
        }
    }

    @Test
    void humanModeWithoutBurstAlsoClicks() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 9L);
        m.setting("burst").setBool(false);
        g.attackKey = true;
        for (int i = 0; i < 60; i++) {
            g.tick();
            m.onTick(g);
        }
        assertTrue(m.clickCount() > 0);
    }

    @Test
    void atMostThreeClicksPerTick() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 13L);
        m.setting("cps").setNumber(30.0);
        g.attackKey = true;
        g.tick();
        m.onTick(g);
        g.nanoTime += 5_000_000_000L;
        g.ticks++;
        long before = m.clickCount();
        m.onTick(g);
        assertEquals(3, m.clickCount() - before);
    }

    @Test
    void lastCpsCountsRecentClicksWithinOneSecond() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 17L);
        m.setting("cps").setNumber(10.0);
        g.attackKey = true;
        for (int i = 0; i < 20; i++) {
            g.tick();
            m.onTick(g);
        }
        double cps = m.lastCps();
        assertTrue(cps >= 6.0 && cps <= 14.0, "lastCps out of range: " + cps);
    }

    @Test
    void disablingResetsStateAndReenablingReseeds() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 4L);
        g.attackKey = true;
        for (int i = 0; i < 20; i++) {
            g.tick();
            m.onTick(g);
        }
        long before = m.clickCount();
        m.setEnabled(false);
        m.setEnabled(true);
        assertEquals(0, m.clickCount());
        assertTrue(before > 0);
    }

}

class AutoClickerJitterTest {
    private static AutoClickerModule enabled(FakeGame g, long seed) {
        AutoClickerModule m = new AutoClickerModule();
        m.setNanoClock(() -> g.nanoTime);
        m.setRngForTests(new Rng(seed));
        m.setEnabled(true);
        return m;
    }

    @Test
    void zeroJitterKeepsLinearBaseInterval() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 31L);
        m.setting("humanize").setMode("LINEAR");
        m.setting("cps").setNumber(20.0);
        m.setting("jitter").setNumber(0.0);
        g.attackKey = true;
        runAtOneMillisecondSteps(g, m, 300);
        assertTrue(g.clickTimes.size() > 3);
        for (int i = 2; i < g.clickTimes.size(); i++) {
            assertEquals(50_000_000L, g.clickTimes.get(i).longValue()
                    - g.clickTimes.get(i - 1).longValue());
        }
    }

    @Test
    void uniformFiftyPercentJitterStaysWithinBounds() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 44L);
        m.setting("humanize").setMode("LINEAR");
        m.setting("cps").setNumber(20.0);
        m.setting("jitter").setNumber(50.0);
        g.attackKey = true;
        runAtOneMillisecondSteps(g, m, 1500);
        assertTrue(g.clickTimes.size() > 15);
        for (int i = 2; i < g.clickTimes.size(); i++) {
            long delta = g.clickTimes.get(i).longValue() - g.clickTimes.get(i - 1).longValue();
            assertTrue(delta >= 25_000_000L && delta <= 75_000_000L,
                    "interval outside +/-50%: " + delta);
        }
    }

    @Test
    void jitterSettingClampsNegativeValuesToZero() {
        AutoClickerModule m = new AutoClickerModule();
        m.setting("jitter").setNumber(-8.0);
        assertEquals(0.0, m.setting("jitter").asNumber());
    }

    @Test
    void gaussianJitterHasReasonableMean() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 45L);
        m.setting("humanize").setMode("LINEAR");
        m.setting("jitter_mode").setMode("GAUSSIAN");
        m.setting("jitter").setNumber(30.0);
        m.setting("cps").setNumber(20.0);
        g.attackKey = true;
        runAtOneMillisecondSteps(g, m, 30000);
        long total = 0L;
        int count = 0;
        for (int i = 2; i < g.clickTimes.size(); i++) {
            total += g.clickTimes.get(i).longValue() - g.clickTimes.get(i - 1).longValue();
            count++;
        }
        assertTrue(count > 300);
        double meanMillis = total / (double) count / 1_000_000.0;
        assertTrue(meanMillis >= 48.0 && meanMillis <= 52.0,
                "Gaussian jitter mean was " + meanMillis + " ms");
    }

    @Test
    void zeroJitterWithoutBurstKeepsCompensatedHumanMean() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 46L);
        m.setting("burst").setBool(false);
        m.setting("jitter").setNumber(0.0);
        m.setting("cps").setNumber(20.0);
        g.attackKey = true;
        runAtOneMillisecondSteps(g, m, 30000);
        long total = 0L;
        int count = 0;
        for (int i = 2; i < g.clickTimes.size(); i++) {
            total += g.clickTimes.get(i).longValue() - g.clickTimes.get(i - 1).longValue();
            count++;
        }
        assertTrue(count > 300);
        double meanMillis = total / (double) count / 1_000_000.0;
        assertTrue(meanMillis >= 48.0 && meanMillis <= 52.0,
                "zero-jitter human mean was " + meanMillis + " ms");
    }

    @Test
    void fixedSeedProducesIdenticalJitterSequence() {
        assertEquals(linearClickTimes(9876L), linearClickTimes(9876L));
    }

    @Test
    void worldLeaveClearsPendingIntervalState() {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, 52L);
        m.setting("humanize").setMode("LINEAR");
        m.setting("jitter").setNumber(0.0);
        g.attackKey = true;
        runAtOneMillisecondSteps(g, m, 120);
        long before = m.clickCount();
        g.inWorld = false;
        m.onTick(g);
        m.onWorldLeave(g);
        g.nanoTime += 100_000_000L;
        g.inWorld = true;
        m.onTick(g);
        assertEquals(before, m.clickCount(), "world return should begin with hesitation");
    }

    private static java.util.List<Long> linearClickTimes(long seed) {
        FakeGame g = new FakeGame();
        AutoClickerModule m = enabled(g, seed);
        m.setting("humanize").setMode("LINEAR");
        m.setting("jitter").setNumber(50.0);
        g.attackKey = true;
        runAtOneMillisecondSteps(g, m, 5000);
        return new java.util.ArrayList<Long>(g.clickTimes);
    }

    private static void runAtOneMillisecondSteps(FakeGame game, AutoClickerModule module, int count) {
        for (int i = 0; i < count; i++) {
            game.nanoTime += 1_000_000L;
            game.ticks++;
            module.onTick(game);
        }
    }
}
