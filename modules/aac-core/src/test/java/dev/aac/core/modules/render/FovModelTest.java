package dev.aac.core.modules.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests field of view resolution and viewport conversion. */
final class FovModelTest {
    @Test
    void defaultsToBaseFov() {
        FovModel model = new FovModel();

        assertEquals(70.0f, model.resolve(false, false, 0.0f), 0.0001f);
    }

    @Test
    void appliesSprintAndSneakBonuses() {
        FovModel model = new FovModel();

        assertEquals(80.0f, model.resolve(true, false, 0.0f), 0.0001f);
        assertEquals(65.0f, model.resolve(false, true, 0.0f), 0.0001f);
        assertEquals(75.0f, model.resolve(true, true, 0.0f), 0.0001f);
    }

    @Test
    void clampsConfiguredFovValues() {
        FovModel model = new FovModel();

        model.setBaseFov(200.0f);
        assertEquals(110.0f, model.resolve(false, false, 0.0f), 0.0001f);
        model.setBaseFov(1.0f);
        assertEquals(30.0f, model.resolve(false, false, 0.0f), 0.0001f);
        model.setSprintBonus(100.0f);
        model.setBaseFov(110.0f);
        assertEquals(130.0f, model.resolve(true, false, 0.0f), 0.0001f);
        assertEquals(30.0f, model.normalizeFovSetting(-5.0f), 0.0001f);
        assertEquals(110.0f, model.normalizeFovSetting(150.0f), 0.0001f);
    }

    @Test
    void speedPercentIsClampedAndDefaultFactorHasNoEffect() {
        FovModel model = new FovModel();

        assertEquals(70.0f, model.resolve(false, false, 1.0f), 0.0001f);
        assertEquals(70.0f, model.resolve(false, false, 2.0f), 0.0001f);
        assertEquals(70.0f, model.resolve(false, false, -1.0f), 0.0001f);
    }

    @Test
    void horizontalFovExceedsVerticalAtSixteenByNine() {
        FovModel model = new FovModel();

        assertTrue(model.horizontalFovDegrees(70.0f, 16.0 / 9.0) > 70.0);
    }

    @Test
    void invalidHorizontalInputsReturnOriginalVerticalFov() {
        FovModel model = new FovModel();

        assertEquals(145.0, model.horizontalFovDegrees(145.0f, Double.NaN), 0.0001);
    }
}
