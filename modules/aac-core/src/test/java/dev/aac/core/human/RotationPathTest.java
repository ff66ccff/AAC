package dev.aac.core.human;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RotationPathTest {

    @Test
    void startsAtStartPointAndEndsAtTarget() {
        Rng rng = new Rng(101L);
        RotationPath path = new RotationPath(rng, 10.0, 5.0, 40.0, -10.0, 180.0, 0.5);
        double[] start = path.sample(0.0);
        assertEquals(10.0, start[0], 0.0);
        assertEquals(5.0, start[1], 0.0);

        double[] target = path.target();
        assertEquals(40.0, target[0], 0.0);
        assertEquals(-10.0, target[1], 0.0);

        double duration = path.durationSeconds();
        assertTrue(duration >= 0.03, "duration below minimum: " + duration);
        assertFalse(path.isFinished(0.0));
        assertFalse(path.isFinished(duration * 0.5));

        double[] end = path.sample(duration);
        assertEquals(40.0, end[0], 0.0);
        assertEquals(-10.0, end[1], 0.0);
        assertTrue(path.isFinished(duration));
        assertTrue(Math.abs(Jitter.wrapAngleDifference(end[0], 40.0)) <= 1.0);
        assertTrue(Math.abs(Jitter.wrapAngleDifference(end[1], -10.0)) <= 1.0);
    }

    @Test
    void durationMatchesDistanceOverSpeedWithMinimum() {
        Rng rng = new Rng(1L);
        RotationPath path = new RotationPath(rng, 0.0, 0.0, 36.0, 0.0, 180.0, 0.5);
        assertEquals(0.2, path.durationSeconds(), 1.0e-9);

        RotationPath tiny = new RotationPath(rng, 0.0, 0.0, 0.01, 0.0, 180.0, 0.5);
        assertTrue(tiny.durationSeconds() >= 0.03);
        assertTrue(tiny.isFinished(0.03));
    }

    @Test
    void overshootIsSuppressedAtHighSmoothness() {
        for (long seed = 0; seed < 300; seed++) {
            Rng rng = new Rng(seed);
            RotationPath path = new RotationPath(rng, 0.0, 0.0, 45.0, 0.0, 180.0, 0.95);
            double maxOvershoot = 0.0;
            double maxWobble = 0.0;
            for (int i = 1; i <= 200; i++) {
                double t = path.durationSeconds() * i / 200.0;
                double[] sample = path.sample(t);
                maxOvershoot = Math.max(maxOvershoot, sample[0] - 45.0);
                maxWobble = Math.max(maxWobble, Math.abs(sample[1]));
            }
            assertTrue(maxOvershoot <= 3.5, "overshoot above 3.5 degrees: " + maxOvershoot);
            assertTrue(maxWobble <= 0.25 + 1.0e-9, "wobble too large: " + maxWobble);
        }
    }

    @Test
    void overshootTailIsBoundedAndMainAxisIsMonotonicWithoutIt() {
        int overshootingSeeds = 0;
        for (long seed = 0; seed < 200; seed++) {
            Rng rng = new Rng(seed);
            RotationPath path = new RotationPath(rng, 0.0, 0.0, 60.0, 10.0, 200.0, 0.4);
            double previousYaw = 0.0;
            double maxOvershoot = 0.0;
            boolean monotonic = true;
            for (int i = 1; i <= 400; i++) {
                double u = path.durationSeconds() * i / 400.0 / path.durationSeconds();
                double yaw = path.sample(path.durationSeconds() * i / 400.0)[0];
                if (yaw < previousYaw - 1.0e-9) {
                    monotonic = false;
                }
                previousYaw = yaw;
                double eased = AimNoise.smoothStep(0.0, 1.0, u);
                double baseYaw = 60.0 * (0.4 * eased + 0.6 * u);
                maxOvershoot = Math.max(maxOvershoot, yaw - baseYaw);
            }
            assertTrue(maxOvershoot <= 4.0 + 1.0e-9, "overshoot above 4 degrees: " + maxOvershoot);
            if (maxOvershoot <= 1.0e-9) {
                assertTrue(monotonic, "main axis not monotonic without overshoot at seed " + seed);
            } else {
                overshootingSeeds++;
            }
        }
        assertTrue(overshootingSeeds >= 10,
                "overshoot too rare across 200 seeds: " + overshootingSeeds);
    }

    @Test
    void wobbleStaysWithinAmplitudeBoundAndFadesOut() {
        Rng rng = new Rng(88L);
        RotationPath path = new RotationPath(rng, 0.0, 10.0, 2.0, -50.0, 180.0, 0.5);
        double maxAbsWobble = 0.0;
        for (int i = 1; i < 200; i++) {
            double t = (double) i / 200.0;
            double[] sample = path.sample(path.durationSeconds() * t);
            double eased = AimNoise.smoothStep(0.0, 1.0, t);
            double progress = 0.5 * eased + 0.5 * t;
            double baseYaw = 2.0 * progress;
            double wobble = Math.abs(sample[0] - baseYaw);
            maxAbsWobble = Math.max(maxAbsWobble, wobble);
            assertTrue(wobble <= 0.25 * (1.0 - t) + 1.0e-9, "wobble bound violated at t=" + t);
        }
        assertTrue(maxAbsWobble > 0.0, "expected band-limited wobble");
        assertTrue(maxAbsWobble <= 0.25 + 1.0e-9, "wobble too large: " + maxAbsWobble);
    }

    @Test
    void sampleBeforeStartAndAfterEndAreClamped() {
        Rng rng = new Rng(9L);
        RotationPath path = new RotationPath(rng, 1.0, 2.0, 3.0, 4.0, 0.0, 2.0);
        double[] before = path.sample(-5.0);
        assertEquals(1.0, before[0], 0.0);
        assertEquals(2.0, before[1], 0.0);
        double[] after = path.sample(100.0);
        assertEquals(3.0, after[0], 0.0);
        assertEquals(4.0, after[1], 0.0);
        assertTrue(path.durationSeconds() >= 0.03);
    }

    @Test
    void targetReturnsDefensiveCopy() {
        Rng rng = new Rng(3L);
        RotationPath path = new RotationPath(rng, 0.0, 0.0, 10.0, 20.0, 180.0, 0.5);
        double[] target = path.target();
        target[0] = 999.0;
        assertEquals(10.0, path.target()[0], 0.0);
    }
}
