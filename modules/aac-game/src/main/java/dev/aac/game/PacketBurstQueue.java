package dev.aac.game;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Small same-tick burst queue used by SilentAura and AutoBlock to keep multi-packet/action
 * ordering deterministic (for example C05 look before C02 attack, or swap before right click).
 */
final class PacketBurstQueue {
    interface Action {
        void run() throws Exception;
    }

    interface PacketSender {
        void send(Object packet);
    }

    private static final class Step {
        final Object packet;
        final Action action;

        Step(Object packet, Action action) {
            this.packet = packet;
            this.action = action;
        }
    }

    private final ArrayDeque<Step> steps = new ArrayDeque<Step>();
    private int delayTicks;

    void enqueuePacket(Object packet) {
        if (packet != null) steps.addLast(new Step(packet, null));
    }

    void enqueueAction(Action action) {
        if (action != null) steps.addLast(new Step(null, action));
    }

    void delayTicks(int ticks) {
        if (ticks > delayTicks) delayTicks = Math.max(0, ticks);
    }

    int size() {
        return steps.size();
    }

    int delayTicks() {
        return delayTicks;
    }

    boolean pending() {
        return !steps.isEmpty();
    }

    /** Runs queued steps once the configured tick delay has elapsed; returns true when drained. */
    boolean tick(PacketSender sender) throws Exception {
        if (delayTicks > 0) {
            delayTicks--;
            return false;
        }
        while (!steps.isEmpty()) {
            Step step = steps.removeFirst();
            if (step.packet != null) {
                if (sender != null) sender.send(step.packet);
            } else if (step.action != null) {
                step.action.run();
            }
        }
        return true;
    }

    void clear() {
        steps.clear();
        delayTicks = 0;
    }

    void clearPacketsOnly() {
        Iterator<Step> it = steps.iterator();
        while (it.hasNext()) {
            if (it.next().packet != null) it.remove();
        }
    }
}
