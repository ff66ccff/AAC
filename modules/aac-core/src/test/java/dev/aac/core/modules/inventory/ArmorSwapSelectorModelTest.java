package dev.aac.core.modules.inventory;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests armor candidate filtering and deterministic slot selection. */
class ArmorSwapSelectorModelTest {
    @Test
    void filtersByTypeAndMinimumDurability() {
        assertEquals(4, ArmorSwapSelectorModel.select(Arrays.asList(
                candidate(1, "helmet", 20.0D, 79, 100),
                candidate(2, "chestplate", 30.0D, 100, 100),
                candidate(4, "HELMET", 10.0D, 80, 100),
                candidate(5, "helmet", 50.0D, 79, 100)), "helmet", 80, -1));
    }

    @Test
    void keepsCurrentSlotWhenItIsEligible() {
        assertEquals(3, ArmorSwapSelectorModel.select(Arrays.asList(
                candidate(3, "boots", 1.0D, 100, 100),
                candidate(7, "boots", 99.0D, 100, 100)), "boots", 0, 3));
    }

    @Test
    void sortsByProtectionThenDurabilityThenSlotIndex() {
        assertEquals(2, ArmorSwapSelectorModel.select(Arrays.asList(
                candidate(8, "legs", 5.0D, 90, 100),
                candidate(6, "legs", 7.0D, 80, 100),
                candidate(4, "legs", 7.0D, 90, 100),
                candidate(2, "legs", 7.0D, 90, 100)), "legs", 0, -1));
    }

    @Test
    void handlesNullAndEmptyInputsAndCandidateNormalization() {
        assertEquals(-1, ArmorSwapSelectorModel.select(null, "helmet", 0, -1));
        assertEquals(-1, ArmorSwapSelectorModel.select(Collections.<ArmorSwapSelectorModel.Candidate>emptyList(),
                "helmet", 0, -1));
        assertEquals(-1, ArmorSwapSelectorModel.select(Collections.singletonList(
                candidate(1, "", 1.0D, -1, 0)), null, 0, -1));
        assertEquals(1, ArmorSwapSelectorModel.select(Collections.singletonList(
                candidate(1, null, -2.0D, -1, -1)), "", 100, -1));
        assertEquals(1.0D, ArmorSwapSelectorModel.score(candidate(2, "helmet", -1.0D, 20, 0)));
    }

    @Test
    void clampsMinimumDurabilityAndScoresProtectionWithDurabilityRatio() {
        assertEquals(1, ArmorSwapSelectorModel.select(Arrays.asList(
                candidate(1, "helmet", 2.0D, 20, 100),
                candidate(2, "helmet", 1.0D, 100, 100)), "helmet", -10, -1));
        assertEquals(-1, ArmorSwapSelectorModel.select(Collections.singletonList(
                candidate(1, "helmet", 2.0D, 20, 100)), "helmet", 101, -1));
        assertEquals(3.75D, ArmorSwapSelectorModel.score(candidate(3, "helmet", 3.0D, 75, 100)));
    }

    private static ArmorSwapSelectorModel.Candidate candidate(int slotIndex, String slotType,
                                                               double protection, int durability,
                                                               int maxDurability) {
        return new ArmorSwapSelectorModel.Candidate(slotIndex, slotType, protection, durability,
                maxDurability);
    }
}
