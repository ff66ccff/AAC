package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures block ESP rendering and filters candidates by distance and chance. */
public final class BlockEspModule extends AacModule {
    private static final int MODE_OUTLINE = 0;
    private static final int MODE_FILL = 1;
    private static final int MODE_BOTH = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH, "OUTLINE", "FILL", "BOTH"));
    private final Setting color = add(Setting.color("color", 0xFF00FF88));
    private final Setting maxDistance = add(Setting.number("distance", 48.0, 8.0, 128.0, 8.0));
    private final Setting limit = add(Setting.number("limit", 64, 1, 512, 1));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private Rng rng = new Rng();

    @Override
    public String id() {
        return "block_esp";
    }

    @Override
    public Category category() {
        return Category.RENDER;
    }

    /** Sets a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Rolls the draw chance only for in-range blocks while the module is enabled. */
    public boolean shouldDraw(double distance) {
        return isEnabled() && distance > 0.0 && distance <= maxDistance.asNumber()
                && rng.chance(chance.asNumber() / 100.0);
    }

    /** Returns the maximum number of blocks to draw. */
    public int maxBlocks() {
        return limit.asInt();
    }

    /** Returns whether the selected mode draws block outlines. */
    public boolean drawOutline() {
        return mode.asMode() == MODE_OUTLINE || mode.asMode() == MODE_BOTH;
    }

    /** Returns whether the selected mode fills block faces. */
    public boolean drawFill() {
        return mode.asMode() == MODE_FILL || mode.asMode() == MODE_BOTH;
    }

    /** Returns the configured ARGB color. */
    public int color() {
        return color.asColor();
    }
}
