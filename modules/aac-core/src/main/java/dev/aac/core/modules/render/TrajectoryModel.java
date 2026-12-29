package dev.aac.core.modules.render;

import java.util.ArrayList;
import java.util.List;

/** Samples a projectile trajectory with constant gravity. */
public final class TrajectoryModel {
    private TrajectoryModel() {
    }

    /** Returns at most maxTicks points, beginning with the supplied initial position. */
    public static double[] simulate(double x, double y, double z, double vx, double vy,
                                    double vz, double gravity, int maxTicks, double step) {
        if (maxTicks <= 0 || !finite(step) || step <= 0.0
                || !finite(x) || !finite(y) || !finite(z)
                || !finite(vx) || !finite(vy) || !finite(vz) || !finite(gravity)) {
            return new double[0];
        }

        double initialY = y;
        List<Double> values = new ArrayList<Double>();
        for (int tick = 0; tick < maxTicks; tick++) {
            values.add(Double.valueOf(x));
            values.add(Double.valueOf(y));
            values.add(Double.valueOf(z));
            if (tick + 1 >= maxTicks) {
                break;
            }
            x += vx * step;
            y += vy * step;
            z += vz * step;
            vy -= gravity * step;
            if (y < initialY - 256.0) {
                break;
            }
        }

        double[] result = new double[values.size()];
        for (int i = 0; i < values.size(); i++) {
            result[i] = values.get(i).doubleValue();
        }
        return result;
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
