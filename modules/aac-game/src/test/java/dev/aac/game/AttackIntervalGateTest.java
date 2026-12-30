package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.human.Rng;
import org.junit.jupiter.api.Test;

class AttackIntervalGateTest {
    @Test
    void enforcesBaseDelayAndOccasionalJitterTick() {
        AttackIntervalGate gate = new AttackIntervalGate(new Rng(7L), 1.0);
        assertTrue(gate.ready(0L));
        gate.accept(0L, 2);
        assertFalse(gate.ready(1L));
        assertFalse(gate.ready(2L));
        assertTrue(gate.ready(3L));
        gate.accept(3L, 0);
        assertTrue(gate.ready(3L));
        gate.reset();
        assertTrue(gate.ready(0L));
    }

    @Test
    void zeroJitterStaysExact() {
        AttackIntervalGate gate = new AttackIntervalGate(new Rng(9L), 0.0);
        gate.accept(5L, 4);
        assertFalse(gate.ready(8L));
        assertTrue(gate.ready(9L));
    }
}
