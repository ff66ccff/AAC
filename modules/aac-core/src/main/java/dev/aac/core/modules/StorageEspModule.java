package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.render.StorageEspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides filtering and display settings for storage ESP rendering. */
public final class StorageEspModule extends AacModule {
    private static final int MODE_BOX = 0;
    private static final int MODE_OUTLINE = 1;
    private static final int MODE_BOTH = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH, "BOX", "OUTLINE", "BOTH"));
    private final Setting distance = add(Setting.number("distance", 48.0, 8.0, 128.0, 8.0));
    private final Setting tracers = add(Setting.bool("tracers", false));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private Rng rng = new Rng();
    private final long renderSeed = rng.nextLong(Long.MAX_VALUE);

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "storage_esp";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether a storage block should be rendered at the given distance. */
    public boolean shouldDraw(String blockId, double blockDistance) {
        return eligible(blockId, blockDistance) && rng.chance(chance.asNumber() / 100.0);
    }

    /** Both render passes must make the same chance decision for a given block. */
    public boolean shouldDrawAt(String blockId, double blockDistance, double x, double y, double z) {
        if (!eligible(blockId, blockDistance)) return false;
        double percent = chance.asNumber();
        if (percent <= 0 || percent >= 100) return percent >= 100;
        long pos = ((long) Math.floor(x) & 0x3ffffffL) << 38
                | ((long) Math.floor(z) & 0x3ffffffL) << 12
                | ((long) Math.floor(y) & 0xfffL);
        return new java.util.SplittableRandom(renderSeed ^ pos).nextDouble() < percent / 100.0;
    }

    private boolean eligible(String blockId, double blockDistance) {
        if (!isEnabled() || !(blockDistance > 0 && blockDistance <= distance.asNumber())
                || blockId == null) return false;
        String id = blockId.indexOf(':') < 0 ? "minecraft:" + blockId.trim() : blockId;
        return StorageEspModel.matches(id, null);
    }

    /** Returns the fixed tracer color for a storage block identifier. */
    public int colorFor(String blockId) {
        return StorageEspModel.tracerColor(blockId);
    }

    /** Returns whether the selected mode draws box outlines. */
    public boolean drawOutline() {
        return mode.asMode() == MODE_OUTLINE || mode.asMode() == MODE_BOTH;
    }

    /** Returns whether the selected mode fills the box. */
    public boolean drawFill() {
        return mode.asMode() == MODE_BOX || mode.asMode() == MODE_BOTH;
    }

    /** Returns whether a tracer line is drawn from the screen bottom to each storage block. */
    public boolean tracers() {
        return tracers.asBool();
    }
}
