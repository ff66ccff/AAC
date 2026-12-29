package dev.aac.core.modules.combat;

import java.util.List;

/** Selects a nearby target while optionally keeping the current target sticky. */
public final class TargetSwitchModel {
    private int stickyTicks = 8;
    private double switchMargin = 1.0;
    private long lastSwitchTick = Long.MIN_VALUE / 2;

    /** Sets the number of ticks for which a comparable current target is retained. */
    public void setStickyTicks(int ticks) {
        stickyTicks = clamp(ticks, 0, 100);
    }

    /** Sets the minimum distance advantage required for a target switch. */
    public void setSwitchMargin(double margin) {
        if (Double.isNaN(margin)) {
            switchMargin = 0.0;
        } else {
            switchMargin = Math.max(0.0, Math.min(10.0, margin));
        }
    }

    /** Selects the best valid candidate, retaining a comparable current target when sticky. */
    public String select(String currentId, double currentDistance, List<String> candidateIds,
                         List<Double> candidateDistances, long tick) {
        if (candidateIds == null || candidateDistances == null
                || candidateIds.size() != candidateDistances.size() || candidateIds.isEmpty()) {
            return currentId;
        }

        String bestId = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        boolean currentPresent = false;
        for (int i = 0; i < candidateIds.size(); i++) {
            String id = candidateIds.get(i);
            Double boxedDistance = candidateDistances.get(i);
            if (id == null || id.trim().isEmpty() || boxedDistance == null) {
                continue;
            }
            double distance = boxedDistance.doubleValue();
            if (!Double.isFinite(distance) || distance < 0.0) {
                continue;
            }
            if (id.equals(currentId)) {
                currentPresent = true;
            }
            if (bestId == null || distance < bestDistance) {
                bestId = id;
                bestDistance = distance;
            }
        }

        if (bestId == null) {
            return currentId;
        }
        if (currentPresent && currentId != null
                && currentDistance <= bestDistance + switchMargin
                && tick - lastSwitchTick < stickyTicks) {
            return currentId;
        }
        if (!bestId.equals(currentId)) {
            lastSwitchTick = tick;
        }
        return bestId;
    }

    /** Clears the remembered switch time. */
    public void reset() {
        lastSwitchTick = Long.MIN_VALUE / 2;
    }

    private static int clamp(int value, int minimum, int maximum) {
        return value < minimum ? minimum : (value > maximum ? maximum : value);
    }
}
