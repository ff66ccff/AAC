package dev.aac.core.modules.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Filters and orders entity targets for render-facing features. */
public final class EntityFilterModel {
    /** Immutable entity data used by the filter model. */
    public static final class Target {
        public final String name;
        public final boolean player;
        public final double distance;
        public final double x;
        public final double y;
        public final double z;

        /** Creates a target, normalizing a missing name and negative distance. */
        public Target(String name, boolean player, double distance, double x, double y, double z) {
            this.name = name == null ? "" : name;
            this.player = player;
            this.distance = distance < 0.0 ? 0.0 : distance;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private double maxDistance = 64.0;
    private boolean playersOnly;
    private boolean sortByDistance = true;

    /** Sets the maximum accepted distance, clamped to [1, 256]. */
    public void setMaxDistance(double distance) {
        if (Double.isNaN(distance)) {
            maxDistance = 1.0;
        } else if (distance < 1.0) {
            maxDistance = 1.0;
        } else if (distance > 256.0) {
            maxDistance = 256.0;
        } else {
            maxDistance = distance;
        }
    }

    /** Sets whether non-player targets should be excluded. */
    public void setPlayersOnly(boolean value) {
        playersOnly = value;
    }

    /** Sets whether accepted targets should be ordered by distance. */
    public void setSortByDistance(boolean value) {
        sortByDistance = value;
    }

    /** Returns an immutable filtered copy, preserving input order for equal distances. */
    public List<Target> filter(List<Target> targets) {
        if (targets == null) {
            return Collections.emptyList();
        }
        List<Target> result = new ArrayList<Target>();
        for (Target target : targets) {
            if (target == null || target.distance > maxDistance
                    || (playersOnly && !target.player)) {
                continue;
            }
            result.add(target);
        }
        if (sortByDistance) {
            Collections.sort(result, new Comparator<Target>() {
                @Override
                public int compare(Target first, Target second) {
                    return Double.compare(first.distance, second.distance);
                }
            });
        }
        return Collections.unmodifiableList(result);
    }

    /** Counts non-null player targets in the supplied list. */
    public int countPlayers(List<Target> targets) {
        if (targets == null) {
            return 0;
        }
        int count = 0;
        for (Target target : targets) {
            if (target != null && target.player) {
                count++;
            }
        }
        return count;
    }

    /** Returns the nearest non-null target distance, or -1 when there are none. */
    public double nearestDistance(List<Target> targets) {
        if (targets == null) {
            return -1.0;
        }
        double nearest = 0.0;
        boolean found = false;
        for (Target target : targets) {
            if (target != null && (!found || target.distance < nearest)) {
                nearest = target.distance;
                found = true;
            }
        }
        return found ? nearest : -1.0;
    }
}
