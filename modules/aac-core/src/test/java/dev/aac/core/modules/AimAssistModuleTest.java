package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.game.GameApi;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

class AimAssistModuleTest {
    private static final double EPS = 1e-6;

    private static void advance(FakeGame g, AimAssistModule m, int ticks) {
        for (int i = 0; i < ticks; i++) {
            g.tick();
            m.onTick(g);
        }
    }

    private static AimAssistModule enabled(double targetYaw, double targetPitch) {
        AimAssistModule m = new AimAssistModule();
        final double[] target = new double[] {targetYaw, targetPitch};
        m.setTargetProvider(game -> target);
        m.setEnabled(true);
        return m;
    }

    @Test
    void tickRetainsTargetUntilDistanceAdvantageExceedsMargin() {
        FakeGame g = new FakeGame();
        AimAssistModule m = new AimAssistModule();
        Map<String, Double> distances = new LinkedHashMap<>();
        distances.put("a", 4.0);
        distances.put("b", 5.0);
        m.setCandidateProvider(new AimAssistModule.CandidateProvider() {
            @Override public Map<String, Double> distances(GameApi game) { return distances; }
            @Override public double[] target(GameApi game, String id) {
                return new double[] {"a".equals(id) ? 2.0 : -2.0, 0.0};
            }
        });
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0);
        m.setting("smooth_speed").setNumber(1.0);
        m.setEnabled(true);
        advance(g, m, 1);
        assertEquals(2.0, g.yaw, EPS);
        distances.put("a", 6.0);
        advance(g, m, 1);
        assertEquals(2.0, g.yaw, EPS);
        distances.put("a", 6.5);
        advance(g, m, 1);
        assertEquals(-2.0, g.yaw, EPS);
    }

    private static String select(AimAssistModule m, String current, double other, long tick) {
        return m.selectTargetSticky(current, 5.0, Arrays.asList("a", "b"),
                Arrays.asList(5.0, other), tick);
    }

    @Test
    void stickyWindowExpiresAfterEightTicks() {
        AimAssistModule m = new AimAssistModule();
        assertEquals("a", select(m, null, 6.0, 10));
        assertEquals("a", select(m, "a", 4.5, 17));
        assertEquals("b", select(m, "a", 4.5, 18));
    }

    @Test
    void selectionUsesConfiguredMarginAndStickyTicks() {
        AimAssistModule m = new AimAssistModule();
        m.setting("switch_margin").setNumber(1.5);
        m.setting("sticky_ticks").setNumber(2);
        assertEquals("a", select(m, null, 6.0, 0));
        assertEquals("a", select(m, "a", 3.5, 1));
        assertEquals("b", select(m, "a", 3.5, 2));
    }

    @Test
    void worldLeaveResetsStickyWindow() {
        AimAssistModule m = new AimAssistModule();
        assertEquals("a", select(m, null, 6.0, 10));
        m.onWorldLeave(new FakeGame());
        assertEquals("b", select(m, "a", 4.5, 11));
    }

    @Test
    void disableResetsStickyWindow() {
        AimAssistModule m = new AimAssistModule();
        m.setEnabled(true);
        assertEquals("a", select(m, null, 6.0, 10));
        m.setEnabled(false);
        assertEquals("b", select(m, "a", 4.5, 11));
    }

    @Test
    void humanModeConvergesToTargetYawAndPitch() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(20.0, 5.0);
        advance(g, m, 200);
        assertEquals(20.0, g.yaw, 0.2);
        assertEquals(5.0, g.pitch, 0.2);
        double[] err = m.currentError();
        assertTrue(Math.abs(err[0]) <= 0.2 && Math.abs(err[1]) <= 0.2);
    }

    @Test
    void rangeSettingPreventsEngagementBeyondMaxAngle() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(30.0, 0.0);
        m.setting("range").setNumber(5.0);
        advance(g, m, 100);
        assertEquals(0.0, g.yaw, 0.0);
        assertEquals(0.0, g.pitch, 0.0);
    }

    @Test
    void noneModeMovesLinearlyAtSpeed() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(30.0, 0.0);
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        m.setting("speed").setNumber(120.0);
        m.setting("smooth_speed").setNumber(1.0);
        m.setting("range").setNumber(90.0);
        advance(g, m, 1);
        assertEquals(6.0, g.yaw, 1e-3, "one tick at 120 deg/s is 6 degrees");
        advance(g, m, 1);
        assertEquals(12.0, g.yaw, 1e-3);
        advance(g, m, 20);
        assertEquals(30.0, g.yaw, 0.05);
    }

    @Test
    void smoothingSettingsLimitTheRotationStep() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(30.0, 0.0);
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        m.setting("range").setNumber(90.0);
        m.setting("smooth_speed").setNumber(1.0);
        m.setting("max_step").setNumber(2.0);
        advance(g, m, 1);
        assertEquals(2.0, g.yaw, 1e-3);
    }

    @Test
    void defaultSmoothSpeedInterpolatesTowardCandidateAngle() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(30.0, 0.0);
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        m.setting("range").setNumber(90.0);
        advance(g, m, 1);
        assertEquals(3.0, g.yaw, 1e-3);
    }

    @Test
    void terminalSnapReachesTargetWhenAlreadyInsideStopThreshold() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(0.03, 0.02);
        advance(g, m, 1);
        assertEquals(0.03, g.yaw, 1e-6);
        assertEquals(0.02, g.pitch, 1e-6);
        assertEquals(0.0, m.currentError()[0], 0.0);
        assertEquals(0.0, m.currentError()[1], 0.0);
    }

    @Test
    void reactionDelayHoldsViewForFirstTick() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(20.0, 5.0);
        m.setting("reaction").setNumber(0.2);
        advance(g, m, 1);
        assertEquals(0.0, g.yaw, 0.0);
        assertEquals(0.0, g.pitch, 0.0);
        advance(g, m, 10);
        assertTrue(g.yaw > 0.0, "movement should start after the reaction delay");
    }

    @Test
    void verticalOffLeavesPitchUnchanged() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(10.0, 20.0);
        m.setting("vertical").setBool(false);
        advance(g, m, 200);
        assertEquals(0.0, g.pitch, 0.0);
        assertEquals(10.0, g.yaw, 0.2);
    }

    @Test
    void targetDisappearsStopsMovementAndClearsError() {
        FakeGame g = new FakeGame();
        AimAssistModule m = new AimAssistModule();
        m.setTargetProvider(game -> game.tickCount() <= 20 ? new double[] {20.0, 5.0} : null);
        m.setting("humanize").setMode("NONE");
        m.setEnabled(true);
        advance(g, m, 20);
        float yawAfter = g.yaw;
        float pitchAfter = g.pitch;
        advance(g, m, 20);
        assertEquals(yawAfter, g.yaw, 0.0);
        assertEquals(pitchAfter, g.pitch, 0.0);
        assertEquals(0.0, m.currentError()[0], 0.0);
        assertEquals(0.0, m.currentError()[1], 0.0);
    }

    @Test
    void disabledModuleNeverMoves() {
        FakeGame g = new FakeGame();
        AimAssistModule m = new AimAssistModule();
        m.setTargetProvider(game -> new double[] {20.0, 5.0});
        advance(g, m, 50);
        assertEquals(0.0, g.yaw, 0.0);
        assertEquals(0.0, g.pitch, 0.0);
    }

    @Test
    void stopsWhenErrorUnderThresholdAndTracksNewTarget() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(10.0, 0.0);
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        m.setting("range").setNumber(180.0);
        m.setting("smooth_speed").setNumber(1.0);
        advance(g, m, 30);
        assertEquals(10.0, g.yaw, 1e-3);
        final double[] next = new double[] {-15.0, 4.0};
        m.setTargetProvider(game -> next);
        advance(g, m, 60);
        assertEquals(-15.0, g.yaw, 1e-3);
        assertEquals(4.0, g.pitch, 1e-3);
    }

    @Test
    void yawWrapsAcrossThePlusMinus180Boundary() {
        FakeGame g = new FakeGame();
        g.yaw = 175.0f;
        AimAssistModule m = enabled(-175.0, 0.0);
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        m.setting("smooth_speed").setNumber(1.0);
        advance(g, m, 30);
        assertTrue(Math.abs(g.yaw - (-175.0f)) <= 0.05 || Math.abs(g.yaw - 185.0f) <= 0.05,
                "yaw did not wrap toward target: " + g.yaw);
    }

    @Test
    void defaultProviderDoesNothing() {
        FakeGame g = new FakeGame();
        AimAssistModule m = new AimAssistModule();
        m.setEnabled(true);
        advance(g, m, 30);
        assertEquals(0.0, g.yaw, EPS);
        assertEquals(0.0, g.pitch, EPS);
    }
}
