package dev.aac.core.modules.movement;

/** Models fall damage using the Minecraft 1.8.9 distance rule. */
public final class FallDamageModel {
    private FallDamageModel() {
    }

    /** Returns the damage points caused by a fall of the given distance. */
    public static int damageForFall(double fallDistance) {
        if (Double.isNaN(fallDistance) || fallDistance < 0.0 || fallDistance <= 3.0) {
            return 0;
        }
        return (int) Math.ceil(fallDistance - 3.0);
    }

    /** Returns whether a fall is lethal at the given health. */
    public static boolean lethal(double fallDistance, double health) {
        if (health <= 0.0) {
            return true;
        }
        if (fallDistance <= 3.0) {
            return false;
        }
        return damageForFall(fallDistance) >= health;
    }

    /** Returns the greatest integer damage that leaves the given health above zero. */
    public static int maxSafeDamage(double health) {
        if (health <= 0.0) {
            return 0;
        }
        return Math.max(0, (int) Math.ceil(health) - 1);
    }

    /** Returns the distance boundary that causes at most the given integer damage. */
    public static double safeDistance(int maxSafeDamage) {
        return 3.0 + Math.max(0, maxSafeDamage);
    }

    /** Returns the greatest distance that remains nonlethal at the given health. */
    public static double safeFallDistance(double health) {
        if (health <= 0.0) {
            return 0.0;
        }
        return safeDistance(maxSafeDamage(health));
    }
}
