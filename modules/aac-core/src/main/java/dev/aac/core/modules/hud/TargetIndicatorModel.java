package dev.aac.core.modules.hud;

/** Builds a single target indicator line from display settings and target values. */
public final class TargetIndicatorModel {
    private boolean showHealth = true;
    private boolean showDistance = true;
    private boolean showDirection = true;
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

    public double scale() {
        return scale;
    }

    /** Builds an immutable target indicator from the supplied values. */
    public Indicator build(String name, double health, double distance, double angleDeg) {
        String visibleName = name == null || name.trim().length() == 0 ? "Unknown" : name;
        double normalizedAngle = normalizeAngle(angleDeg);
        String line = visibleName;
        if (showHealth) {
            line += " " + HudFormats.formatHealth(health) + "hp";
        }
        if (showDistance) {
            line += " " + HudFormats.formatDistance(distance);
        }
        if (showDirection) {
            line += " [" + Math.round(normalizedAngle) + "\u00B0]";
        }
        return new Indicator(visibleName, health, distance, normalizedAngle, line);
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
