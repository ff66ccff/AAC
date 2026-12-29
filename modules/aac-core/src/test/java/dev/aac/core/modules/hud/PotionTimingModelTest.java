package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PotionTimingModelTest {
    @Test
    void addsEffectsAndRefreshesOnlyToALaterExpiration() {
        PotionTimingModel model = new PotionTimingModel();
        model.add("Speed", 1, 1_000L, 20);

        assertEquals(20, model.remainingTicks("Speed", 1, 1_000L));
        assertEquals(20, model.remainingTicks("Speed", 1, 1_001L));

        model.add("Speed", 1, 1_200L, 4);
        assertEquals(16, model.remainingTicks("Speed", 1, 1_200L));
        model.add("Speed", 1, 1_200L, 20);
        assertEquals(20, model.remainingTicks("Speed", 1, 1_200L));
        assertEquals(1, model.size());
    }

    @Test
    void expiresAtTheBoundaryAndIgnoresEmptyOrInvalidEffects() {
        PotionTimingModel model = new PotionTimingModel();
        model.add("Jump", 0, 100L, 2);
        assertEquals(1, model.remainingTicks("Jump", 0, 150L));
        assertEquals(0, model.remainingTicks("Jump", 0, 200L));
        assertEquals(0, model.size());

        model.add("", 0, 0L, 20);
        model.add(null, 0, 0L, 20);
        model.add("Jump", 0, 0L, 0);
        assertEquals(0, model.size());
    }

    @Test
    void keepsAtMostSixteenEffects() {
        PotionTimingModel model = new PotionTimingModel();
        for (int i = 0; i < 17; i++) {
            model.add("Effect" + i, 0, 0L, 100);
        }

        assertEquals(16, model.size());
        assertEquals(0, model.remainingTicks("Effect0", 0, 0L));
        assertEquals(100, model.remainingTicks("Effect16", 0, 0L));
    }

    @Test
    void formatsDurationsWithTwoDigitSeconds() {
        PotionTimingModel model = new PotionTimingModel();

        assertEquals("0:00", model.formatDuration(-1L));
        assertEquals("0:00", model.formatDuration(0L));
        assertEquals("0:01", model.formatDuration(1_999L));
        assertEquals("1:00", model.formatDuration(60_000L));
        assertEquals("12:34", model.formatDuration(754_000L));
    }

    @Test
    void sortsLinesAndOptionallyIncludesRemainingDuration() {
        PotionTimingModel model = new PotionTimingModel();
        model.add("Zeta", 2, 1_000L, 40);
        model.add("Alpha", 1, 1_000L, 20);
        model.add("Alpha", 0, 1_000L, 40);
        model.add("Expired", 3, 1_000L, 1);

        assertEquals(Arrays.asList("Alpha 0", "Alpha 1", "Zeta 2"), model.lines(1_050L, false));
        assertEquals(Arrays.asList("Alpha 0 0:01", "Alpha 1 0:00", "Zeta 2 0:01"),
                model.lines(1_050L, true));
        assertEquals(3, model.size());
    }

    @Test
    void removesByNameAndClearResetsTheModel() {
        PotionTimingModel model = new PotionTimingModel();
        model.add("Speed", 0, 0L, 20);
        model.add("Speed", 1, 0L, 20);
        model.add("Jump", 0, 0L, 20);

        assertTrue(model.remove("Speed"));
        assertFalse(model.remove("Speed"));
        assertEquals(1, model.size());
        model.clear();
        assertEquals(0, model.size());
        List<String> lines = model.lines(0L, true);
        assertTrue(lines.isEmpty());
    }
}
