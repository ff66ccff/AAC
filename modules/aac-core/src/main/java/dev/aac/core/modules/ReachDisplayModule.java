package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.modules.hud.ReachDisplayModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Displays the latest attack reach measurement in the HUD. */
public final class ReachDisplayModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting showSeconds = add(Setting.bool("show_seconds", true));
    private final Setting showLabel = add(Setting.bool("show_label", true));
    private final Setting decimals = add(Setting.number("decimals", 2, 0, 4, 1));
    private final Setting fadeSeconds = add(Setting.number("fade_seconds", 2.0, 0.5, 10.0, 0.5));
    private final Setting scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFFFFFFF));
    private final Setting colorMode = add(Setting.mode("color_mode", 0, "STATIC", "DISTANCE"));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 0, ANCHORS));
    private final Setting offsetX = add(Setting.number("offset_x", 0, -500, 500, 1));
    private final Setting offsetY = add(Setting.number("offset_y", 0, -500, 500, 1));
    private final Setting fontSize = add(Setting.number("font_size", 10, 8, 24, 1));
    private final ReachDisplayModel delegate = new ReachDisplayModel();

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "reach_display";
    }

    /** Returns the current reach line, or an empty string while disabled. */
    public String line(long nanoTime) {
        if (!isEnabled()) {
            return "";
        }
        delegate.setShowSeconds(showSeconds.asBool());
        delegate.setShowLabel(showLabel.asBool());
        delegate.setDecimals(decimals.asInt());
        delegate.setFadeSeconds(fadeSeconds.asNumber());
        delegate.tick(nanoTime);
        return delegate.line(nanoTime);
    }

    @Override
    public void onAttack(GameApi game) {
        if (!isEnabled() || game == null) return;
        double squared = game.targetDistanceSq();
        if (Double.isFinite(squared) && squared > 0.0) {
            onAttack(Math.sqrt(squared), System.nanoTime());
        }
    }

    @Override
    public void onWorldLeave(GameApi game) {
        delegate.reset();
    }

    @Override
    protected void onDisable() {
        delegate.reset();
    }

    /** Color of the last measurement after line() applies expiry. */
    public int displayColor() {
        return resolvedColor(delegate.distance());
    }

    /** Records an attack reach measurement. */
    public void onAttack(double distance, long nanoTime) {
        delegate.onAttack(distance, nanoTime);
    }

    /** Returns the configured ARGB text color. */
    public int color() {
        return color.asColor();
    }

    /** Resolves the display color for a measured reach distance. */
    public int resolvedColor(double distance) {
        if ("DISTANCE".equals(colorMode.asModeName()) && distance >= 3.0) {
            return 0xFFFF5555;
        }
        return color.asColor();
    }

    public boolean showSeconds() {
        return showSeconds.asBool();
    }

    public boolean showLabel() {
        return showLabel.asBool();
    }

    public int decimals() {
        return decimals.asInt();
    }

    public double fadeSeconds() {
        return fadeSeconds.asNumber();
    }

    public double scale() {
        return scale.asNumber();
    }

    public String colorMode() {
        return colorMode.asModeName();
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

    public int fontSize() {
        return fontSize.asInt();
    }
}
