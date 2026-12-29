package dev.aac.core.modules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests chat send cooldown, limits, and duplicate checks. */
final class ChatCooldownModelTest {
    @Test
    void enforcesIntervalAndAllowsExactBoundary() {
        ChatCooldownModel model = new ChatCooldownModel();

        assertTrue(model.canSend(100L, "first"));
        assertFalse(model.canSend(1099L, "second"));
        assertTrue(model.canSend(1100L, "second"));
        assertEquals(2, model.sent());
    }

    @Test
    void enforcesMaximumAndAllowsZeroAsUnlimited() {
        ChatCooldownModel model = new ChatCooldownModel();
        model.setMinIntervalMs(0L);
        model.setMaxMessages(2);

        assertTrue(model.canSend(1L, "one"));
        assertTrue(model.canSend(1L, "two"));
        assertFalse(model.canSend(1L, "three"));
        assertEquals(2, model.sent());

        model.reset();
        model.setMaxMessages(0);
        assertTrue(model.canSend(1L, "one"));
        assertTrue(model.canSend(1L, "two"));
        assertEquals(2, model.sent());
    }

    @Test
    void rejectsTimeRollback() {
        ChatCooldownModel model = new ChatCooldownModel();
        model.setMinIntervalMs(0L);

        assertTrue(model.canSend(100L, "first"));
        assertFalse(model.canSend(99L, "second"));
        assertTrue(model.canSend(100L, "second"));
        assertEquals(2, model.sent());
    }

    @Test
    void resetClearsSendAndDuplicateState() {
        ChatCooldownModel model = new ChatCooldownModel();
        assertTrue(model.canSend(100L, "hello"));
        assertFalse(model.isDuplicate("hello"));

        model.reset();

        assertEquals(0, model.sent());
        assertTrue(model.canSend(0L, "hello"));
        assertFalse(model.isDuplicate("hello"));
    }

    @Test
    void rejectsNullAndTrimmedBlankMessages() {
        ChatCooldownModel model = new ChatCooldownModel();

        assertFalse(model.canSend(100L, null));
        assertFalse(model.canSend(100L, " \t\n "));
        assertEquals(0, model.sent());
        assertTrue(model.canSend(100L, "message"));
    }

    @Test
    void clampsConfiguredValues() {
        ChatCooldownModel model = new ChatCooldownModel();
        model.setMinIntervalMs(-5L);
        assertTrue(model.canSend(100L, "first"));
        assertTrue(model.canSend(100L, "second"));

        model.reset();
        model.setMinIntervalMs(60001L);
        assertTrue(model.canSend(0L, "first"));
        assertFalse(model.canSend(59999L, "second"));
        assertTrue(model.canSend(60000L, "second"));

        model.reset();
        model.setMinIntervalMs(0L);
        model.setMaxMessages(1001);
        for (int i = 0; i < 1000; i++) {
            assertTrue(model.canSend(i, "message"));
        }
        assertFalse(model.canSend(1000L, "message"));

        model.reset();
        model.setMaxMessages(-1);
        assertTrue(model.canSend(0L, "one"));
        assertTrue(model.canSend(0L, "two"));
    }

    @Test
    void duplicateCheckTracksOnlyItsLastNonNullMessage() {
        ChatCooldownModel model = new ChatCooldownModel();

        assertFalse(model.isDuplicate("hello"));
        assertTrue(model.isDuplicate("hello"));
        assertFalse(model.isDuplicate("Hello"));
        assertFalse(model.isDuplicate(null));
        assertTrue(model.isDuplicate("Hello"));
        assertTrue(model.canSend(0L, "Hello"));
    }
}
