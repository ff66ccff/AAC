package dev.aac.core.modules.combat;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class TargetSwitchModelTest {
    @Test
    void retainsCurrentTargetDuringStickyWindow() {
        TargetSwitchModel model = new TargetSwitchModel();
        List<String> ids = Arrays.asList("current", "chosen");
        List<Double> distances = Arrays.asList(Double.valueOf(5.0), Double.valueOf(3.0));

        assertEquals("chosen", model.select("current", 5.0, ids, distances, 10L));
        assertEquals("chosen", model.select("chosen", 5.0,
                Arrays.asList("chosen", "other"),
                Arrays.asList(Double.valueOf(5.0), Double.valueOf(4.5)), 17L));
        assertEquals("other", model.select("chosen", 5.0,
                Arrays.asList("chosen", "other"),
                Arrays.asList(Double.valueOf(5.0), Double.valueOf(4.5)), 18L));
    }

    @Test
    void switchesWhenDistanceAdvantageReachesMargin() {
        TargetSwitchModel model = new TargetSwitchModel();
        model.setStickyTicks(0);

        assertEquals("nearer", model.select("current", 5.0,
                Arrays.asList("current", "nearer"),
                Arrays.asList(Double.valueOf(5.0), Double.valueOf(4.0)), 3L));
    }

    @Test
    void choosesFirstCandidateWhenDistancesTie() {
        TargetSwitchModel model = new TargetSwitchModel();

        assertEquals("first", model.select(null, 0.0,
                Arrays.asList("first", "second"),
                Arrays.asList(Double.valueOf(2.0), Double.valueOf(2.0)), 1L));
    }

    @Test
    void initialSelectionAndMissingCurrentSetSwitchTime() {
        TargetSwitchModel model = new TargetSwitchModel();
        List<String> ids = Arrays.asList("far", "best");
        List<Double> distances = Arrays.asList(Double.valueOf(4.0), Double.valueOf(2.0));

        assertEquals("best", model.select(null, 0.0, ids, distances, 20L));
        assertEquals("best", model.select("gone", 0.0, ids, distances, 21L));
        assertEquals("best", model.select("far", 4.0, ids, distances, 22L));
    }

    @Test
    void returnsCurrentIdForMalformedOrUnusableCandidates() {
        TargetSwitchModel model = new TargetSwitchModel();

        assertEquals("current", model.select("current", 1.0,
                Collections.<String>emptyList(), Collections.<Double>emptyList(), 0L));
        assertEquals("current", model.select("current", 1.0,
                Collections.singletonList("other"), Collections.<Double>emptyList(), 0L));
        assertEquals("current", model.select("current", 1.0,
                Arrays.asList(null, " "), Arrays.asList(Double.valueOf(1.0), null), 0L));
        assertNull(model.select(null, 1.0, Collections.<String>emptyList(),
                Collections.<Double>emptyList(), 0L));
    }

    @Test
    void ignoresNonFiniteAndNegativeDistances() {
        TargetSwitchModel model = new TargetSwitchModel();

        assertEquals("valid", model.select(null, 0.0,
                Arrays.asList("nan", "infinite", "negative", "valid"),
                Arrays.asList(Double.NaN, Double.POSITIVE_INFINITY, -1.0, 2.0), 1L));
        assertEquals("current", model.select("current", 1.0,
                Arrays.asList("nan", "infinite", "negative"),
                Arrays.asList(Double.NaN, Double.NEGATIVE_INFINITY, -1.0), 2L));
    }

    @Test
    void resetClearsStickyWindow() {
        TargetSwitchModel model = new TargetSwitchModel();
        assertEquals("chosen", model.select("current", 5.0,
                Arrays.asList("current", "chosen"),
                Arrays.asList(Double.valueOf(5.0), Double.valueOf(3.0)), 10L));

        model.reset();

        assertEquals("other", model.select("chosen", 5.0,
                Arrays.asList("chosen", "other"),
                Arrays.asList(Double.valueOf(5.0), Double.valueOf(4.5)), 11L));
    }

    @Test
    void clampsStickyTicksAndSwitchMargin() {
        TargetSwitchModel model = new TargetSwitchModel();
        model.setStickyTicks(-5);
        assertEquals("nearer", model.select("current", 5.0,
                Arrays.asList("current", "nearer"),
                Arrays.asList(Double.valueOf(5.0), Double.valueOf(4.5)), 1L));

        model.setStickyTicks(500);
        model.setSwitchMargin(11.0);
        assertEquals("current", model.select("current", 5.0,
                Arrays.asList("current", "nearer"),
                Arrays.asList(Double.valueOf(5.0), Double.valueOf(0.0)), 2L));
    }
}
