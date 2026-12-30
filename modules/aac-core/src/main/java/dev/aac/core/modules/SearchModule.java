package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.render.EspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Configurable block matching and visibility rules for search highlighting. */
public final class SearchModule extends AacModule {
    private static final int COLOR_STATIC = 0;
    private static final int COLOR_RAINBOW = 1;

    private final Setting mode = add(Setting.mode("mode", 0, "BOX", "TRACER", "BOTH"));
    private final Setting list = add(Setting.text("list", "minecraft:diamond_ore,minecraft:emerald_ore"));
    private final Setting distance = add(Setting.number("distance", 64.0, 8.0, 256.0, 4.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting color = add(Setting.color("color", 0xFFFFD454));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_STATIC, "STATIC", "RAINBOW"));
    private final Setting limit = add(Setting.number("limit", 64.0, 1.0, 512.0, 1.0));
    private final Setting width = add(Setting.number("width", 2.0, 0.5, 5.0, 0.5));
    private final Setting showDistance = add(Setting.bool("show_distance", true));
    private final Setting caseSensitive = add(Setting.bool("case_sensitive", false));
    private final Setting throughWalls = add(Setting.bool("through_walls", true));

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

    /** Returns the configured ARGB search highlight color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the effective ARGB color for a block distance. */
    public int colorFor(double distanceToBlock) {
        if (colorMode.asMode() == COLOR_RAINBOW) {
            return 0xFF000000 | rainbow(distanceToBlock * 0.05);
        }
        return color.asColor();
    }

    /** Returns the maximum number of search markers. */
    public int limit() {
        return limit.asInt();
    }

    /** Returns the configured outline width in pixels. */
    public float lineWidth() {
        return (float) width.asNumber();
    }

    /** Returns whether distance labels are shown next to markers. */
    public boolean showDistance() {
        return showDistance.asBool();
    }

    /** Returns whether block ID matching is case sensitive. */
    public boolean caseSensitive() {
        return caseSensitive.asBool();
    }

    /** Returns whether matches are drawn through walls. */
    public boolean throughWalls() {
        return throughWalls.asBool();
    }

    /** Returns the distance setting value. */
    public double distance() {
        return distance.asNumber();
    }

    /** Returns the configured chance percentage. */
    public double chance() {
        return chance.asNumber();
    }

    /** Returns the active color mode name. */
    public String colorModeName() {
        return colorMode.asModeName();
    }

    private String normalizeId(String value) {
        String normalized = value.trim();
        if (!caseSensitive.asBool()) {
            normalized = normalized.toLowerCase(Locale.ROOT);
        }
        String prefix = "minecraft:";
        if (normalized.regionMatches(!caseSensitive.asBool(), 0, prefix, 0, prefix.length())) {
            normalized = normalized.substring(prefix.length());
        }
        return normalized;
    }

    private static int rainbow(double phase) {
        float h = (float) (phase - Math.floor(phase));
        float x = h * 6f;
        int r = Math.round(255 * clamp01(Math.abs(x - 3f) - 1f));
        int g = Math.round(255 * clamp01(2f - Math.abs(x - 2f)));
        int b = Math.round(255 * clamp01(2f - Math.abs(x - 4f)));
        return (r << 16) | (g << 8) | b;
    }

    private static float clamp01(float value) {
        return value < 0f ? 0f : (value > 1f ? 1f : value);
    }
}
