package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AutoBlockPulseStateTest {
    @Test
    void schedulesSpacedInteractPulsesAndResets() {
        AutoBlockPulseState state = new AutoBlockPulseState(3, 2);
        state.arm(10L, true);
        assertTrue(state.active());
        assertEquals(3, state.remainingForTests());
        assertFalse(state.due(11L));
        assertTrue(state.due(12L));
        state.consume(12L);
        assertEquals(2, state.remainingForTests());
        assertFalse(state.due(13L));
        assertTrue(state.due(14L));
        state.consume(14L);
        state.consume(16L);
        assertFalse(state.active());
        assertFalse(state.due(20L));
        state.arm(21L, true);
        state.arm(22L, false);
        assertFalse(state.active());
        assertEquals(0, state.remainingForTests());
    }
}
