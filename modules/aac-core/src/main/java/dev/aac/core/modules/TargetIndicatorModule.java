package dev.aac.core.modules;

import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.TargetIndicatorModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Holds display settings for the target indicator. */
public final class TargetIndicatorModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting showHealth = add(Setting.bool("show_health", true));
    private final Setting showDistance = add(Setting.bool("show_distance", true));
    private final Setting showDirection = add(Setting.bool("show_direction", true));
    private final Setting showName = add(Setting.bool("show_name", true));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFFF5555));
    private final Setting colorMode = add(Setting.mode("color_mode", 0, "STATIC", "HEALTH", "RAINBOW"));
    private final Setting decimals = add(Setting.number("decimals", 1, 0, 3, 1));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 1, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
    private final TargetIndicatorModel model = new TargetIndicatorModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "target_indicator";
    }

    /** Returns the model synchronized with the current display settings. */
    public TargetIndicatorModel model() {
        model.setShowHealth(showHealth.asBool());
        model.setShowDistance(showDistance.asBool());
        model.setShowDirection(showDirection.asBool());
        model.setShowName(showName.asBool());
        model.setDecimals(decimals.asInt());
        model.setScale(scale.asNumber());
        return model;
    }

    /** Returns the configured ARGB indicator color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the selected color mode name. */
    public String colorMode() {
        return colorMode.asModeName();
    }

    /** Resolves a display color for the given remaining health ratio. */
    public int resolvedColor(double healthRatio) {
        String mode = colorMode.asModeName();
        if ("HEALTH".equals(mode)) {
            if (healthRatio >= 0.5) {
                return 0xFF6FCF97;
            }
            if (healthRatio >= 0.2) {
                return 0xFFF2C94C;
            }
            return 0xFFEB5757;
        }
        if ("RAINBOW".equals(mode)) {
            double phase = (System.currentTimeMillis() % 4000L) / 4000.0 * Math.PI * 2.0;
            int r = (int) Math.round(127.0 + 128.0 * Math.sin(phase));
            int g = (int) Math.round(127.0 + 128.0 * Math.sin(phase + 2.0943951));
            int b = (int) Math.round(127.0 + 128.0 * Math.sin(phase + 4.1887902));
            return dev.aac.core.util.ColorUtil.argb(255, r, g, b);
        }
        return color.asColor();
    }

    public boolean showName() {
        return showName.asBool();
    }

    public double scale() {
        return scale.asNumber();
    }

    public int decimals() {
        return decimals.asInt();
    }

    public boolean showBackground() {
        return background.asBool();
    }

    public boolean showShadow() {
        return shadow.asBool();
    }

    public HudLayout.Anchor anchor() {
        return HudLayout.Anchor.valueOf(anchor.asModeName());
    }

    public int offsetX() {
        return offsetX.asInt();
    }

    public int offsetY() {
        return offsetY.asInt();
    }
}
