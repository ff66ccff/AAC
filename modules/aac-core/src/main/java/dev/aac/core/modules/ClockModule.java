package dev.aac.core.modules;

import dev.aac.core.modules.hud.HudFormats;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Displays the current clock in the HUD using a selectable time format. */
public final class ClockModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "24H", "12H", "INTERVAL"));
    private final Setting timezone = add(Setting.text("timezone", "UTC"));
    private final Setting interval = add(Setting.number("interval", 60, 1, 3600, 1)
            .visibleWhen(() -> "INTERVAL".equals(mode.asModeName())));
    private final Setting scaleSetting = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "clock";
    }

    /**
     * Formats an epoch timestamp for the HUD. Disabled clocks return an empty string;
     * 24H uses HH:mm:ss, 12H uses hh:mm:ss AM/PM, and INTERVAL uses HH:mm.
     * Invalid time zone identifiers fall back to UTC through {@link HudFormats#formatClock(long, String)}.
     *
     * @param epochMillis timestamp in milliseconds since the epoch
     * @return the formatted clock text, or an empty string while disabled
     */
    public String line(long epochMillis) {
        if (!isEnabled()) {
            return "";
        }
        String time = HudFormats.formatClock(epochMillis, timezone.asText());
        String selectedMode = mode.asModeName();
        if ("12H".equals(selectedMode)) {
            int hour = Integer.parseInt(time.substring(0, 2));
            String period = hour < 12 ? "AM" : "PM";
            int displayHour = hour % 12;
            if (displayHour == 0) {
                displayHour = 12;
            }
            return String.format(java.util.Locale.ROOT, "%02d%s %s", Integer.valueOf(displayHour),
                    time.substring(2), period);
        }
        if ("INTERVAL".equals(selectedMode)) {
            return time.substring(0, 5);
        }
        return time;
    }

    /** Returns the configured HUD scale. */
    public double scale() {
        return scaleSetting.asNumber();
    }
}
