package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RadarModelTest {
    @Test
    void mapsForwardRightAndYawRotatedTargets() {
        RadarModel.Blip forward = RadarModel.blip("front", 0.0, 64.0, 0.0, 0.0F,
                0.0, 70.0, 10.0, 20.0, false);
        assertEquals(10.0, forward.distance, 1e-9);
        assertEquals(0.0, forward.angleDeg, 1e-9);
        assertEquals(0.5, forward.normalizedDistance, 1e-9);

        RadarModel.Blip right = RadarModel.blip("right", 0.0, 0.0, 0.0, 0.0F,
                10.0, 0.0, 0.0, 20.0, true);
        assertEquals(90.0, right.angleDeg, 1e-9);
        assertEquals(10.0, right.distance, 1e-9);

        RadarModel.Blip yawRotated = RadarModel.blip("rotated", 0.0, 0.0, 0.0, 90.0F,
                10.0, 0.0, 0.0, 20.0, false);
        assertEquals(0.0, yawRotated.angleDeg, 1e-9);
    }

    @Test
    void normalizesAnglesAndRejectsInvalidRanges() {
        RadarModel.Blip south = RadarModel.blip("south", 0.0, 0.0, 0.0, 0.0F,
                0.0, 0.0, -2.0, 5.0, false);
        assertEquals(180.0, south.angleDeg, 1e-9);

        assertNull(RadarModel.blip("far", 0.0, 0.0, 0.0, 0.0F,
                0.0, 0.0, 6.0, 5.0, false));
        assertNull(RadarModel.blip("zero", 0.0, 0.0, 0.0, 0.0F,
                0.0, 0.0, 0.0, 0.0, false));
        assertNull(RadarModel.blip("negative", 0.0, 0.0, 0.0, 0.0F,
                0.0, 0.0, 0.0, -1.0, false));
        assertNull(RadarModel.blip("unknown", Double.NaN, 0.0, 0.0, 0.0F,
                0.0, 0.0, 0.0, 5.0, false));
    }

    @Test
    void mapsBlipToRadarCircleAndHandlesNullOrNegativeRadius() {
        RadarModel.Blip blip = RadarModel.blip("front", 0.0, 0.0, 0.0, 0.0F,
                0.0, 0.0, 5.0, 10.0, false);
        float[] position = RadarModel.blipPosition(blip, 100.0F, 80.0F, 40.0F);
        assertEquals(100.0F, position[0], 1e-5F);
        assertEquals(60.0F, position[1], 1e-5F);

        float[] center = RadarModel.blipPosition(blip, 100.0F, 80.0F, -40.0F);
        assertEquals(100.0F, center[0], 1e-5F);
        assertEquals(80.0F, center[1], 1e-5F);
        assertNull(RadarModel.blipPosition(null, 0.0F, 0.0F, 1.0F));
    }
}
