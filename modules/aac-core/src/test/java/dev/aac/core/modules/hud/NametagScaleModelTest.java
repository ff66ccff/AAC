package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests distance-based name tag scale and opacity calculations. */
class NametagScaleModelTest {
    @Test
    void scaleUsesDefaultBoundsAndLinearInterpolation() {
        NametagScaleModel model = new NametagScaleModel();

        assertEquals(1.5f, model.scale(0.0), 0.0001f);
        assertEquals(1.5f, model.scale(4.0), 0.0001f);
        assertEquals(1.0f, model.scale(18.0), 0.0001f);
        assertEquals(0.5f, model.scale(32.0), 0.0001f);
        assertEquals(0.5f, model.scale(100.0), 0.0001f);
    }

    @Test
    void scaleClampsAndSwapsRangeValues() {
        NametagScaleModel model = new NametagScaleModel();
        model.setRange(8.0, -2.0);

        assertEquals(4.0f, model.scale(4.0), 0.0001f);
        assertEquals(0.1f, model.scale(32.0), 0.0001f);

        model.setRange(-10.0, 10.0);
        assertEquals(4.0f, model.scale(4.0), 0.0001f);
        assertEquals(0.1f, model.scale(32.0), 0.0001f);
    }

    @Test
    void scaleClampsAndSwapsDistanceValues() {
        NametagScaleModel model = new NametagScaleModel();
        model.setRange(1.0, 2.0);
        model.setDistances(20.0, 2.0);

        assertEquals(2.0f, model.scale(2.0), 0.0001f);
        assertEquals(1.5f, model.scale(11.0), 0.0001f);
        assertEquals(1.0f, model.scale(20.0), 0.0001f);

        model.setDistances(-5.0, 200.0);
        assertEquals(2.0f, model.scale(0.5), 0.0001f);
        assertEquals(1.0f, model.scale(128.0), 0.0001f);
    }

    @Test
    void scaleTreatsNegativeAndNanDistanceAsZero() {
        NametagScaleModel model = new NametagScaleModel();

        assertEquals(1.5f, model.scale(-1.0), 0.0001f);
        assertEquals(1.5f, model.scale(Double.NaN), 0.0001f);
    }

    @Test
    void alphaHasFullAndZeroOpacityAtFadeBounds() {
        NametagScaleModel model = new NametagScaleModel();

        assertEquals(255, model.alpha(4.0, 8, 20));
        assertEquals(255, model.alpha(8.0, 8, 20));
        assertEquals(128, model.alpha(14.0, 8, 20));
        assertEquals(0, model.alpha(20.0, 8, 20));
        assertEquals(0, model.alpha(24.0, 8, 20));
    }

    @Test
    void alphaClampsNegativeAndNanDistanceToZero() {
        NametagScaleModel model = new NametagScaleModel();

        assertEquals(255, model.alpha(-4.0, 8, 20));
        assertEquals(255, model.alpha(Double.NaN, 8, 20));
    }

    @Test
    void alphaHandlesInvalidFadeIntervals() {
        NametagScaleModel model = new NametagScaleModel();

        assertEquals(255, model.alpha(8.0, 8, 8));
        assertEquals(0, model.alpha(9.0, 8, 8));
        assertEquals(255, model.alpha(7.0, 8, 4));
        assertEquals(0, model.alpha(9.0, 8, 4));
    }

    @Test
    void alphaHandlesFadeIntervalSpanningIntegerRange() {
        NametagScaleModel model = new NametagScaleModel();

        assertEquals(127, model.alpha(0.0, Integer.MIN_VALUE, Integer.MAX_VALUE));
        assertEquals(0, model.alpha(Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE));
    }
}
