package dev.aac.core.modules.hud;

import dev.aac.core.modules.hud.PotionTimingModel.Effect;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PotionTimingModelEffectTest {
    @Test
    void effectStoresTheAbsoluteExpirationWithoutRoundingToTicks() {
        Effect effect = new Effect("Speed", 2, 1_234_567_890_123L);

        assertEquals("Speed", effect.name);
        assertEquals(2, effect.amplifier);
        assertEquals(1_234_567_890_123L, effect.expiresAtMillis);
    }

    @Test
    void expirationSaturatesAtTheLastRepresentableMillisecond() {
        PotionTimingModel model = new PotionTimingModel();
        long start = Long.MAX_VALUE - 51L;

        model.add("Speed", 2, start, 3);

        assertEquals(2, model.remainingTicks("Speed", 2, start));
        assertEquals(1, model.remainingTicks("Speed", 2, Long.MAX_VALUE - 1));
        assertTrue(model.lines(Long.MAX_VALUE, true).isEmpty());
        assertEquals(0, model.size());
    }

    @Test
    void nonPositiveDurationCancelsOnlyTheMatchingAmplifier() {
        PotionTimingModel model = new PotionTimingModel();
        model.add("Speed", 0, 0L, 40);
        model.add("Speed", 1, 0L, 60);

        model.add("Speed", 0, 500L, 0);
        assertEquals(Collections.singletonList("Speed 1 0:02"), model.lines(500L, true));
        model.add("Speed", 1, 500L, -1);
        assertEquals(0, model.size());
    }

    @Test
    void missingNamesCannotRemoveAnActiveEffect() {
        PotionTimingModel model = new PotionTimingModel();
        model.add("Jump", 0, 0L, 20);

        assertFalse(model.remove(null));
        assertFalse(model.remove(""));
        assertEquals(0, model.remainingTicks(null, 0, 0L));
        assertEquals(0, model.remainingTicks("", 0, 0L));
        assertEquals(20, model.remainingTicks("Jump", 0, 0L));
    }

    @Test
    void remainingTicksCapsAtTheIntegerLimitWhenClockMovesBack() {
        PotionTimingModel model = new PotionTimingModel();
        model.add("Jump", 0, 100L, Integer.MAX_VALUE);

        assertEquals(Integer.MAX_VALUE, model.remainingTicks("Jump", 0, 50L));
        assertEquals(Integer.MAX_VALUE - 1, model.remainingTicks("Jump", 0, 150L));
    }
}
