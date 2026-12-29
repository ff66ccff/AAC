package dev.aac.core.modules.movement;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Queues packet timestamps for delayed release within a bounded time window. */
public final class BlinkModel {
    private static final long NANOS_PER_MILLISECOND = 1000000L;

    private int windowMillis = 1500;
    private int maxPackets = 50;
    private final Deque<Long> packetTimes = new ArrayDeque<Long>();

    public void setWindowMillis(int ms) {
        windowMillis = clamp(ms, 100, 5000);
    }

    public void setMaxPackets(int n) {
        maxPackets = clamp(n, 1, 200);
    }

    public int windowMillis() {
        return windowMillis;
    }

    public int maxPackets() {
        return maxPackets;
    }

    public void onPacket(long nanoTime) {
        packetTimes.addLast(Long.valueOf(nanoTime));
    }

    /** Removes and returns packets that exceed the packet or time limit. */
    public List<Long> due(long nanoTime) {
        List<Long> result = new ArrayList<Long>();

        while (packetTimes.size() > maxPackets) {
            result.add(packetTimes.removeFirst());
        }

        long windowNanos = windowMillis * NANOS_PER_MILLISECOND;
        while (!packetTimes.isEmpty()) {
            long timestamp = packetTimes.peekFirst().longValue();
            if (nanoTime - timestamp > windowNanos) {
                result.add(packetTimes.removeFirst());
            } else {
                break;
            }
        }
        return result;
    }

    public boolean isFlushing() {
        return !packetTimes.isEmpty();
    }

    public int pending() {
        return packetTimes.size();
    }

    public void clear() {
        packetTimes.clear();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
