package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Configurable block matching and visibility rules for search highlighting. */
public final class SearchModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "BOX", "TRACER", "BOTH"));
    private final Setting list = add(Setting.text("list", "minecraft:diamond_ore,minecraft:emerald_ore"));
    private final Setting distance = add(Setting.number("distance", 64.0, 8.0, 256.0, 4.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private Rng rng = new Rng();

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "search";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether the block ID appears in the configured list. */
    public boolean matches(String blockId) {
        if (!isEnabled() || blockId == null || blockId.trim().isEmpty()) {
            return false;
        }
        String target = normalizeId(blockId);
        String[] entries = list.asText().split(",");
        for (String entry : entries) {
            if (target.equals(normalizeId(entry))) {
                return true;
            }
        }
        return false;
    }

    /** Returns whether a matching block is within range and passes the configured chance. */
    public boolean shouldShow(String blockId, double blockDistance) {
        if (!isEnabled() || !matches(blockId) || Double.isNaN(blockDistance) || blockDistance <= 0.0
                || blockDistance > distance.asNumber()) {
            return false;
        }
        return rng.chance(chance.asNumber() / 100.0);
    }

    /** Returns whether the selected mode draws boxes. */
    public boolean drawBox() {
        return mode.asMode() == 0 || mode.asMode() == 2;
    }

    /** Returns whether the selected mode draws tracers. */
    public boolean drawTracer() {
        return mode.asMode() == 1 || mode.asMode() == 2;
    }

    private static String normalizeId(String value) {
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return normalized.startsWith("minecraft:") ? normalized.substring("minecraft:".length()) : normalized;
    }
}
