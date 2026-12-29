package dev.aac.core.human;

/** Pure horizontal movement math using the Minecraft 1.8 yaw convention. */
public final class StrafeMath {

    private StrafeMath() {}

    /**
     * Applies ground or generic horizontal acceleration.
     *
     * <p>The input is rotated with yaw in degrees. The world direction is
     * {@code dirX = -forward * sin(yaw) + strafe * cos(yaw)} and
     * {@code dirZ = forward * cos(yaw) + strafe * sin(yaw)}. Input longer than
     * one is normalized, so diagonal input does not add extra speed. Yaw zero
     * points forward along positive Z, and yaw 90 points forward along negative
     * X, matching {@code CameraMath.lookVector}.</p>
     *
     * @param motionX current horizontal X motion
     * @param motionZ current horizontal Z motion
     * @param forward forward input
     * @param strafe right input
     * @param yaw view yaw in degrees
     * @param friction multiplier applied to existing motion
     * @param acceleration amount added in the input direction
     * @return two-element array {@code {newMotionX, newMotionZ}}
     */
    public static double[] accelerate(double motionX, double motionZ, double forward, double strafe,
                                      float yaw, double friction, double acceleration) {
        double inputLength = Math.sqrt(forward * forward + strafe * strafe);
        double inputScale = inputLength > 1.0 ? 1.0 / inputLength : 1.0;
        double yawRad = Math.toRadians(yaw);
        double sin = Math.sin(yawRad);
        double cos = Math.cos(yawRad);
        double dirX = (-forward * sin + strafe * cos) * inputScale;
        double dirZ = (forward * cos + strafe * sin) * inputScale;
        return new double[] {
                motionX * friction + dirX * acceleration,
                motionZ * friction + dirZ * acceleration
        };
    }

    /**
     * Applies air acceleration and caps the resulting horizontal speed.
     *
     * <p>This uses friction {@code 0.91} and acceleration {@code 0.02}, then
     * scales both motion components together when their horizontal speed is
     * above {@code speedCap}.</p>
     *
     * @param motionX current horizontal X motion
     * @param motionZ current horizontal Z motion
     * @param forward forward input
     * @param strafe right input
     * @param yaw view yaw in degrees
     * @param speedCap maximum horizontal speed
     * @return two-element array {@code {newMotionX, newMotionZ}}
     */
    public static double[] airAccelerate(double motionX, double motionZ, double forward, double strafe,
                                         float yaw, double speedCap) {
        double[] result = accelerate(motionX, motionZ, forward, strafe, yaw, 0.91, 0.02);
        double speed = Math.sqrt(result[0] * result[0] + result[1] * result[1]);
        double cap = Math.max(0.0, speedCap);
        if (speed > cap && speed > 0.0) {
            double scale = cap / speed;
            result[0] *= scale;
            result[1] *= scale;
        }
        return result;
    }
}
