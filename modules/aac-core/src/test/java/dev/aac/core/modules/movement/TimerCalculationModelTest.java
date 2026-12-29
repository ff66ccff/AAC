package dev.aac.core.modules.movement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests timer duration scaling and range handling. */
class TimerCalculationModelTest {
    @Test
    void scalesDurationsAtCommonSpeeds() {
        TimerCalculationModel model = new TimerCalculationModel();
        assertEquals(100, model.adjustedMillis(100, 0));

        model.setSpeed(2.0);
        assertEquals(50, model.adjustedMillis(100, 0));

        model.setSpeed(0.5);
        assertEquals(200, model.adjustedMillis(100, 0));
    }

    @Test
    void clampsSpeedAndRangeAndUsesDefaultForNan() {
        TimerCalculationModel model = new TimerCalculationModel();
        model.setSpeed(50.0);
        assertEquals(10.0, model.speed());

        model.setRange(-4.0, 40.0);
        assertEquals(10.0, model.speed());
        model.setSpeed(30.0);
        assertEquals(20.0, model.speed());
        model.setSpeed(0.0);
        assertEquals(0.1, model.speed());

        model.setRange(4.0, 2.0);
        assertEquals(2.0, model.speed());
        model.setSpeed(Double.NaN);
        assertEquals(2.0, model.speed());
    }

    @Test
    void returnsBaseDurationForZeroAndNonPositiveBase() {
        TimerCalculationModel model = new TimerCalculationModel();
        assertEquals(0, model.adjustedMillis(0, 7));
        assertEquals(-5, model.adjustedMillis(-5, 7));
    }

    @Test
    void carriesIntegerRemainderAcrossAdjustments() {
        TimerCalculationModel model = new TimerCalculationModel();
        model.setSpeed(2.0);

        int[] first = model.adjust(10, 1);
        assertArrayEquals(new int[] {5, 1}, first);
        assertArrayEquals(new int[] {5, 1}, model.adjust(10, first[1]));
    }

    @Test
    void adjustReturnsDurationAndNewRemainder() {
        TimerCalculationModel model = new TimerCalculationModel();
        model.setSpeed(3.0);
        assertArrayEquals(new int[] {3, 1}, model.adjust(10, 0));
        assertArrayEquals(new int[] {4, 2}, model.adjust(10, 4));
    }
}
