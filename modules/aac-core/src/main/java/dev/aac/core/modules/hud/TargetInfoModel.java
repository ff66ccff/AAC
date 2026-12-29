package dev.aac.core.modules.hud;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** Stores target combat statistics and exposes them as HUD data. */
public final class TargetInfoModel {
    private static final long ONE_SECOND_NANOS = 1000000000L;

    private boolean showHealth = true;
    private boolean showArmor = true;
    private boolean showDistance = true;
    private boolean showCps = true;
    private double scale = 1.0;

    private boolean active;
    private String targetName;
    private int hits;
    private int combo;
    private int takenHits;
    private long lastHitNano = Long.MIN_VALUE;
    private double targetHealth = Double.NaN;
    private final Deque<Long> hitTimes = new ArrayDeque<Long>();

    public void setShowHealth(boolean value) {
        showHealth = value;
    }

    public void setShowArmor(boolean value) {
        showArmor = value;
    }

    public void setShowDistance(boolean value) {
        showDistance = value;
    }

    public void setShowCps(boolean value) {
        showCps = value;
    }

    /** Sets the display scale, clamped to the supported range. */
    public void setScale(double value) {
        if (Double.isNaN(value)) {
            scale = 1.0;
        } else if (value < 0.5) {
            scale = 0.5;
        } else if (value > 2.0) {
            scale = 2.0;
        } else {
            scale = value;
        }
    }

    public boolean showHealth() {
        return showHealth;
    }

    public boolean showArmor() {
        return showArmor;
    }

    public boolean showDistance() {
        return showDistance;
    }

    public boolean showCps() {
        return showCps;
    }

    public double scale() {
        return scale;
    }

    /** Begins observing a target, retaining statistics when its name is unchanged. */
    public void begin(String name) {
        if (active && sameName(targetName, name)) {
            return;
        }
        active = true;
        targetName = name;
        clearStatistics();
    }

    /** Records a hit and updates the combo and one-second CPS window. */
    public void onHit(long nanoTime) {
        if (!active) {
            return;
        }
        hits++;
        if (lastHitNano != Long.MIN_VALUE
                && nanoTime >= lastHitNano
                && nanoTime - lastHitNano <= ONE_SECOND_NANOS) {
            combo++;
        } else {
            combo = 1;
        }
        lastHitNano = nanoTime;
        hitTimes.addLast(Long.valueOf(nanoTime));
        trimHits(nanoTime);
    }

    /** Records damage received from the current target. */
    public void onTakenDamage(long nanoTime) {
        if (active) {
            takenHits++;
        }
    }

    /** Ends the current target observation. */
    public void end() {
        active = false;
        targetName = null;
        clearStatistics();
    }

    /** Returns an immutable point-in-time copy of the current target state. */
    public Snapshot snapshot(long nanoTime) {
        if (!active) {
            return new Snapshot(null, 0, 0, 0, 0.0);
        }
        trimHits(nanoTime);
        return new Snapshot(targetName, hits, combo, takenHits, (double) hitTimes.size());
    }

    /** Builds the visible lines for a snapshot using the current display settings. */
    public List<String> lines(Snapshot snapshot) {
        List<String> result = new ArrayList<String>();
        if (snapshot == null || snapshot.name == null) {
            result.add("No target");
            return result;
        }

        result.add("Target: " + snapshot.name);
        if (showHealth) {
            result.add(Double.isNaN(targetHealth)
                    ? "Health: --"
                    : String.format(Locale.ROOT, "Health: %.1f", targetHealth));
        }
        result.add("Hits: " + snapshot.hits);
        result.add("Combo: " + snapshot.combo);
        if (showCps) {
            result.add(String.format(Locale.ROOT, "CPS: %.1f", snapshot.cps));
        }
        if (showArmor) {
            result.add("Armor: --");
        }
        if (showDistance) {
            result.add("Distance: --");
        }
        result.add("Taken: " + snapshot.takenHits);
        return result;
    }

    /** Sets the current target health; NaN clears the externally supplied value. */
    public void setTargetHealth(double hp) {
        targetHealth = hp;
    }

    private void clearStatistics() {
        hits = 0;
        combo = 0;
        takenHits = 0;
        lastHitNano = Long.MIN_VALUE;
        targetHealth = Double.NaN;
        hitTimes.clear();
    }

    private void trimHits(long nanoTime) {
        while (!hitTimes.isEmpty()) {
            long age = nanoTime - hitTimes.peekFirst().longValue();
            if (age > ONE_SECOND_NANOS) {
                hitTimes.removeFirst();
            } else {
                break;
            }
        }
    }

    private static boolean sameName(String first, String second) {
        return first == null ? second == null : first.equals(second);
    }

    /** An immutable target statistics snapshot. */
    public static final class Snapshot {
        public final String name;
        public final int hits;
        public final int combo;
        public final int takenHits;
        public final double cps;

        private Snapshot(String name, int hits, int combo, int takenHits, double cps) {
            this.name = name;
            this.hits = hits;
            this.combo = combo;
            this.takenHits = takenHits;
            this.cps = cps;
        }
    }
}

