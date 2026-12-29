package dev.aac.core.modules.movement;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlinkModelTest {
    @Test
    void packetsInsideWindowRemainPendingAndPacketsOutsideWindowAreDue() {
        BlinkModel model = new BlinkModel();
        model.onPacket(1_000_000_000L);

        assertEquals(Arrays.asList(), model.due(2_499_999_999L));
        assertEquals(1, model.pending());
        assertEquals(Arrays.asList(1_000_000_000L), model.due(2_500_000_001L));
        assertEquals(0, model.pending());
    }

    @Test
    void maxPacketsReleasesOldestPacketsBeforeApplyingWindow() {
        BlinkModel model = new BlinkModel();
        model.setWindowMillis(5000);
        model.setMaxPackets(2);
        model.onPacket(10L);
        model.onPacket(20L);
        model.onPacket(30L);

        assertEquals(Arrays.asList(10L), model.due(30L));
        assertEquals(2, model.pending());
    }

    @Test
    void settersClampToSupportedRanges() {
        BlinkModel model = new BlinkModel();

        assertEquals(1500, model.windowMillis());
        assertEquals(50, model.maxPackets());

        model.setWindowMillis(99);
        assertEquals(100, model.windowMillis());
        model.setWindowMillis(5001);
        assertEquals(5000, model.windowMillis());
        model.setWindowMillis(2500);
        assertEquals(2500, model.windowMillis());

        model.setMaxPackets(0);
        assertEquals(1, model.maxPackets());
        model.setMaxPackets(201);
        assertEquals(200, model.maxPackets());
        model.setMaxPackets(12);
        assertEquals(12, model.maxPackets());
    }

    @Test
    void duePreservesInsertionOrder() {
        BlinkModel model = new BlinkModel();
        model.setWindowMillis(100);
        model.onPacket(1_000_000_000L);
        model.onPacket(1_100_000_000L);
        model.onPacket(1_200_000_000L);

        assertEquals(Arrays.asList(1_000_000_000L, 1_100_000_000L, 1_200_000_000L),
                model.due(1_300_000_001L));
    }

    @Test
    void dueHandlesNanoTimeWraparound() {
        BlinkModel model = new BlinkModel();
        model.setWindowMillis(100);
        long packetTime = Long.MAX_VALUE - 50_000_000L;
        long now = Long.MIN_VALUE + 50_000_001L;
        model.onPacket(packetTime);

        assertEquals(Arrays.asList(packetTime), model.due(now));
    }

    @Test
    void clearRemovesPendingPackets() {
        BlinkModel model = new BlinkModel();
        model.onPacket(123L);
        assertTrue(model.isFlushing());

        model.clear();

        assertFalse(model.isFlushing());
        assertEquals(0, model.pending());
        assertEquals(Arrays.asList(), model.due(10_000L));
    }
}
