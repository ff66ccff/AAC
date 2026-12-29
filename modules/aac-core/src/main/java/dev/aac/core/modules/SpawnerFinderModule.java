package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Finds mob spawner blocks and exposes their render preferences. */
public final class SpawnerFinderModule extends AacModule {
    private static final int MODE_BOX = 0;
    private static final int MODE_TRACER = 1;
    private static final int MODE_BOTH = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH, "BOX", "TRACER", "BOTH"));
    private final Setting distance = add(Setting.number("distance", 64.0, 8.0, 256.0, 4.0));
    private final Setting color = add(Setting.color("color", 0xFFFF5555));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting mobTypes = add(Setting.bool("mob_types", true));

    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "spawner_finder";
    }

    /** Sets a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether a matching spawner should be rendered at the given distance. */
    public boolean shouldDraw(String blockId, double distance) {
        if (!isEnabled() || !(distance > 0.0) || distance > this.distance.asNumber()) {
            return false;
        }
        if (blockId == null || !blockId.toLowerCase(Locale.ROOT).contains("spawner")) {
            return false;
        }
        return rng.chance(chance.asNumber() / 100.0);
    }

    /** Returns whether the selected mode draws a box. */
    public boolean drawBox() {
        return mode.asMode() == MODE_BOX || mode.asMode() == MODE_BOTH;
    }

    /** Returns whether the selected mode draws a tracer. */
    public boolean drawTracer() {
        return mode.asMode() == MODE_TRACER || mode.asMode() == MODE_BOTH;
    }

    /** Returns the configured ARGB color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether mob types should be shown for matching spawners. */
    public boolean showMobTypes() {
        return mobTypes.asBool();
    }
}
