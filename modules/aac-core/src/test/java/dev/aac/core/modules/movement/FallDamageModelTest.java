package dev.aac.core.modules.movement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FallDamageModelTest {
    @Test
    void calculatesFallDamageAtThresholds() {
        assertEquals(0, FallDamageModel.damageForFall(3.0));
        assertEquals(1, FallDamageModel.damageForFall(3.1));
        assertEquals(1, FallDamageModel.damageForFall(4.0));
        assertEquals(3, FallDamageModel.damageForFall(5.5));
        assertEquals(0, FallDamageModel.damageForFall(Double.NaN));
        assertEquals(0, FallDamageModel.damageForFall(-1.0));
    }

    @Test
    void determinesLethalFalls() {
        assertTrue(FallDamageModel.lethal(10.0, 0.0));
        assertFalse(FallDamageModel.lethal(3.0, 1.0));
        assertFalse(FallDamageModel.lethal(22.0, 20.0));
        assertTrue(FallDamageModel.lethal(22.01, 20.0));
        assertTrue(FallDamageModel.lethal(3.1, 1.0));
    }

    @Test
    void calculatesSafeDamageAndDistance() {
        assertEquals(0, FallDamageModel.maxSafeDamage(0.0));
        assertEquals(19, FallDamageModel.maxSafeDamage(20.0));
        assertEquals(2, FallDamageModel.maxSafeDamage(2.5));
        assertEquals(3.0, FallDamageModel.safeDistance(0));
        assertEquals(22.0, FallDamageModel.safeFallDistance(20.0));
        assertEquals(0.0, FallDamageModel.safeFallDistance(-1.0));
    }
}
