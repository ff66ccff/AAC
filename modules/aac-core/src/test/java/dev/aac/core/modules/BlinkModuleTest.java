package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlinkModuleTest {
    private final BlinkModule module = new BlinkModule();

    @Test
    void defaultsAndVisibilityFollowMode() {
        assertEquals("blink", module.id());
        assertEquals(Category.MOVEMENT, module.category());
        assertEquals("LEGIT", module.setting("mode").asModeName());
        assertEquals(1500, module.setting("window").asInt());
        assertEquals(500, module.setting("min").asInt());
        assertEquals(1500, module.setting("max").asInt());
        assertEquals(50, module.setting("max_packets").asInt());
        assertFalse(module.setting("window").isVisible());
        assertTrue(module.setting("min").isVisible());
        assertTrue(module.setting("max").isVisible());
        assertTrue(module.setting("max_packets").isVisible());

        module.setting("mode").setMode("STATIC");
        assertTrue(module.setting("window").isVisible());
        assertFalse(module.setting("min").isVisible());
        assertFalse(module.setting("max").isVisible());
        assertTrue(module.setting("max_packets").isVisible());
    }

    @Test
    void legitSamplesOncePerPacketAndKeepsTheWindowUntilTheNextPacket() {
        module.setting("min").setNumber(200);
        module.setting("max").setNumber(800);
        module.setRngForTests(new Rng(27L));
        Rng expected = new Rng(27L);

        for (long time = 0; time < 5_000_000_000L; time += 1_000_000_000L) {
            module.onPacket(time);
            long boundary = time + expected.rangeInt(200, 800) * 1_000_000L;
            assertTrue(module.due(boundary).isEmpty());
            assertEquals(Collections.singletonList(time), module.due(boundary + 1));
        }
    }

    @Test
    void modeChangeUpdatesTheWholeQueueOnTheNextPacket() {
        module.setting("mode").setMode("STATIC");
        module.setting("window").setNumber(5000);
        module.onPacket(0L);

        module.setting("mode").setMode("LEGIT");
        module.setting("min").setNumber(500);
        module.setting("max").setNumber(500);
        assertTrue(module.due(500_000_001L).isEmpty());

        module.onPacket(600_000_000L);
        assertEquals(Collections.singletonList(0L), module.due(600_000_000L));
        assertTrue(module.due(1_100_000_000L).isEmpty());
        assertEquals(Collections.singletonList(600_000_000L), module.due(1_100_000_001L));
    }

    @Test
    void legitAcceptsReversedBounds() {
        module.setting("min").setNumber(3000);
        module.setting("max").setNumber(500);
        module.setRngForTests(new Rng(42L));
        module.onPacket(0L);

        long boundary = new Rng(42L).rangeInt(500, 3000) * 1_000_000L;
        assertTrue(module.due(boundary).isEmpty());
        assertEquals(Collections.singletonList(0L), module.due(boundary + 1));
    }

    @Test
    void staticReleasesOnlyPacketsOlderThanTheConfiguredWindow() {
        module.setting("mode").setMode("STATIC");
        module.setting("window").setNumber(300);
        module.onPacket(0L);
        module.onPacket(100_000_000L);

        assertTrue(module.due(300_000_000L).isEmpty());
        assertEquals(Collections.singletonList(0L), module.due(300_000_001L));
        assertEquals(1, module.pending());
        assertTrue(module.active());
        assertEquals(Collections.singletonList(100_000_000L), module.due(400_000_001L));
        assertEquals(0, module.pending());
        assertFalse(module.active());
    }

    @Test
    void dueReleasesOldestPacketsWhenTheLimitChanges() {
        module.onPacket(10L);
        module.onPacket(20L);
        module.setting("max_packets").setNumber(1);
        module.onPacket(30L);

        assertEquals(3, module.pending());
        assertEquals(Arrays.asList(10L, 20L), module.due(30L));
        assertEquals(1, module.pending());
        assertTrue(module.due(30L).isEmpty());
    }

    @Test
    void disablingClearsPendingPackets() {
        module.setEnabled(true);
        module.onPacket(10L);
        assertTrue(module.active());

        module.setEnabled(false);

        assertFalse(module.active());
        assertEquals(0, module.pending());
        assertTrue(module.due(6_000_000_000L).isEmpty());
    }

    @Test
    void leavingTheWorldClearsPendingPackets() {
        module.setEnabled(true);
        module.onPacket(10L);
        assertTrue(module.active());

        module.onWorldLeave(new FakeGame());

        assertFalse(module.active());
        assertEquals(0, module.pending());
        assertTrue(module.due(6_000_000_000L).isEmpty());
    }
}
