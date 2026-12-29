package dev.aac.core.render;

import java.util.ArrayList;
import java.util.List;

/** Simulates the simplified flight of an arrow. */
public final class ProjectileModel {
    private ProjectileModel() {
    }

    /**
     * Returns the arrow positions after up to {@code maxTicks} simulation steps.
     * Each step first updates position with {@code x += vx * step},
     * {@code y += vy * step}, and {@code z += vz * step}. It then updates
     * velocity using {@code drag = pow(0.99, 20 * step)},
     * {@code vx *= drag}, {@code vz *= drag}, and
     * {@code vy = vy * drag - 0.05 * (20 * step)}. The gravity term is
     * -0.05 per game tick and the drag is applied once per game tick. The
     * returned array contains flattened {@code {x, y, z}} points and has at
     * most {@code maxTicks * 3} values. Simulation stops before recording a
     * point when its y coordinate is below -64.
     *
     * @param x initial x coordinate
     * @param y initial y coordinate
     * @param z initial z coordinate
     * @param vx initial x velocity
     * @param vy initial y velocity
     * @param vz initial z velocity
     * @param maxTicks maximum number of simulation steps
     * @param step step length in seconds
     * @return flattened position points, or an empty array for invalid limits
     */
    public static double[] arrow(double x, double y, double z, double vx, double vy,
            double vz, int maxTicks, double step) {
        if (maxTicks <= 0 || !finite(step) || step <= 0.0D) {
            return new double[0];
        }

        double drag = Math.pow(0.99D, 20.0D * step);
        List<Double> values = new ArrayList<Double>();
        for (int tick = 0; tick < maxTicks; tick++) {
            x += vx * step;
            y += vy * step;
            z += vz * step;
            if (y < -64.0D) {
                break;
            }

            values.add(Double.valueOf(x));
            values.add(Double.valueOf(y));
            values.add(Double.valueOf(z));

            vx *= drag;
            vy = vy * drag - 0.05D * (20.0D * step);
            vz *= drag;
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
