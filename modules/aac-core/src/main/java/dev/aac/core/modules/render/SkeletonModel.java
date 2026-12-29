package dev.aac.core.modules.render;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Pure geometry and colors for a standing humanoid skeleton. */
public final class SkeletonModel {
    private SkeletonModel() {
    }

    /** A named line segment with two world-space endpoints. */
    public static final class Bone {
        public final String name;
        public final float x1, y1, z1, x2, y2, z2;

        /** Creates a bone from its start and end coordinates. */
        public Bone(String name, float x1, float y1, float z1, float x2, float y2, float z2) {
            this.name = name;
            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
            this.x2 = x2;
            this.y2 = y2;
            this.z2 = z2;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof Bone)) {
                return false;
            }
            Bone other = (Bone) obj;
            return Objects.equals(name, other.name)
                    && Float.compare(x1, other.x1) == 0
                    && Float.compare(y1, other.y1) == 0
                    && Float.compare(z1, other.z1) == 0
                    && Float.compare(x2, other.x2) == 0
                    && Float.compare(y2, other.y2) == 0
                    && Float.compare(z2, other.z2) == 0;
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, x1, y1, z1, x2, y2, z2);
        }
    }

    /**
     * Returns six immutable segments centered between the feet at (x, y, z).
     * Left points toward negative X. Non-positive heights default to 1.8.
     */
    public static List<Bone> humanoid(double x, double y, double z, double height) {
        double h = height <= 0.0 ? 1.8 : height;
        float center = (float) x;
        float depth = (float) z;
        float hip = (float) (y + 0.5 * h);
        float shoulder = (float) (y + 0.72 * h);
        float hand = (float) (y + 0.37 * h);
        double reach = 0.35 * h;
        double stance = 0.12 * h;

        return Collections.unmodifiableList(Arrays.asList(
                new Bone("spine", center, hip, depth, center, (float) (y + 0.75 * h), depth),
                new Bone("left_arm", center, shoulder, depth, (float) (x - reach), hand, depth),
                new Bone("right_arm", center, shoulder, depth, (float) (x + reach), hand, depth),
                new Bone("left_leg", center, hip, depth, (float) (x - stance), (float) y, depth),
                new Bone("right_leg", center, hip, depth, (float) (x + stance), (float) y, depth),
                new Bone("head", center, (float) (y + 0.78 * h), depth, center, (float) (y + h), depth)
        ));
    }

    /** Returns one packed ARGB color in a fresh array, defaulting to white. */
    public static int[] boneColor(String boneName) {
        if ("head".equals(boneName)) {
            return new int[] {0xFFFF5555};
        }
        if ("spine".equals(boneName)) {
            return new int[] {0xFFFFAA00};
        }
        if ("left_arm".equals(boneName) || "right_arm".equals(boneName)) {
            return new int[] {0xFF55FF55};
        }
        if ("left_leg".equals(boneName) || "right_leg".equals(boneName)) {
            return new int[] {0xFF5599FF};
        }
        return new int[] {0xFFFFFFFF};
    }
}
