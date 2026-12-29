package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CooldownTrackerModelTest {
    @Test
    void readyTracksCooldownAndExactBoundary() {
        CooldownTrackerModel model = new CooldownTrackerModel();

        assertTrue(model.ready("attack", 10L, 5));
        assertFalse(model.ready("attack", 12L, 5));
        assertTrue(model.isOnCooldown("attack", 14L, 5));
        assertEquals(1L, model.remaining("attack", 14L, 5));
        assertTrue(model.ready("attack", 15L, 5));
        assertTrue(model.isOnCooldown("attack", 15L, 5));
        assertEquals(5L, model.remaining("attack", 15L, 5));
    }

    @Test
    void resetAndClearRemoveTrackedKeys() {
        CooldownTrackerModel model = new CooldownTrackerModel();
        model.ready("first", 1L, 10);
        model.ready("second", 2L, 10);

        model.reset("first");
        assertEquals(1, model.size());
        assertFalse(model.isOnCooldown("first", 2L, 10));
        assertTrue(model.isOnCooldown("second", 2L, 10));

        model.clear();
        assertEquals(0, model.size());
        assertEquals(0L, model.remaining("second", 2L, 10));
    }

    @Test
    void invalidKeysAreRejectedWithoutTracking() {
        CooldownTrackerModel model = new CooldownTrackerModel();

        assertFalse(model.ready(null, 1L, 5));
        assertFalse(model.ready("  \t", 1L, 5));
        assertFalse(model.isOnCooldown(" ", 1L, 5));
        assertEquals(0L, model.remaining(null, 1L, 5));
        assertEquals(0, model.size());
    }

    @Test
    void nonPositiveCooldownIsReadyAndRecordsCurrentTick() {
        CooldownTrackerModel model = new CooldownTrackerModel();

        assertTrue(model.ready("instant", 20L, 0));
        assertTrue(model.ready("instant", 21L, -3));
        assertTrue(model.isOnCooldown("instant", 21L, 4));
        assertEquals(4L, model.remaining("instant", 21L, 4));
        assertEquals(1, model.size());
    }

    @Test
    void clockRollbackRemainsOnCooldownUntilTickCatchesUp() {
        CooldownTrackerModel model = new CooldownTrackerModel();
        assertTrue(model.ready("rollback", 100L, 5));

        assertFalse(model.ready("rollback", 99L, 5));
        assertTrue(model.isOnCooldown("rollback", 99L, 5));
        assertEquals(5L, model.remaining("rollback", 99L, 5));
        assertTrue(model.ready("rollback", 105L, 5));
    }

    @Test
    void elapsedOverflowMeansCooldownHasElapsed() {
        CooldownTrackerModel model = new CooldownTrackerModel();
        assertTrue(model.ready("wide", Long.MIN_VALUE, 5));

        assertFalse(model.isOnCooldown("wide", Long.MAX_VALUE, 5));
        assertEquals(0L, model.remaining("wide", Long.MAX_VALUE, 5));
        assertTrue(model.ready("wide", Long.MAX_VALUE, 5));
    }
}
