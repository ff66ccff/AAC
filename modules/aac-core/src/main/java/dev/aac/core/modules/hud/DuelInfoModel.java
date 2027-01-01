package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Holds the names and health values displayed for the current duel. */
public final class DuelInfoModel {
    private String youName;
    private String enemyName;
    private double yourHealth = 20.0D;
    private double enemyHealth = 20.0D;
    private boolean showHealth = true;
    private boolean showNames = true;
    private boolean showTitle = true;
    private boolean showDifference;
    private boolean showBars;

    /** Starts a duel, replacing blank names with readable defaults. */
    public void begin(String youName, String enemyName) {
        this.youName = displayName(youName, "You");
        this.enemyName = displayName(enemyName, "Enemy");
    }

    /** Sets both health values, clamped to the range from zero to twenty. */
    public void setHealth(double you, double enemy) {
        yourHealth = clampHealth(you);
        enemyHealth = clampHealth(enemy);
    }

    /** Controls whether health lines are included in the display. */
    public void setShowHealth(boolean showHealth) {
        this.showHealth = showHealth;
    }

    public void setShowNames(boolean value) {
        showNames = value;
    }

    public void setShowTitle(boolean value) {
        showTitle = value;
    }

    public void setShowDifference(boolean value) {
        showDifference = value;
    }

    public void setShowBars(boolean value) {
        showBars = value;
    }

    public boolean showNames() {
        return showNames;
    }

    public boolean showTitle() {
        return showTitle;
    }

    public boolean showDifference() {
        return showDifference;
    }

    public boolean showBars() {
        return showBars;
    }

    public boolean inDuel() { return enemyName != null; }

    /** Returns the lines to display for the current duel, or a no-duel line. */
    public List<String> lines() {
        List<String> result = new ArrayList<String>();
        if (enemyName == null) {
            result.add("No duel");
            return result;
        }
        if (showTitle) {
            result.add(showNames ? "Duel: " + youName + " vs " + enemyName : "Duel");
        }
        if (showHealth) {
            result.add(healthLine("You", yourHealth));
            result.add(healthLine("Enemy", enemyHealth));
            if (showDifference) {
                result.add(String.format(Locale.ROOT, "Diff: %+.1f",
                        Double.valueOf(yourHealth - enemyHealth)));
            }
        }
        return result;
    }

    private String healthLine(String label, double health) {
        String line = label + ": " + HudFormats.formatHealth(health);
        if (!showBars) {
            return line;
        }
        int filled = (int) Math.round(health / 20.0D * 10.0D);
        filled = Math.max(0, Math.min(10, filled));
        StringBuilder bar = new StringBuilder(" [");
        for (int i = 0; i < 10; i++) {
            bar.append(i < filled ? '=' : '-');
        }
        bar.append(']');
        return line + bar.toString();
    }

    private static String displayName(String name, String fallback) {
        return name == null || name.trim().isEmpty() ? fallback : name.trim();
    }

    private static double clampHealth(double health) {
        if (Double.isNaN(health)) {
            return 0.0D;
        }
        return HudFormats.clamp(health, 0.0D, 20.0D);
    }
}
