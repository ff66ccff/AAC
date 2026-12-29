package dev.aac.core.human;

/**
 * Presets balancing how "legit" the assist looks against how strong it is. Modules read
 * these values as defaults; users can still tune every number per module.
 */
public enum HumanProfile {
    /** Slow, very smooth aim, gentle clicks, longer reaction time. Hardest to flag. */
    LEGIT(110.0, 0.80, 0.12, 60.0, 0.18, 0.05),
    /** Default balance between responsiveness and naturalness. */
    BALANCED(170.0, 0.65, 0.18, 45.0, 0.14, 0.06),
    /** Fast, snappier aim and more click variance for aggressive play. */
    AGGRESSIVE(260.0, 0.45, 0.25, 35.0, 0.10, 0.07);

    private final double aimSpeedDegPerSec;
    private final double aimSmoothness;
    private final double clickJitterPercent;
    private final double clickMinDelayMs;
    private final double responseSeconds;
    private final double responseSpreadSeconds;

    HumanProfile(double aimSpeedDegPerSec, double aimSmoothness, double clickJitterPercent,
                 double clickMinDelayMs, double responseSeconds, double responseSpreadSeconds) {
        this.aimSpeedDegPerSec = aimSpeedDegPerSec;
        this.aimSmoothness = aimSmoothness;
        this.clickJitterPercent = clickJitterPercent;
        this.clickMinDelayMs = clickMinDelayMs;
        this.responseSeconds = responseSeconds;
        this.responseSpreadSeconds = responseSpreadSeconds;
    }

    public double aimSpeedDegPerSec() { return aimSpeedDegPerSec; }
    public double aimSmoothness() { return aimSmoothness; }
    public double clickJitterPercent() { return clickJitterPercent; }
    public double clickMinDelayMs() { return clickMinDelayMs; }
    public double responseSeconds() { return responseSeconds; }
    public double responseSpreadSeconds() { return responseSpreadSeconds; }
}
