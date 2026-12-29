package dev.aac.core.modules;

import dev.aac.core.modules.render.TrajectoryModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures projectile trajectory sampling and its render style. */
public final class TrajectoriesModule extends AacModule {
    private static final int MODE_LINE = 0;
    private static final int MODE_DOTS = 1;
    private static final int MODE_LINE_DOTS = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_LINE, "LINE", "DOTS", "LINE_DOTS"));
    private final Setting maxTicks = add(Setting.number("max_ticks", 80.0, 20.0, 200.0, 10.0));
    private final Setting step = add(Setting.number("step", 0.05, 0.01, 0.2, 0.01));
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", true));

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
}
