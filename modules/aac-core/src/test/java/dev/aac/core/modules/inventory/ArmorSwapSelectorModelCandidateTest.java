package dev.aac.core.modules.inventory;

import dev.aac.core.modules.inventory.ArmorSwapSelectorModel.Candidate;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArmorSwapSelectorModelCandidateTest {
    @Test
    void normalizesMissingTypeAndNegativeStatsBeforeScoring() {
        Candidate candidate = new Candidate(7, null, -2.5, -4, -1);

        assertEquals(7, candidate.slotIndex);
        assertEquals("", candidate.slotType);
        assertEquals(0.0, candidate.protection);
        assertEquals(0, candidate.durability);
        assertEquals(0, candidate.maxDurability);
        assertEquals(1.0, ArmorSwapSelectorModel.score(candidate));
        assertEquals(0.0, ArmorSwapSelectorModel.score(null));
    }

    @Test
    void fractionalPercentIsRoundedDownForBothScoreAndEligibility() {
        Candidate boots = new Candidate(4, "boots", 2.0, 2, 3);

        assertEquals(2.66, ArmorSwapSelectorModel.score(boots), 1e-12);
        assertEquals(4, ArmorSwapSelectorModel.select(
                Collections.singletonList(boots), "boots", 66, -1));
        assertEquals(-1, ArmorSwapSelectorModel.select(
                Collections.singletonList(boots), "boots", 67, 4));
    }

    @Test
    void nearMaximumDurabilityDoesNotOverflowOrCountAsFull() {
        int max = Integer.MAX_VALUE;
        Candidate worn = new Candidate(2, "helmet", 8.0, max - 1, max);
        Candidate full = new Candidate(6, "helmet", 1.0, max, max);

        assertEquals(8.99, ArmorSwapSelectorModel.score(worn), 1e-12);
        assertEquals(6, ArmorSwapSelectorModel.select(
                Arrays.asList(worn, null, full), "helmet", 100, 2));
    }
}
