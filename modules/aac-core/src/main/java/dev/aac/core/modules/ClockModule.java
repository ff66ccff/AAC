package dev.aac.core.modules;

import dev.aac.core.modules.hud.HudFormats;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Displays the current clock in the HUD using a selectable time format. */
public final class ClockModule extends AacModule {
    private static final String[] ANCHORS = {
        "TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "MIDDLE_LEFT",
        "MIDDLE_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "24H", "12H", "INTERVAL"));
    private final Setting timezone = add(Setting.text("timezone", "UTC"));
    private final Setting systemTimezone = add(Setting.bool("system_timezone", false));
    private final Setting showSeconds = add(Setting.bool("show_seconds", true));
    private final Setting showDate = add(Setting.bool("show_date", false));
    private final Setting dateFormat = add(Setting.text("date_format", "yyyy-MM-dd")
            .visibleWhen(() -> showDate.asBool()));
    private final Setting interval = add(Setting.number("interval", 60, 1, 3600, 1)
            .visibleWhen(() -> "INTERVAL".equals(mode.asModeName())));
    private final Setting scaleSetting = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFFFFFFFF));
    private final Setting background = add(Setting.bool("background", true));
    private final Setting shadow = add(Setting.bool("shadow", true));
    private final Setting anchor = add(Setting.mode("anchor", 0, ANCHORS));
    private final Setting fontSize = add(Setting.number("font_size", 10, 8, 24, 1));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "clock";
    }

    /**
     * Formats an epoch timestamp for the HUD. Disabled clocks return an empty string.
     *
     * @param epochMillis timestamp in milliseconds since the epoch
     * @return the formatted clock text, or an empty string while disabled
     */
    public String line(long epochMillis) {
        if (!isEnabled()) {
            return "";
        }
        return preview(epochMillis);
    }

    /** The editor uses the same clock format without enabling the module. */
    public String preview(long epochMillis) {
        ZoneId zone = zone();
        if ("INTERVAL".equals(mode.asModeName())) {
            long step = 1000L * interval.asInt();
            epochMillis = Math.floorDiv(epochMillis, step) * step;
        }
        String pattern = showSeconds.asBool() ? "HH:mm:ss" : "HH:mm";
        String time = DateTimeFormatter.ofPattern(pattern).withZone(zone)
                .format(Instant.ofEpochMilli(epochMillis));
        String selectedMode = mode.asModeName();
        String result;
        if ("12H".equals(selectedMode)) {
            int hour = Integer.parseInt(time.substring(0, 2));
            String period = hour < 12 ? "AM" : "PM";
            int displayHour = hour % 12;
            if (displayHour == 0) {
                displayHour = 12;
            }
            result = String.format(java.util.Locale.ROOT, "%02d%s %s",
                    Integer.valueOf(displayHour), time.substring(2), period);
        } else if ("INTERVAL".equals(selectedMode)) {
            result = interval.asInt() < 60 ? time : time.substring(0, 5);
        } else {
            result = time;
        }
        if (showDate.asBool()) {
            result += " " + formatDate(epochMillis, zone);
        }
        return result;
    }

    private ZoneId zone() {
        if (systemTimezone.asBool()) {
            return ZoneId.systemDefault();
        }
        try {
            String id = timezone.asText();
            return id == null ? ZoneId.of("UTC") : ZoneId.of(id);
        } catch (RuntimeException exception) {
            return ZoneId.of("UTC");
        }
    }

    private String formatDate(long epochMillis, ZoneId zone) {
        String pattern = dateFormat.asText();
        if (pattern == null || pattern.trim().isEmpty()) {
            pattern = "yyyy-MM-dd";
        }
        try {
            return DateTimeFormatter.ofPattern(pattern).withZone(zone)
                    .format(Instant.ofEpochMilli(epochMillis));
        } catch (RuntimeException exception) {
            return DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zone)
                    .format(Instant.ofEpochMilli(epochMillis));
        }
    }

    /** Returns the configured HUD scale. */
    public double scale() {
        return scaleSetting.asNumber();
    }

    public boolean showSeconds() {
        return showSeconds.asBool();
    }

    public boolean showDate() {
        return showDate.asBool();
    }

    public String dateFormat() {
        return dateFormat.asText();
    }

    public boolean systemTimezone() {
        return systemTimezone.asBool();
    }

    public int color() {
        return color.asColor();
    }

    public boolean showBackground() {
        return background.asBool();
    }

    public boolean showShadow() {
        return shadow.asBool();
    }

    public HudLayout.Anchor anchor() {
        return HudLayout.Anchor.valueOf(anchor.asModeName());
    }

    public int fontSize() {
        return fontSize.asInt();
    }
}
