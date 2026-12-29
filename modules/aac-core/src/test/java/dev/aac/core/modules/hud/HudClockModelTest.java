package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudClockModelTest {
    @Test
    void defaultsToTwentyFourHourTimeWithoutSeconds() {
        HudClockModel clock = new HudClockModel();

        assertEquals("00:00", clock.format(0L));
        assertEquals("13:05", clock.format(47100000L));
    }

    @Test
    void formatsTwelveHourTimeAtMidnightAndAfternoon() {
        HudClockModel clock = new HudClockModel();
        clock.setFormat24(false);

        assertEquals("12:00 AM", clock.format(0L));
        assertEquals("1:05 PM", clock.format(47100000L));
    }

    @Test
    void optionallyIncludesSecondsInBothFormats() {
        HudClockModel clock = new HudClockModel();
        clock.setShowSeconds(true);

        assertEquals("13:05:09", clock.format(47100000L + 9000L));
        clock.setFormat24(false);
        assertEquals("1:05:18 PM", clock.format(47100000L + 18000L));
    }

    @Test
    void appliesFixedMinuteOffsetAcrossDayBoundary() {
        HudClockModel clock = new HudClockModel();
        clock.setTimezoneOffsetMinutes(90);

        assertEquals("01:30", clock.format(0L));
        clock.setTimezoneOffsetMinutes(-60);
        assertEquals("23:00", clock.format(0L));
    }

    @Test
    void clampsTimezoneOffsetToSupportedBounds() {
        HudClockModel clock = new HudClockModel();
        clock.setTimezoneOffsetMinutes(1000);
        assertEquals("14:00", clock.format(0L));

        clock.setTimezoneOffsetMinutes(-1000);
        assertEquals("12:00", clock.format(0L));
    }

    @Test
    void formatsCurrentTime() {
        String value = new HudClockModel().formatNow();

        assertTrue(value.matches("[0-2][0-9]:[0-5][0-9]"));
    }
}
