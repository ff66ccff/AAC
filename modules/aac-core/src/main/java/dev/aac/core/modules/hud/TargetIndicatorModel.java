package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds a single target indicator line from display settings and target values. */
public final class TargetIndicatorModel {
    private boolean showHealth = true;
    private boolean showDistance = true;
    private boolean showDirection = true;
    private boolean showName = true;
    private int decimals = 1;
    private double scale = 1.0;

    public void setShowHealth(boolean value) {
        showHealth = value;
    }

    public void setShowDistance(boolean value) {
        showDistance = value;
    }

    public void setShowDirection(boolean value) {
        showDirection = value;
    }

    public void setShowName(boolean value) {
        showName = value;
    }

    /** Sets decimal places used for health and distance values, clamped to 0..3. */
    public void setDecimals(int value) {
        decimals = Math.max(0, Math.min(3, value));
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

    public boolean showDistance() {
        return showDistance;
    }

    public boolean showDirection() {
        return showDirection;
    }

    public boolean showName() {
        return showName;
    }

    public int decimals() {
        return decimals;
    }

    public double scale() {
        return scale;
    }

    /** Builds an immutable target indicator from the supplied values. */
    public Indicator build(String name, double health, double distance, double angleDeg) {
        String visibleName = name == null || name.trim().length() == 0 ? "Unknown" : name;
        double normalizedAngle = normalizeAngle(angleDeg);
        List<String> parts = new ArrayList<String>(4);
        if (showName) {
            parts.add(visibleName);
        }
        if (showHealth) {
            parts.add(format(health) + "hp");
        }
        if (showDistance) {
            parts.add(format(distance) + "m");
        }
        if (showDirection) {
            parts.add("[" + Math.round(normalizedAngle) + "\u00B0]");
        }
        String line = join(parts);
        return new Indicator(visibleName, health, distance, normalizedAngle, line);
    }

    private String format(double value) {
        return String.format(Locale.ROOT, "%." + decimals + "f", Double.valueOf(value));
    }

    private static String join(List<String> parts) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                result.append(' ');
            }
            result.append(parts.get(i));
        }
        return result.toString();
    }

    private static double normalizeAngle(double angleDeg) {
        if (Double.isNaN(angleDeg) || Double.isInfinite(angleDeg)) {
            return 0.0;
        }
        double normalized = angleDeg % 360.0;
        if (normalized <= -180.0) {
            normalized += 360.0;
        } else if (normalized > 180.0) {
            normalized -= 360.0;
        }
        return normalized == 0.0 ? 0.0 : normalized;
    }

    /** Immutable values and rendered text for one target indicator. */
    public static final class Indicator {
        public final String name;
        public final double health;
        public final double distance;
        public final double angleDeg;
        public final String line;

        public Indicator(String name, double health, double distance, double angleDeg, String line) {
            this.name = name;
            this.health = health;
            this.distance = distance;
            this.angleDeg = angleDeg;
            this.line = line;
        }
    }
}
