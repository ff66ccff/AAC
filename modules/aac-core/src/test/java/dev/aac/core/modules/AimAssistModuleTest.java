package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AimAssistModuleTest {
    private static final double EPS = 1e-6;

    private static AimAssistModule enabled(FakeGame g, double targetYaw, double targetPitch) {
        AimAssistModule m = new AimAssistModule();
        final double[] target = new double[] {targetYaw, targetPitch};
        m.setTargetProvider(game -> target);
        m.setEnabled(true);
        return m;
    }

    @Test
    void humanModeConvergesToTargetYawAndPitch() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(g, 20.0, 5.0);
        for (int i = 0; i < 200; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(20.0, g.yaw, 0.2);
        assertEquals(5.0, g.pitch, 0.2);
        double[] err = m.currentError();
        assertTrue(Math.abs(err[0]) <= 0.2 && Math.abs(err[1]) <= 0.2);
    }

    @Test
    void rangeSettingPreventsEngagementBeyondMaxAngle() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(g, 30.0, 0.0);
        m.setting("range").setNumber(5.0);
        for (int i = 0; i < 100; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(0.0, g.yaw, 0.0);
        assertEquals(0.0, g.pitch, 0.0);
    }

    @Test
    void noneModeMovesLinearlyAtSpeed() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(g, 30.0, 0.0);
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        m.setting("speed").setNumber(120.0);
        m.setting("range").setNumber(90.0);
        g.tick();
        m.onTick(g);
        assertEquals(6.0, g.yaw, 1e-3, "one tick at 120 deg/s is 6 degrees");
        g.tick();
        m.onTick(g);
        assertEquals(12.0, g.yaw, 1e-3);
        for (int i = 0; i < 20; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(30.0, g.yaw, 0.05);
    }

    @Test
    void reactionDelayHoldsViewForFirstTick() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(g, 20.0, 5.0);
        m.setting("reaction").setNumber(0.2);
        g.tick();
        m.onTick(g);
        assertEquals(0.0, g.yaw, 0.0);
        assertEquals(0.0, g.pitch, 0.0);
        for (int i = 0; i < 10; i++) {
            g.tick();
            m.onTick(g);
        }
        assertTrue(g.yaw > 0.0, "movement should start after the reaction delay");
    }

    @Test
    void verticalOffLeavesPitchUnchanged() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(g, 10.0, 20.0);
        m.setting("vertical").setBool(false);
        for (int i = 0; i < 200; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(0.0, g.pitch, 0.0);
        assertEquals(10.0, g.yaw, 0.2);
    }

    @Test
    void targetDisappearsStopsMovementAndClearsError() {
        FakeGame g = new FakeGame();
        AimAssistModule m = new AimAssistModule();
        final double[][] holder = new double[][] {new double[] {20.0, 5.0}};
        m.setTargetProvider(game -> holder[0]);
        m.setting("humanize").setMode("NONE");
        m.setEnabled(true);
        for (int i = 0; i < 20; i++) {
            g.tick();
            m.onTick(g);
        }
        float yawAfter = g.yaw;
        float pitchAfter = g.pitch;
        holder[0] = null;
        for (int i = 0; i < 20; i++) {
            g.tick();
            m.onTick(g);
        }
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
        for (int i = 0; i < 50; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(0.0, g.yaw, 0.0);
        assertEquals(0.0, g.pitch, 0.0);
    }

    @Test
    void stopsWhenErrorUnderThresholdAndTracksNewTarget() {
        FakeGame g = new FakeGame();
        AimAssistModule m = enabled(g, 10.0, 0.0);
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        m.setting("range").setNumber(180.0);
        for (int i = 0; i < 30; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(10.0, g.yaw, 1e-3);
        final double[] next = new double[] {-15.0, 4.0};
        m.setTargetProvider(game -> next);
        for (int i = 0; i < 60; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(-15.0, g.yaw, 1e-3);
        assertEquals(4.0, g.pitch, 1e-3);
    }

    @Test
    void yawWrapsAcrossThePlusMinus180Boundary() {
        FakeGame g = new FakeGame();
        g.yaw = 175.0f;
        AimAssistModule m = enabled(g, -175.0, 0.0);
        m.setting("humanize").setMode("NONE");
        m.setting("reaction").setNumber(0.0);
        for (int i = 0; i < 30; i++) {
            g.tick();
            m.onTick(g);
        }
        assertTrue(Math.abs(g.yaw - (-175.0f)) <= 0.05 || Math.abs(g.yaw - 185.0f) <= 0.05,
                "yaw did not wrap toward target: " + g.yaw);
    }

    @Test
    void defaultProviderDoesNothing() {
        FakeGame g = new FakeGame();
        AimAssistModule m = new AimAssistModule();
        m.setEnabled(true);
        for (int i = 0; i < 30; i++) {
            g.tick();
            m.onTick(g);
        }
        assertEquals(0.0, g.yaw, EPS);
        assertEquals(0.0, g.pitch, EPS);
    }
}
