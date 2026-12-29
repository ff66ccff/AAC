package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks configurable reach expiration at nanosecond boundaries. */
class ReachDisplayFadeTest {
    @Test
    void invalidDurationsClearOnlyAfterTimeAdvances() {
        for (double invalid : new double[] {-1.0, Double.NaN}) {
            ReachDisplayModel model = new ReachDisplayModel();
            model.setFadeSeconds(invalid);
            assertEquals(0.0, model.fadeSeconds());
            model.onAttack(3.0, 100L);
            model.tick(100L);
            assertEquals("Reach 3.00 0.00s", model.line(100L));
            model.tick(101L);
            assertEquals("Reach --", model.line(101L));
        }
    }

    @Test
    void latestAttackRestartsFractionalFadeEvenWithTimeHidden() {
        ReachDisplayModel model = new ReachDisplayModel();
        assertEquals(2.0, model.fadeSeconds());
        model.setShowSeconds(false);
        model.setFadeSeconds(0.25);
        model.onAttack(3.0, 900_000_000L);
        model.onAttack(2.5, 1_000_000_000L);

        model.tick(1_250_000_000L);
        assertEquals("Reach 2.50", model.line(1_250_000_000L));
        model.tick(1_250_000_001L);
        assertEquals("Reach --", model.line(1_250_000_001L));
    }
}
