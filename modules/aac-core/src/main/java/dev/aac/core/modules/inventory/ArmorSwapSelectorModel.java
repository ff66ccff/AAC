package dev.aac.core.modules.inventory;

import java.util.List;

/** Selects the best eligible armor inventory slot without game-specific dependencies. */
public final class ArmorSwapSelectorModel {
    private ArmorSwapSelectorModel() {
    }

    /** Plain armor candidate data used by the selector. */
    public static final class Candidate {
        public final int slotIndex;
        public final String slotType;
        public final double protection;
        public final int durability;
        public final int maxDurability;

        public Candidate(int slotIndex, String slotType, double protection, int durability,
                         int maxDurability) {
            this.slotIndex = slotIndex;
            this.slotType = slotType == null ? "" : slotType;
            this.protection = protection < 0.0D ? 0.0D : protection;
            this.durability = Math.max(0, durability);
            this.maxDurability = Math.max(0, maxDurability);
        }

        private int durabilityPercent() {
            if (maxDurability <= 0) {
                return 100;
            }
            return (int) (((long) durability * 100L) / maxDurability);
        }
    }

    /** Returns the best eligible slot, preserving the current slot when it remains eligible. */
    public static int select(List<Candidate> candidates, String slotType, int minDurabilityPercent,
                             int currentSlotIndex) {
        if (candidates == null || candidates.isEmpty() || slotType == null) {
            return -1;
        }
        int minimum = Math.max(0, Math.min(100, minDurabilityPercent));
        Candidate best = null;
        for (Candidate candidate : candidates) {
            if (candidate == null || !candidate.slotType.equalsIgnoreCase(slotType)
                    || candidate.durabilityPercent() < minimum) {
                continue;
            }
            if (candidate.slotIndex == currentSlotIndex) {
                return currentSlotIndex;
            }
            if (best == null || isBetter(candidate, best)) {
                best = candidate;
            }
        }
        return best == null ? -1 : best.slotIndex;
    }

    /** Returns the combined protection and durability score, or zero for null. */
    public static double score(Candidate candidate) {
        if (candidate == null) {
            return 0.0D;
        }
        return candidate.protection + candidate.durabilityPercent() / 100.0D;
    }

    private static boolean isBetter(Candidate candidate, Candidate current) {
        if (candidate.protection != current.protection) {
            return candidate.protection > current.protection;
        }
        int candidatePercent = candidate.durabilityPercent();
        int currentPercent = current.durabilityPercent();
        if (candidatePercent != currentPercent) {
            return candidatePercent > currentPercent;
        }
        return candidate.slotIndex < current.slotIndex;
    }
}
