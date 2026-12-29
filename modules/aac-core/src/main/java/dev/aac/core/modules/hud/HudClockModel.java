package dev.aac.core.modules.hud;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;

/** Formats clock values for the HUD using a fixed UTC offset. */
public final class HudClockModel {
    private boolean format24 = true;
    private boolean showSeconds;
    private int timezoneOffsetMinutes;

    /** Selects 24-hour or 12-hour formatting. */
    public void setFormat24(boolean format24) {
        this.format24 = format24;
    }

    /** Selects whether seconds are included in the formatted time. */
    public void setShowSeconds(boolean showSeconds) {
        this.showSeconds = showSeconds;
    }

    /** Sets the fixed UTC offset in minutes, clamped to the supported range. */
    public void setTimezoneOffsetMinutes(int minutes) {
        timezoneOffsetMinutes = Math.max(-720, Math.min(840, minutes));
    }

    /** Formats an epoch timestamp using the configured clock options. */
    public String format(long epochMillis) {
        Instant adjusted = Instant.ofEpochMilli(epochMillis).plusSeconds(timezoneOffsetMinutes * 60L);
        LocalTime time = adjusted.atOffset(ZoneOffset.UTC).toLocalTime();
        int hour = time.getHour();
        String minute = twoDigits(time.getMinute());
        String second = showSeconds ? ":" + twoDigits(time.getSecond()) : "";
        if (format24) {
            return twoDigits(hour) + ":" + minute + second;
        }
        String period = hour < 12 ? "AM" : "PM";
        int displayHour = hour % 12;
        if (displayHour == 0) {
            displayHour = 12;
        }
        return displayHour + ":" + minute + second + " " + period;
    }

    /** Formats the current system time. */
    public String formatNow() {
        return format(System.currentTimeMillis());
    }

    private static String twoDigits(int value) {
        return value < 10 ? "0" + value : Integer.toString(value);
    }
}
