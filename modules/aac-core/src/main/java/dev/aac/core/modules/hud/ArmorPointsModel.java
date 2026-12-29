package dev.aac.core.modules.hud;

/** Calculates approximate armor points and damage reduction for the HUD. */
public final class ArmorPointsModel {
    /** Display approximation for helmet, chestplate, leggings, and boots in that order. */
    public static final int[] POINTS = {2, 6, 5, 2};

    private ArmorPointsModel() {
    }

    /** Returns the approximate armor points for a slot, or zero for null. */
    public static int pointsFor(ArmorStatusModel.Slot slot) {
        if (slot == null) {
            return 0;
        }
        switch (slot) {
            case HELMET:
                return 2;
            case CHESTPLATE:
                return 6;
            case LEGGINGS:
                return 5;
            case BOOTS:
                return 2;
            default:
                return 0;
        }
    }

    /** Returns the points for equipped pieces with positive remaining durability. */
    public static int total(ArmorStatusModel model) {
        if (model == null) {
            return 0;
        }
        int result = 0;
        for (ArmorStatusModel.Slot slot : ArmorStatusModel.Slot.values()) {
            if (model.durability(slot) > 0) {
                result += pointsFor(slot);
            }
        }
        return result;
    }

    /** Returns the maximum approximate points for a complete armor set. */
    public static int maxTotal() {
        return 15;
    }

    /** Returns damage reduction percent at four percent per point, capped at eighty percent. */
    public static double armorReductionPercent(int points) {
        int bounded = Math.max(0, Math.min(20, points));
        return Math.min(80.0D, bounded * 4.0D);
    }

    /** Formats points and their corresponding damage reduction. */
    public static String format(int points) {
        return points + "/" + maxTotal() + " ("
                + (int) armorReductionPercent(points) + "%)";
    }
}
