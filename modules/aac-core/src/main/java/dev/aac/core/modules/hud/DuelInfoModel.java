package dev.aac.core.modules.hud;

import java.util.ArrayList;
import java.util.List;

/** Holds the names and health values displayed for the current duel. */
public final class DuelInfoModel {
    private String youName;
    private String enemyName;
    private double yourHealth = 20.0D;
    private double enemyHealth = 20.0D;
    private boolean showHealth = true;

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

    /** Returns the lines to display for the current duel, or a no-duel line. */
    public List<String> lines() {
        List<String> result = new ArrayList<String>();
        if (enemyName == null) {
            result.add("No duel");
            return result;
        }
        result.add("Duel: " + youName + " vs " + enemyName);
        if (showHealth) {
            result.add("You: " + HudFormats.formatHealth(yourHealth));
            result.add("Enemy: " + HudFormats.formatHealth(enemyHealth));
        }
        return result;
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
