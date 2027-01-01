package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

import java.util.Locale;

/** Finds mob spawner blocks and exposes their render preferences. */
public final class SpawnerFinderModule extends AacModule {
    private static final int MODE_BOX = 0;
    private static final int MODE_TRACER = 1;
    private static final int MODE_BOTH = 2;

    private static final int COLOR_STATIC = 0;
    private static final int COLOR_RAINBOW = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH, "BOX", "TRACER", "BOTH"));
    private final Setting distance = add(Setting.number("distance", 64.0, 8.0, 256.0, 4.0));
    private final Setting color = add(Setting.color("color", 0xFFFF5555));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting mobTypes = add(Setting.bool("mob_types", true));
    private final Setting limit = add(Setting.number("limit", 32.0, 1.0, 256.0, 1.0));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_STATIC, "STATIC", "RAINBOW"));
    private final Setting showDistance = add(Setting.bool("show_distance", true));
    private final Setting width = add(Setting.number("width", 2.0, 0.5, 5.0, 0.5));
    private final Setting fade = add(Setting.bool("fade", false));
    private final Setting alert = add(Setting.bool("alert", false));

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
        return eligible(blockId, distance) && rng.chance(chance.asNumber() / 100.0);
    }

    public boolean shouldDrawAt(String blockId, double distance, long key) {
        return eligible(blockId, distance)
                && dev.aac.core.modules.render.RenderCullingModel.sample(key, chance.asNumber());
    }

    private boolean eligible(String blockId, double distance) {
        if (!isEnabled() || !(distance > 0.0) || distance > this.distance.asNumber()) {
            return false;
        }
        if (blockId == null || !blockId.toLowerCase(Locale.ROOT).contains("spawner")) {
            return false;
        }
        return true;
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

    /** Returns the effective ARGB color for a spawner distance. */
    public int colorFor(double spawnerDistance) {
        int base;
        if (colorMode.asMode() == COLOR_RAINBOW) {
            base = 0xFF000000 | rainbow(spawnerDistance * 0.05);
        } else {
            base = color.asColor();
        }
        if (fade.asBool()) {
            double clamped = Math.max(0.0, Math.min(1.0,
                    spawnerDistance / distance.asNumber()));
            return ColorUtil.multiplyAlpha(base, (float) (1.0 - clamped * 0.75));
        }
        return base;
    }

    /** Returns whether mob types should be shown for matching spawners. */
    public boolean showMobTypes() {
        return mobTypes.asBool();
    }

    /** Returns the maximum number of rendered spawner markers. */
    public int limit() {
        return limit.asInt();
    }

    /** Returns whether distance labels are shown. */
    public boolean showDistance() {
        return showDistance.asBool();
    }

    /** Returns the outline/tracer width in pixels. */
    public float lineWidth() {
        return (float) width.asNumber();
    }

    /** Returns whether distance fading is enabled. */
    public boolean fade() {
        return fade.asBool();
    }

    /** Returns whether found spawners trigger a chat alert. */
    public boolean alert() {
        return alert.asBool();
    }

    /** Returns the active color mode name. */
    public String colorModeName() {
        return colorMode.asModeName();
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
