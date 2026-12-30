package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class PacketBurstQueueTest {
    @Test
    void drainsPacketAndActionInInsertionOrderSameTick() throws Exception {
        PacketBurstQueue queue = new PacketBurstQueue();
        final List<String> events = new ArrayList<String>();
        queue.enqueuePacket("look");
        queue.enqueueAction(() -> events.add("attack"));
        queue.enqueuePacket("accessory");
        assertTrue(queue.tick(packet -> events.add(String.valueOf(packet))));
        assertEquals(Arrays.asList("look", "attack", "accessory"), events);
        assertFalse(queue.pending());
    }

    @Test
    void honorsDelayTicksAndClearsState() throws Exception {
        PacketBurstQueue queue = new PacketBurstQueue();
        final List<String> events = new ArrayList<String>();
        queue.enqueuePacket("x");
        queue.delayTicks(2);
        assertFalse(queue.tick(packet -> events.add("sent")));
        assertFalse(queue.tick(packet -> events.add("sent")));
        assertTrue(queue.tick(packet -> events.add("sent")));
        assertEquals(Arrays.asList("sent"), events);
        queue.enqueuePacket("stale");
        queue.clear();
        assertFalse(queue.pending());
        assertEquals(0, queue.delayTicks());
    }
}
