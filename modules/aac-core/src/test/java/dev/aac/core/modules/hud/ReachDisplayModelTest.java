package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReachDisplayModelTest {
    @Test
    void recordsHitAndClearsAfterFade() {
        ReachDisplayModel model = new ReachDisplayModel();

        model.onAttack(3.25, 1_000_000_000L);
        assertEquals("Reach 3.25 0.50s", model.line(1_500_000_000L));

        model.tick(3_000_000_000L);
        assertEquals("Reach 3.25 2.00s", model.line(3_000_000_000L));
        model.tick(3_000_000_001L);
        assertEquals("Reach --", model.line(3_000_000_001L));
    }

    @Test
    void formatsReachLineWithTwoDecimals() {
        ReachDisplayModel model = new ReachDisplayModel();

        model.onAttack(4.5, 2_000_000_000L);

        assertEquals("Reach 4.50 0.25s", model.line(2_250_000_000L));
        model.onAttack(0.0, 2_500_000_000L);
        assertEquals("Reach --", model.line(2_500_000_000L));
    }

    @Test
    void canHideElapsedSeconds() {
        ReachDisplayModel model = new ReachDisplayModel();

        model.setShowSeconds(false);
        model.onAttack(2.125, 3_000_000_000L);

        assertEquals("Reach 2.13", model.line(4_000_000_000L));
    }

    @Test
    void resetClearsTheCurrentMeasurement() {
        ReachDisplayModel model = new ReachDisplayModel();

        model.setShowSeconds(false);
        model.onAttack(5.0, 4_000_000_000L);
        model.reset();

        assertEquals("Reach --", model.line(4_500_000_000L));
        assertEquals(false, model.showSeconds());
    }
}
