package dev.aac.core.modules;

import dev.aac.core.modules.render.EspModel;
import dev.aac.core.modules.render.TrajectoryModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures projectile trajectory sampling and its render style. */
public final class TrajectoriesModule extends AacModule {
    private static final int MODE_LINE = 0;
    private static final int MODE_DOTS = 1;
    private static final int MODE_LINE_DOTS = 2;

    private static final int COLOR_STATIC = 0;
    private static final int COLOR_DISTANCE = 1;
    private static final int COLOR_RAINBOW = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_LINE, "LINE", "DOTS", "LINE_DOTS"));
    private final Setting maxTicks = add(Setting.number("max_ticks", 80.0, 20.0, 200.0, 10.0));
    private final Setting step = add(Setting.number("step", 0.05, 0.01, 0.2, 0.01));
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", true));
    private final Setting color = add(Setting.color("color", 0xFF66CCFF));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_STATIC,
            "STATIC", "DISTANCE", "RAINBOW"));
    private final Setting farColor = add(Setting.color("far_color", 0xFF0066FF)
            .visibleWhen(() -> colorMode.asMode() == COLOR_DISTANCE));
    private final Setting width = add(Setting.number("width", 2.0, 0.5, 5.0, 0.5));
    private final Setting showImpact = add(Setting.bool("show_impact", true));
    private final Setting distance = add(Setting.number("distance", 96.0, 16.0, 512.0, 8.0));
    private final Setting cullBehind = add(Setting.bool("cull_behind", false));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "trajectories";
    }

    /** Samples the configured trajectory while this module is enabled. */
    public double[] sample(double x, double y, double z, double vx, double vy, double vz,
                           double gravity) {
        if (!isEnabled()) {
            return new double[0];
        }
        return TrajectoryModel.simulate(x, y, z, vx, vy, vz, gravity,
                maxTicks.asInt(), step.asNumber());
    }

    /** Returns whether the selected render style includes a line. */
    public boolean drawLine() {
        return mode.asMode() == MODE_LINE || mode.asMode() == MODE_LINE_DOTS;
    }

    /** Returns whether the selected render style includes dots. */
    public boolean drawDots() {
        return mode.asMode() == MODE_DOTS || mode.asMode() == MODE_LINE_DOTS;
    }

    /** Returns the base trajectory color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the effective trajectory color for a sample distance. */
    public int colorFor(double sampleDistance) {
        switch (colorMode.asMode()) {
            case COLOR_DISTANCE:
                return EspModel.colorForDistance(sampleDistance, color.asColor(),
                        farColor.asColor(), distance.asNumber());
            case COLOR_RAINBOW:
                return 0xFF000000 | rainbow(sampleDistance * 0.05);
            default:
                return color.asColor();
        }
    }

    /** Returns the trajectory line width in pixels. */
    public float lineWidth() {
        return (float) width.asNumber();
    }

    /** Returns whether the impact point marker is shown. */
    public boolean showImpact() {
        return showImpact.asBool();
    }

    /** Returns the maximum render distance for a trajectory in blocks. */
    public double distance() {
        return distance.asNumber();
    }

    /** Returns whether trajectories behind the camera are culled. */
    public boolean cullBehind() {
        return cullBehind.asBool();
    }

    /** Returns whether the trajectory preview requires holding an item. */
    public boolean onlyWhileHolding() {
        return onlyWhileHolding.asBool();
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
