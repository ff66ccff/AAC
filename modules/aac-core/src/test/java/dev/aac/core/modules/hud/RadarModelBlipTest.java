package dev.aac.core.modules.hud;

import dev.aac.core.modules.hud.RadarModel.Blip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RadarModelBlipTest {
    @Test
    void playerExactlyAtHorizontalRangeAppearsOnTheRim() {
        Blip blip = RadarModel.blip("Alex", -2, 64, 8, 0, 1, 200, 12, 5, true);

        assertNotNull(blip);
        assertEquals("Alex", blip.name);
        assertTrue(blip.player);
        assertEquals(5.0, blip.distance);
        assertEquals(1.0, blip.normalizedDistance);
        assertArrayEquals(new float[] {16, 12}, RadarModel.blipPosition(blip, 10, 20, 10), 1e-5F);
        assertNull(RadarModel.blip("Alex", -2, 64, 8, 0, 1, 200, 12, Math.nextDown(5.0), true));
    }

    @Test
    void unnamedObjectDirectlyAboveThePlayerStaysAtCenter() {
        Blip blip = RadarModel.blip(null, 5, 10, -8, 70, 5, 80, -8, 1, false);

        assertNotNull(blip);
        assertNull(blip.name);
        assertFalse(blip.player);
        assertEquals(0.0, blip.distance);
        assertArrayEquals(new float[] {4, 9}, RadarModel.blipPosition(blip, 4, 9, 30));
    }

    @Test
    void wrapsMultipleTurnsAndMapsNegativeHalfTurnToPositiveHalfTurn() {
        Blip behind = RadarModel.blip("a", 0, 0, 0, 540, 0, 0, 1, 2, false);
        Blip left = RadarModel.blip("b", 0, 0, 0, -630, 0, 0, 1, 2, false);

        assertEquals(180.0, behind.angleDeg);
        assertEquals(-90.0, left.angleDeg);
        assertArrayEquals(new float[] {5, 10}, RadarModel.blipPosition(left, 10, 10, 10), 1e-5F);
    }

    @Test
    void nonFiniteInputsRejectBlipsButInvalidRadiusOnlyCollapsesPosition() {
        assertNull(RadarModel.blip("a", 0, 0, 0, Float.NaN, 1, 0, 0, 2, false));
        assertNull(RadarModel.blip("a", 0, 0, 0, 0, 1, 0, 0, Double.POSITIVE_INFINITY, false));
        assertNull(RadarModel.blip("a", 0, 0, 0, 0, 1, Double.NaN, 0, 2, false));

        Blip blip = RadarModel.blip("a", 0, 0, 0, 0, 1, 0, 0, 2, false);
        assertArrayEquals(new float[] {4, 9}, RadarModel.blipPosition(blip, 4, 9, Float.NaN));
    }
}
