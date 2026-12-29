package dev.aac.core.modules.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class JumpResetTimingModelTest {
    private final JumpResetTimingModel model = new JumpResetTimingModel();
    private final Rng rng = new Rng(42L);

    @Test
    void defaultDelayAllowsJumpAtExactlyOneHundredMilliseconds() {
        assertFalse(model.shouldJump(500L, 599L, 5, rng));
        assertTrue(model.shouldJump(500L, 600L, 5, rng));
        assertTrue(model.shouldJump(500L, 601L, 5, rng));
    }

    @Test
    void rejectsReversedTimeEvenWithZeroDelay() {
        model.setDelayMs(0);
        assertFalse(model.shouldJump(500L, 499L, 5, rng));
        assertFalse(model.shouldJump(Long.MAX_VALUE, Long.MIN_VALUE, 5, rng));
        assertTrue(model.shouldJump(500L, 500L, 5, rng));
    }

    @Test
    void clampsDelayAtBothEnds() {
        model.setDelayMs(-1);
        assertTrue(model.shouldJump(500L, 500L, 5, rng));

        model.setDelayMs(1001);
        assertFalse(model.shouldJump(500L, 1499L, 5, rng));
        assertTrue(model.shouldJump(500L, 1500L, 5, rng));
    }

    @Test
    void sortsReversedHurtBoundsAndIncludesBothEndpoints() {
        model.setHurtRange(8, 3);
        assertFalse(model.shouldJump(0L, 100L, 2, rng));
        assertTrue(model.shouldJump(0L, 100L, 3, rng));
        assertTrue(model.shouldJump(0L, 100L, 8, rng));
        assertFalse(model.shouldJump(0L, 100L, 9, rng));
    }

    @Test
    void clampsBothHurtBoundsEvenWhenTheyFallOnTheSameSide() {
        model.setHurtRange(-5, -1);
        assertFalse(model.shouldJump(0L, 100L, -1, rng));
        assertTrue(model.shouldJump(0L, 100L, 0, rng));
        assertFalse(model.shouldJump(0L, 100L, 1, rng));

        model.setHurtRange(11, 15);
        assertFalse(model.shouldJump(0L, 100L, 9, rng));
        assertTrue(model.shouldJump(0L, 100L, 10, rng));
        assertFalse(model.shouldJump(0L, 100L, 11, rng));
    }

    @Test
    void respectsChanceEndpointsAndClampsOutOfRangePercentages() {
        model.setChance(0.0);
        assertFalse(model.shouldJump(0L, 100L, 5, rng));
        model.setChance(100.0);
        assertTrue(model.shouldJump(0L, 100L, 5, rng));
        model.setChance(-1.0);
        assertFalse(model.shouldJump(0L, 100L, 5, rng));
        model.setChance(101.0);
        assertTrue(model.shouldJump(0L, 100L, 5, rng));
    }

    @Test
    void rollsFractionalPercentagesOnlyAfterTimingChecksPass() {
        model.setChance(37.5);
        Rng expected = new Rng(42L);
        assertFalse(model.shouldJump(0L, 99L, 5, rng));
        assertFalse(model.shouldJump(0L, 100L, 11, rng));

        for (int i = 0; i < 16; i++) {
            assertEquals(expected.chance(0.375), model.shouldJump(0L, 100L, 5, rng));
        }
    }

    @Test
    void nullRngBypassesOnlyTheChanceCheck() {
        model.setChance(0.0);
        assertFalse(model.shouldJump(0L, 99L, 5, null));
        assertFalse(model.shouldJump(0L, 100L, -1, null));
        assertTrue(model.shouldJump(0L, 100L, 5, null));
        assertFalse(model.shouldJump(0L, 100L, 5, rng));
    }

    @Test
    void resetRestoresAllDefaults() {
        model.setDelayMs(0);
        model.setHurtRange(4, 6);
        model.setChance(0.0);
        model.reset();

        assertFalse(model.shouldJump(0L, 99L, 5, rng));
        assertTrue(model.shouldJump(0L, 100L, 0, rng));
        assertTrue(model.shouldJump(0L, 100L, 10, rng));
    }
}
