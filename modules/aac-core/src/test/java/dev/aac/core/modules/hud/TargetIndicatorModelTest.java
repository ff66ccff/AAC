package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TargetIndicatorModelTest {
    @Test
    void buildsLinesForEveryDisplaySwitchCombination() {
        TargetIndicatorModel model = new TargetIndicatorModel();
        TargetIndicatorModel.Indicator all = model.build("Steve", 16.54, 12.34, 45.6);
        assertEquals("Steve 16.5hp 12.3m [46\u00B0]", all.line);

        model.setShowHealth(false);
        assertEquals("Steve 12.3m [46\u00B0]", model.build("Steve", 16.54, 12.34, 45.6).line);
        model.setShowDistance(false);
        assertEquals("Steve [46\u00B0]", model.build("Steve", 16.54, 12.34, 45.6).line);
        model.setShowDirection(false);
        assertEquals("Steve", model.build("Steve", 16.54, 12.34, 45.6).line);
        assertFalse(model.showHealth());
        assertFalse(model.showDistance());
        assertFalse(model.showDirection());
    }

    @Test
    void clampsScaleAndExposesDisplaySettings() {
        TargetIndicatorModel model = new TargetIndicatorModel();
        assertTrue(model.showHealth());
        assertTrue(model.showDistance());
        assertTrue(model.showDirection());
        assertEquals(1.0, model.scale(), 0.0);

        model.setScale(3.0);
        assertEquals(2.0, model.scale(), 0.0);
        model.setScale(0.1);
        assertEquals(0.5, model.scale(), 0.0);
        model.setScale(Double.NaN);
        assertEquals(1.0, model.scale(), 0.0);
    }

    @Test
    void usesUnknownForBlankNamesAndFormatsNumericFields() {
        TargetIndicatorModel.Indicator indicator = new TargetIndicatorModel()
                .build("  ", 20.0, 7.25, 0.0);

        assertEquals("Unknown", indicator.name);
        assertEquals(20.0, indicator.health, 0.0);
        assertEquals(7.25, indicator.distance, 0.0);
        assertEquals("Unknown 20.0hp 7.3m [0\u00B0]", indicator.line);
    }

    @Test
    void normalizesAnglesToNegativeOneEightyExclusiveAndPositiveOneEightyInclusive() {
        TargetIndicatorModel model = new TargetIndicatorModel();
        assertEquals(180.0, model.build("A", 1.0, 1.0, -180.0).angleDeg, 0.0);
        assertEquals(180.0, model.build("A", 1.0, 1.0, 540.0).angleDeg, 0.0);
        assertEquals(-179.0, model.build("A", 1.0, 1.0, 181.0).angleDeg, 0.0);
        assertEquals(-180.0 + 360.0, model.build("A", 1.0, 1.0, -540.0).angleDeg, 0.0);
        assertEquals("A 1.0hp 1.0m [-179\u00B0]", model.build("A", 1.0, 1.0, 181.0).line);
    }
}
