package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

import java.util.Locale;

/** Configures projectile ESP rendering and filters projectiles by type and distance. */
public final class ProjectilesModule extends AacModule {
    private static final int COLOR_STATIC = 0;
    private static final int COLOR_RAINBOW = 1;
    private static final int COLOR_TYPE = 2;

    private final Setting mode = add(Setting.mode("mode", 0, "BOX", "LINE", "BOTH"));
    private final Setting distance = add(Setting.number("distance", 48.0, 8.0, 128.0, 8.0));
    private final Setting color = add(Setting.color("color", 0xFFFFAA00));
    private final Setting arrows = add(Setting.bool("arrows", true));
    private final Setting throwables = add(Setting.bool("throwables", true));
    private final Setting pearls = add(Setting.bool("pearls", true));
    private final Setting fireballs = add(Setting.bool("fireballs", false));
    private final Setting tridents = add(Setting.bool("tridents", false));
    private final Setting limit = add(Setting.number("limit", 64.0, 1.0, 256.0, 1.0));
    private final Setting fade = add(Setting.bool("fade", false));
    private final Setting throughWalls = add(Setting.bool("through_walls", true));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_STATIC,
            "STATIC", "RAINBOW", "TYPE"));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "projectiles";
    }

    /** Returns whether the named projectile should be drawn at the given distance. */
    public boolean shouldDraw(String entityName, double entityDistance) {
        if (!isEnabled() || entityName == null || entityDistance <= 0.0
                || entityDistance > distance.asNumber()) {
            return false;
        }
        String name = entityName.toLowerCase(Locale.ROOT);
        if (name.contains("arrow")) {
            return arrows.asBool();
        }
        if (name.contains("snowball") || name.contains("egg")) {
            return throwables.asBool();
        }
        if (name.contains("pearl")) {
            return pearls.asBool();
        }
        if (name.contains("fireball")) {
            return fireballs.asBool();
        }
        if (name.contains("trident")) {
            return tridents.asBool();
        }
        return false;
    }

    /** Returns the configured ARGB color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the effective ARGB color for a projectile type and distance. */
    public int colorFor(String entityName, double entityDistance) {
        int base;
        if (colorMode.asMode() == COLOR_RAINBOW) {
            base = 0xFF000000 | rainbow(entityDistance * 0.05);
        } else if (colorMode.asMode() == COLOR_TYPE) {
            base = typeColor(entityName);
        } else {
            base = color.asColor();
        }
        if (fade.asBool()) {
            double clamped = Math.max(0.0, Math.min(1.0, entityDistance / distance.asNumber()));
            return ColorUtil.multiplyAlpha(base, (float) (1.0 - clamped * 0.75));
        }
        return base;
    }

    /** Returns whether the selected mode includes a box. */
    public boolean drawBox() {
        String selected = mode.asModeName();
        return "BOX".equals(selected) || "BOTH".equals(selected);
    }

    /** Returns whether the selected mode includes a line. */
    public boolean drawLine() {
        String selected = mode.asModeName();
        return "LINE".equals(selected) || "BOTH".equals(selected);
    }

    /** Returns the maximum number of projectile markers. */
    public int limit() {
        return limit.asInt();
    }

    /** Returns whether distance alpha fading is enabled. */
    public boolean fade() {
        return fade.asBool();
    }

    /** Returns whether projectile markers ignore occlusion. */
    public boolean throughWalls() {
        return throughWalls.asBool();
    }

    /** Returns the active color mode name. */
    public String colorModeName() {
        return colorMode.asModeName();
    }

    private int typeColor(String entityName) {
        String name = entityName == null ? "" : entityName.toLowerCase(Locale.ROOT);
        if (name.contains("arrow")) {
            return 0xFFFFAA00;
        }
        if (name.contains("pearl")) {
            return 0xFF00E5FF;
        }
        if (name.contains("fireball")) {
            return 0xFFFF5500;
        }
        if (name.contains("trident")) {
            return 0xFF00FFAA;
        }
        if (name.contains("snowball") || name.contains("egg")) {
            return 0xFFFFFFFF;
        }
        return color.asColor();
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
