package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.render.EspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Configures block ESP rendering and filters candidates by distance and chance. */
public final class BlockEspModule extends AacModule {
    private static final int MODE_OUTLINE = 0;
    private static final int MODE_FILL = 1;
    private static final int MODE_BOTH = 2;

    private static final int COLOR_STATIC = 0;
    private static final int COLOR_RAINBOW = 1;
    private static final int COLOR_DISTANCE = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH, "OUTLINE", "FILL", "BOTH"));
    private final Setting color = add(Setting.color("color", 0xFF00FF88));
    private final Setting maxDistance = add(Setting.number("distance", 48.0, 8.0, 128.0, 8.0));
    private final Setting limit = add(Setting.number("limit", 64, 1, 512, 1));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_STATIC,
            "STATIC", "RAINBOW", "DISTANCE"));
    private final Setting farColor = add(Setting.color("far_color", 0xFF00AA55)
            .visibleWhen(() -> colorMode.asMode() == COLOR_DISTANCE));
    private final Setting width = add(Setting.number("width", 2.0, 0.5, 5.0, 0.5));
    private final Setting mergeAdjacent = add(Setting.bool("merge_adjacent", false));
    private final Setting tracers = add(Setting.bool("tracers", false));
    private final Setting list = add(Setting.text("list", ""));
    private final Setting blacklist = add(Setting.bool("blacklist", false));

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

    /** Returns whether a block identifier passes the optional block list filter. */
    public boolean matchesBlock(String blockId) {
        String filter = list.asText().trim();
        if (filter.isEmpty()) {
            return true;
        }
        if (blockId == null || blockId.trim().isEmpty()) {
            return false;
        }
        int properties = blockId.indexOf('[');
        String normalized = normalize(properties < 0 ? blockId : blockId.substring(0, properties));
        boolean listed = false;
        for (String entry : filter.split(",")) {
            String candidate = normalize(entry);
            if (candidate.isEmpty()) {
                continue;
            }
            if (normalized.equals(candidate) || normalized.endsWith(":" + candidate)) {
                listed = true;
                break;
            }
        }
        return blacklist.asBool() ? !listed : listed;
    }

    /** Returns whether a block passes filters and the chance roll within range. */
    public boolean shouldDraw(String blockId, double distance) {
        if (!matchesBlock(blockId)) {
            return false;
        }
        return shouldDraw(distance);
    }

    /** Stable sampling for a specific world block. */
    public boolean shouldDrawAt(String blockId, double distance, long key) {
        return isEnabled() && distance > 0 && distance <= maxDistance.asNumber() && matchesBlock(blockId)
                && dev.aac.core.modules.render.RenderCullingModel.sample(key, chance.asNumber());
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

    /** Returns the effective ARGB color for a block distance. */
    public int colorFor(double distance) {
        switch (colorMode.asMode()) {
            case COLOR_RAINBOW:
                return 0xFF000000 | rainbow(distance * 0.05);
            case COLOR_DISTANCE:
                return EspModel.colorForDistance(distance, color.asColor(),
                        farColor.asColor(), maxDistance.asNumber());
            default:
                return color.asColor();
        }
    }

    /** Returns the outline width in pixels. */
    public float lineWidth() {
        return (float) width.asNumber();
    }

    /** Returns whether adjacent matching boxes are merged. */
    public boolean mergeAdjacent() {
        return mergeAdjacent.asBool();
    }

    /** Returns whether tracer lines are drawn to blocks. */
    public boolean tracers() {
        return tracers.asBool();
    }

    /** Returns the active color mode name. */
    public String colorModeName() {
        return colorMode.asModeName();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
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
