package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests duel names, health values, and HUD line selection. */
class DuelInfoModelTest {
    @Test
    void startsWithoutDuelAndUsesDefaultHealthAfterBegin() {
        DuelInfoModel model = new DuelInfoModel();

        assertEquals(Collections.singletonList("No duel"), model.lines());

        model.begin("Alex", "Rival");

        assertEquals(Arrays.asList("Duel: Alex vs Rival", "You: 20.0", "Enemy: 20.0"), model.lines());
    }

    @Test
    void blankNamesFallBackToDefaults() {
        DuelInfoModel model = new DuelInfoModel();

        model.begin("  ", null);

        assertEquals(Arrays.asList("Duel: You vs Enemy", "You: 20.0", "Enemy: 20.0"), model.lines());
    }

    @Test
    void healthValuesAreClampedToZeroThroughTwenty() {
        DuelInfoModel model = new DuelInfoModel();
        model.begin("Alex", "Rival");
        model.setHealth(-4.0D, 27.5D);

        assertEquals(Arrays.asList("Duel: Alex vs Rival", "You: 0.0", "Enemy: 20.0"), model.lines());
    }

    @Test
    void nonFiniteHealthValuesStayWithinDisplayRange() {
        DuelInfoModel model = new DuelInfoModel();
        model.begin("Alex", "Rival");
        model.setHealth(Double.NaN, Double.POSITIVE_INFINITY);

        assertEquals(Arrays.asList("Duel: Alex vs Rival", "You: 0.0", "Enemy: 20.0"), model.lines());

        model.setHealth(Double.NEGATIVE_INFINITY, 10.0D);

        assertEquals(Arrays.asList("Duel: Alex vs Rival", "You: 0.0", "Enemy: 10.0"), model.lines());
    }

    @Test
    void healthLinesCanBeHidden() {
        DuelInfoModel model = new DuelInfoModel();
        model.begin("Alex", "Rival");
        model.setHealth(12.5D, 3.0D);
        model.setShowHealth(false);

        assertEquals(Collections.singletonList("Duel: Alex vs Rival"), model.lines());
    }
}
