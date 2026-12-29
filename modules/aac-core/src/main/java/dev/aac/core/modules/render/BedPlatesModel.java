package dev.aac.core.modules.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Counts nearby defense materials and formats bed plate labels. */
public final class BedPlatesModel {
    private BedPlatesModel() {
    }

    /** Position and half of a bed block. */
    public static final class Bed {
        public final int x;
        public final int y;
        public final int z;
        public final boolean foot;

        public Bed(int x, int y, int z, boolean foot) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.foot = foot;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Bed)) {
                return false;
            }
            Bed bed = (Bed) other;
            return x == bed.x && y == bed.y && z == bed.z && foot == bed.foot;
        }

        @Override
        public int hashCode() {
            return 31 * (31 * (31 * x + y) + z) + (foot ? 1 : 0);
        }
    }

    /** Material counts for one bed. */
    public static final class Defense {
        public final Bed bed;
        public final int obsidian;
        public final int wood;
        public final int endStone;
        public final int wool;
        public final int other;

        public Defense(Bed bed, int obsidian, int wood, int endStone, int wool, int other) {
            this.bed = bed;
            this.obsidian = obsidian;
            this.wood = wood;
            this.endStone = endStone;
            this.wool = wool;
            this.other = other;
        }

        /** Returns the number of blocks across all material categories. */
        public int total() {
            return obsidian + wood + endStone + wool + other;
        }
    }

    /** Counts the shared block list once and returns defenses in bed order. */
    public static List<Defense> analyze(List<Bed> beds, List<String> nearbyBlockNames) {
        if (beds == null || beds.isEmpty()) {
            return Collections.emptyList();
        }
        int obsidian = 0;
        int wood = 0;
        int endStone = 0;
        int wool = 0;
        int other = 0;
        if (nearbyBlockNames != null) {
            for (String name : nearbyBlockNames) {
                if (name == null) {
                    other++;
                } else if (name.contains("obsidian")) {
                    obsidian++;
                } else if (name.contains("planks") || name.contains("log")) {
                    wood++;
                } else if (name.contains("end_stone")) {
                    endStone++;
                } else if (name.contains("wool")) {
                    wool++;
                } else {
                    other++;
                }
            }
        }

        List<Defense> defenses = new ArrayList<Defense>(beds.size());
        for (Bed bed : beds) {
            if (bed != null) {
                defenses.add(new Defense(bed, obsidian, wood, endStone, wool, other));
            }
        }
        return defenses;
    }

    /** Formats the bed coordinates and material counts for display. */
    public static String summary(Defense d) {
        Bed bed = d.bed;
        return (bed.foot ? "[foot] " : "") + "bed@" + bed.x + "," + bed.y + "," + bed.z
                + ": obs=" + d.obsidian + " wood=" + d.wood + " end=" + d.endStone
                + " wool=" + d.wool + " other=" + d.other;
    }
}
