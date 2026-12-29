package dev.aac.core.modules.hud;

/** Calculates a simple dynamic crosshair spread and its horizontal line offsets. */
public final class CrosshairSpreadModel {
    private double base = 4.0;
    private double moveFactor = 1.5;
    private double attackPenalty = 3.0;
    private double max = 24.0;

    /** Sets the base spread, clamped to [0, 20]. */
    public void setBase(double value) {
        base = clamp(value, 0.0, 20.0);
    }

    /** Sets the movement spread factor, clamped to [0, 10]. */
    public void setMoveFactor(double value) {
        moveFactor = clamp(value, 0.0, 10.0);
    }

    /** Sets the attack spread penalty, clamped to [0, 20]. */
    public void setAttackPenalty(double value) {
        attackPenalty = clamp(value, 0.0, 20.0);
    }

    /** Sets the maximum spread, clamped to [1, 64]. */
    public void setMax(double value) {
        max = clamp(value, 1.0, 64.0);
    }

    /** Calculates spread from movement, sneaking, and attack cooldown state. */
    public double spread(boolean moving, boolean sneaking, int attackCooldownTicks) {
        double result = base;
        if (moving) {
            result += sneaking ? moveFactor * 0.5 : moveFactor;
        }
        if (attackCooldownTicks > 0) {
            double cooldown = Math.min(1.0, attackCooldownTicks / 10.0);
            result += attackPenalty * cooldown;
        }
        return Math.min(result, max);
    }

    /** Returns offsets for the two inner and two outer crosshair line endpoints. */
    public static double[] lineOffsets(double spread) {
        double gap = spread * 0.25;
        return new double[] { -spread, -gap, gap, spread };
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value) || value < min) {
            return min;
        }
        return value > max ? max : value;
    }
}
