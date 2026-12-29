package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StrafeModuleTest {
    private static StrafeModule enabled() {
        StrafeModule m = new StrafeModule();
        m.setEnabled(true);
        return m;
    }

    @Test
    void adaptiveBoostsStrafeWhenBothPressed() {
        StrafeModule m = enabled();
        double[] out = m.adjustMotion(1.0, 1.0);
        assertEquals(1.0, out[0], 1e-9);
        assertTrue(out[1] > 1.0, "strafe should be boosted, got " + out[1]);
        assertEquals(1.25, out[1], 1e-9);
    }

    @Test
    void adaptiveScalesBoostWithFactor() {
        StrafeModule m = enabled();
        m.setting("factor").setNumber(1.2);
        double[] out = m.adjustMotion(1.0, 1.0);
        assertEquals(1.2, out[0], 1e-9);
        assertEquals(1.3, out[1], 1e-9);
    }

    @Test
    void forwardZeroLeavesStrafeUnaffectedByAdaptiveBoost() {
        StrafeModule m = enabled();
        double[] out = m.adjustMotion(0.0, 1.0);
        assertEquals(0.0, out[0], 0.0);
        assertEquals(1.0, out[1], 1e-9);
    }

    @Test
    void strafeZeroIsNotBoosted() {
        StrafeModule m = enabled();
        double[] out = m.adjustMotion(1.0, 0.0);
        assertEquals(1.0, out[0], 1e-9);
        assertEquals(0.0, out[1], 0.0);
    }

    @Test
    void normalModeDoesNotBoostPerpendicularComponent() {
        StrafeModule m = enabled();
        m.setting("mode").setMode("NORMAL");
        double[] out = m.adjustMotion(1.0, 1.0);
        assertEquals(1.0, out[0], 1e-9);
        assertEquals(1.0, out[1], 1e-9);
    }

    @Test
    void disabledModuleReturnsInputUnchanged() {
        StrafeModule m = new StrafeModule();
        m.setting("factor").setNumber(1.5);
        double[] out = m.adjustMotion(1.0, 1.0);
        assertEquals(1.0, out[0], 0.0);
        assertEquals(1.0, out[1], 0.0);
    }

    @Test
    void negativeComponentsAreHandled() {
        StrafeModule m = enabled();
        double[] out = m.adjustMotion(-1.0, -1.0);
        assertEquals(-1.0, out[0], 1e-9);
        assertEquals(-1.25, out[1], 1e-9);
    }
}
