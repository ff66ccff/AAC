package dev.aac.core.modules.hud;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatting helpers for HUD values. */
public final class HudFormats {
    private static final String[] DIRECTIONS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private HudFormats() {
    }

    public static String formatCoords(double x, double y, double z) {
        return String.format(Locale.ROOT, "XYZ: %.1f / %.1f / %.1f", x, y, z);
    }

    public static String formatCoordsInteger(double x, double y, double z) {
        return String.format(Locale.ROOT, "XYZ: %d, %d, %d",
                Long.valueOf(Math.round(x)), Long.valueOf(Math.round(y)), Long.valueOf(Math.round(z)));
    }

    public static String formatFps(int fps) {
        return "FPS: " + fps;
    }

    public static String formatHours(long totalSeconds) {
        long hours = totalSeconds / 3600;
        long minutes = Math.abs(totalSeconds / 60 % 60);
        long seconds = Math.abs(totalSeconds % 60);
        return String.format(Locale.ROOT, "%02d:%02d:%02d", Long.valueOf(hours),
                Long.valueOf(minutes), Long.valueOf(seconds));
    }

    public static String formatClock(long epochMillis, String timeZoneId) {
        ZoneId zone;
        try {
            zone = timeZoneId == null ? ZoneId.of("UTC") : ZoneId.of(timeZoneId);
        } catch (RuntimeException ex) {
            zone = ZoneId.of("UTC");
        }
        return CLOCK_FORMAT.withZone(zone).format(Instant.ofEpochMilli(epochMillis));
    }

    /** Returns the nearest Minecraft compass direction for the player's yaw. */
    public static String direction(float yaw) {
        if (Float.isNaN(yaw) || Float.isInfinite(yaw)) {
            return "S";
        }
        double normalizedYaw = yaw % 360.0D;
        int sector = (int) Math.floor((normalizedYaw + 22.5D) / 45.0D);
        int index = ((sector % 8) + 8) % 8;
        return DIRECTIONS[index];
    }

    public static String formatDistance(double blocks) {
        return String.format(Locale.ROOT, "%.1fm", blocks);
    }

    public static String formatHealth(double hp) {
        return String.format(Locale.ROOT, "%.1f", hp);
    }

    public static String formatCps(double cps) {
        return String.format(Locale.ROOT, "%.1f", cps);
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
