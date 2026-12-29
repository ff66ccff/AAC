package dev.aac.core.modules.render;

/** Pure helpers for player look vectors and positions. */
public final class LookVectorModel {
    private LookVectorModel() {
    }

    /**
     * Returns the unit look vector using the Minecraft convention: yaw 0 faces +Z, yaw 90
     * faces -X, and positive pitch looks down, matching {@link CameraMath#lookVector(float, float)}.
     */
    public static double[] look(float yawDegrees, float pitchDegrees) {
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(pitchDegrees);
        double cosPitch = Math.cos(pitch);
        return new double[] {
                -Math.sin(yaw) * cosPitch,
                -Math.sin(pitch),
                Math.cos(yaw) * cosPitch
        };
    }

    /** Adds two vectors, treating either null vector as zero. */
    public static double[] add(double[] a, double[] b) {
        if (a == null || b == null) {
            return new double[] {0.0, 0.0, 0.0};
        }
        return new double[] {component(a, 0) + component(b, 0),
                component(a, 1) + component(b, 1), component(a, 2) + component(b, 2)};
    }

    /** Scales a vector, treating null as zero. */
    public static double[] scale(double[] v, double f) {
        if (v == null) {
            return new double[] {0.0, 0.0, 0.0};
        }
        return new double[] {component(v, 0) * f, component(v, 1) * f, component(v, 2) * f};
    }

    /** Returns the Euclidean distance between two points. */
    public static double distance(double x1, double y1, double z1,
                                  double x2, double y2, double z2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Returns the player's eye position; crouching eye height is 1.54, standing is 1.62. */
    public static double[] eyePos(double playerX, double playerY, double playerZ, boolean sneaking) {
        return new double[] {playerX, playerY + (sneaking ? 1.54 : 1.62), playerZ};
    }

    private static double component(double[] vector, int index) {
        return vector.length > index ? vector[index] : 0.0;
    }
}
