package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests spread calculation and crosshair line offset ordering. */
class CrosshairSpreadModelTest {
    @Test
    void calculatesDefaultSpreadForMovementSneakingAndCooldown() {
        CrosshairSpreadModel model = new CrosshairSpreadModel();

        assertEquals(4.0, model.spread(false, false, 0), 0.000001);
        assertEquals(5.5, model.spread(true, false, 0), 0.000001);
        assertEquals(4.75, model.spread(true, true, 0), 0.000001);
        assertEquals(4.0, model.spread(false, true, -5), 0.000001);
        assertEquals(5.5, model.spread(false, false, 5), 0.000001);
        assertEquals(7.0, model.spread(false, false, 10), 0.000001);
        assertEquals(7.0, model.spread(false, false, 20), 0.000001);
    }

    @Test
    void settersClampValuesAndCalculatedSpreadUsesMaximum() {
        CrosshairSpreadModel model = new CrosshairSpreadModel();
        model.setBase(-2.0);
        model.setMoveFactor(50.0);
        model.setAttackPenalty(50.0);
        model.setMax(3.0);

        assertEquals(3.0, model.spread(true, false, 10), 0.000001);

        model.setMax(-1.0);
        model.setBase(20.0);
        model.setMoveFactor(-1.0);
        model.setAttackPenalty(-1.0);
        assertEquals(1.0, model.spread(false, false, 0), 0.000001);
    }

    @Test
    void eachSpreadSettingClampsAtItsOwnBounds() {
        CrosshairSpreadModel model = new CrosshairSpreadModel();

        model.setBase(-1.0);
        assertEquals(0.0, model.spread(false, false, 0), 0.000001);
        model.setBase(21.0);
        assertEquals(20.0, model.spread(false, false, 0), 0.000001);

        model.setBase(4.0);
        model.setMoveFactor(-1.0);
        assertEquals(4.0, model.spread(true, false, 0), 0.000001);
        model.setMoveFactor(11.0);
        assertEquals(14.0, model.spread(true, false, 0), 0.000001);

        model.setAttackPenalty(-1.0);
        assertEquals(4.0, model.spread(false, false, 10), 0.000001);
        model.setAttackPenalty(21.0);
        assertEquals(24.0, model.spread(false, false, 10), 0.000001);

        model.setBase(20.0);
        model.setMoveFactor(10.0);
        model.setAttackPenalty(20.0);
        model.setMax(0.0);
        assertEquals(1.0, model.spread(true, false, 10), 0.000001);
    }

    @Test
    void lineOffsetsAreReturnedInAscendingEndpointOrder() {
        assertArrayEquals(new double[] { -8.0, -2.0, 2.0, 8.0 },
                CrosshairSpreadModel.lineOffsets(8.0), 0.000001);
        assertArrayEquals(new double[] { 0.0, 0.0, 0.0, 0.0 },
                CrosshairSpreadModel.lineOffsets(0.0), 0.000001);
    }
}
