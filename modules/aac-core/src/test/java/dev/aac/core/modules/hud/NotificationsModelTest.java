package dev.aac.core.modules.hud;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationsModelTest {
    private final NotificationsModel model = new NotificationsModel();

    @Test
    void pushPreservesTextTimeAndDefaultDuration() {
        model.push("  Ready  ", 123L);

        assertEquals(1, model.size());
        NotificationsModel.Toast toast = model.active(124L).get(0);
        assertEquals("  Ready  ", toast.text);
        assertEquals(123L, toast.createdAtNanos);
        assertEquals(2_500_000_000L, toast.durationNanos);
    }

    @Test
    void removesExpiredToastsAtTheExactDeadline() {
        model.push("first", 10L);
        model.push("second", 20L);

        assertEquals(2, model.active(2_500_000_009L).size());
        assertEquals("second", model.active(2_500_000_010L).get(0).text);
        assertEquals(1, model.size());
        assertTrue(model.active(2_500_000_020L).isEmpty());
        assertEquals(0, model.size());
    }

    @Test
    void expiresAtDeadlineAcrossNanoTimeWraparound() {
        long start = Long.MAX_VALUE - 42L;
        model.setDurationMillis(200L);
        model.push("wrap", start);

        assertEquals(1, model.active(start + 199_999_999L).size());
        assertTrue(model.active(start + 200_000_000L).isEmpty());
        assertEquals(0, model.size());
    }

    @Test
    void keepsEightNewestToastsInInsertionOrder() {
        for (int i = 0; i < 10; i++) {
            model.push("item " + i, i);
        }

        assertEquals(8, model.size());
        List<NotificationsModel.Toast> active = model.active(10L);
        for (int i = 0; i < 8; i++) {
            assertEquals("item " + (i + 2), active.get(i).text);
        }
    }

    @Test
    void blankPushDoesNotEvictFromAFullQueue() {
        for (int i = 0; i < 8; i++) {
            model.push("item " + i, 1L);
        }

        model.push("\u00a0\t", 1L);

        assertEquals(8, model.size());
        assertEquals("item 0", model.active(1L).get(0).text);
    }

    @Test
    void clampsDurationBeforeConvertingToNanos() {
        model.setDurationMillis(Long.MIN_VALUE);
        model.push("short", 0L);
        model.setDurationMillis(Long.MAX_VALUE);
        model.push("long", 1L);

        List<NotificationsModel.Toast> active = model.active(1L);
        assertEquals(200_000_000L, active.get(0).durationNanos);
        assertEquals(30_000_000_000L, active.get(1).durationNanos);
    }

    @Test
    void newerToastCanExpireBeforeAnOlderOne() {
        model.push("first", 0L);
        model.setDurationMillis(500L);
        model.push("second", 1L);

        List<NotificationsModel.Toast> active = model.active(500_000_001L);
        assertEquals(1, active.size());
        assertEquals("first", active.get(0).text);
    }

    @Test
    void pushReclaimsExpiredSlotsBeforeEvictingLiveToasts() {
        model.push("oldest", 0L);
        model.setDurationMillis(200L);
        model.push("temporary", 1L);
        model.setDurationMillis(1000L);
        for (int i = 0; i < 6; i++) {
            model.push("item " + i, 2L);
        }

        model.push("newest", 200_000_001L);
        assertEquals(8, model.size());
        assertEquals("oldest", model.active(200_000_001L).get(0).text);
    }

    @Test
    void clearEmptiesModelAndPreservesEarlierSnapshot() {
        model.push("first", 0L);
        model.push("second", 1L);
        List<NotificationsModel.Toast> snapshot = model.active(1L);

        model.clear();

        assertEquals(0, model.size());
        assertTrue(model.active(2L).isEmpty());
        assertEquals(2, snapshot.size());
    }

    @Test
    void ignoresNullEmptyAndWhitespaceOnlyText() {
        model.push(null, 0L);
        model.push("", 1L);
        model.push(" \t\r\n", 2L);
        model.push("\u3000", 3L);

        assertEquals(0, model.size());
    }
}
