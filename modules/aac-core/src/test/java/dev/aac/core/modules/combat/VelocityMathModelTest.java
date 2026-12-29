package dev.aac.core.modules.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

/** Verifies motion scaling and deterministic chance checks. */
class VelocityMathModelTest {
    private final VelocityMathModel model = new VelocityMathModel();
    private final Rng rng = new Rng(42L);

    @Test
    void defaultsRetainAllMotion() {
        assertEquals(100.0, model.horizontal());
        assertEquals(100.0, model.vertical());
        assertEquals(100.0, model.chance());
        assertArrayEquals(new double[] {-8, 6, 4}, model.apply(-8, 6, 4, rng));
    }

    @Test
    void horizontalScalesBothXAndZIndependentlyOfY() {
        model.setHorizontal(50.0);
        model.setVertical(0.0);
        assertArrayEquals(new double[] {-4, 0, 2}, model.apply(-8, 6, 4, rng));
    }

    @Test
    void verticalScalesOnlyYWithHorizontalMotionDisabled() {
        model.setHorizontal(0.0);
        model.setVertical(50.0);
        assertArrayEquals(new double[] {0, -3, 0}, model.apply(8, -6, 4, rng));
    }

    @Test
    void percentagesClampAtBothBounds() {
        model.setHorizontal(-1.0);
        model.setVertical(101.0);
        model.setChance(-1.0);
        assertEquals(0.0, model.horizontal());
        assertEquals(100.0, model.vertical());
        assertEquals(0.0, model.chance());

        model.setHorizontal(101.0);
        model.setVertical(-1.0);
        model.setChance(101.0);
        assertEquals(100.0, model.horizontal());
        assertEquals(0.0, model.vertical());
        assertEquals(100.0, model.chance());
    }

    @Test
    void nanRestoresEachDefault() {
        model.setHorizontal(10.0);
        model.setVertical(20.0);
        model.setChance(30.0);
        model.setHorizontal(Double.NaN);
        model.setVertical(Double.NaN);
        model.setChance(Double.NaN);
        assertEquals(100.0, model.horizontal());
        assertEquals(100.0, model.vertical());
        assertEquals(100.0, model.chance());
    }

    @Test
    void nullRngSkipsScalingEvenAtFullChance() {
        model.setHorizontal(0.0);
        model.setVertical(0.0);
        assertFalse(model.shouldApply(null));
        assertArrayEquals(new double[] {8, -6, 4}, model.apply(8, -6, 4, null));
    }

    @Test
    void zeroAndFullChanceDoNotConsumeRandomDraws() {
        model.setHorizontal(50.0);
        model.setChance(0.0);
        assertFalse(model.shouldApply(rng));
        assertArrayEquals(new double[] {8, -6, 4}, model.apply(8, -6, 4, rng));

        model.setChance(100.0);
        assertTrue(model.shouldApply(rng));
        assertArrayEquals(new double[] {4, -6, 2}, model.apply(8, -6, 4, rng));
        assertEquals(new Rng(42L).nextDouble(), rng.nextDouble());
    }

    @Test
    void seededChanceUsesOneDrawForTheWholeVector() {
        model.setHorizontal(50.0);
        model.setVertical(25.0);
        model.setChance(37.5);
        Rng reference = new Rng(42L);
        Rng decisions = new Rng(42L);
        Rng applications = new Rng(42L);
        double[] scaled = {-4, 1.5, 2};
        double[] original = {-8, 6, 4};
        for (int i = 0; i < 32; i++) {
            boolean expected = reference.chance(0.375);
            assertEquals(expected, model.shouldApply(decisions));
            assertArrayEquals(expected ? scaled : original, model.apply(-8, 6, 4, applications));
        }
        double next = reference.nextDouble();
        assertEquals(next, decisions.nextDouble());
        assertEquals(next, applications.nextDouble());
    }
}
