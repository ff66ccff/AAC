package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.modules.movement.BlinkModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.List;

/** Queues packet timestamps with a fixed or randomized release window. */
public final class BlinkModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "STATIC"));
    private final Setting window = add(Setting.number("window", 1500, 100, 5000, 100)
            .visibleWhen(() -> mode.asMode() == MODE_STATIC));
    private final Setting min = add(Setting.number("min", 500, 100, 3000, 100)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting max = add(Setting.number("max", 1500, 500, 5000, 100)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting maxPackets = add(Setting.number("max_packets", 50, 1, 200, 1));

    private final BlinkModel model = new BlinkModel();
    private Rng rng = new Rng();

    @Override
    public String id() {
        return "blink";
    }

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Updates the queue limits and records the packet timestamp in nanoseconds. */
    public void onPacket(long nanoTime) {
        model.setWindowMillis(windowMillis());
        model.setMaxPackets(maxPackets.asInt());
        model.onPacket(nanoTime);
    }

    /** Removes and returns timestamps that exceed the current queue limits. */
    public List<Long> due(long nanoTime) {
        return model.due(nanoTime);
    }

    /** Returns whether any packets are waiting for release. */
    public boolean active() {
        return model.isFlushing();
    }

    /** Returns the number of queued packets. */
    public int pending() {
        return model.pending();
    }

    @Override
    protected void onDisable() {
        model.clear();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        model.clear();
    }

    private int windowMillis() {
        if (mode.asMode() == MODE_STATIC) {
            return window.asInt();
        }
        int a = min.asInt();
        int b = max.asInt();
        return rng.rangeInt(Math.min(a, b), Math.max(a, b));
    }
}
