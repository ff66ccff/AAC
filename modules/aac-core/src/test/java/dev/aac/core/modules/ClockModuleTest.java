package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests the clock module's formatting and configuration. */
class ClockModuleTest {
    @Test
    void defaultsAndIdentityAreConfigured() {
        ClockModule clock = new ClockModule();

        assertEquals("clock", clock.id());
        assertEquals(Category.HUD, clock.category());
        assertEquals("24H", clock.setting("mode").asModeName());
        assertEquals("UTC", clock.setting("timezone").asText());
        assertEquals(60.0, clock.setting("interval").asNumber());
        assertEquals(1.0, clock.scale());
        assertEquals("00:00:00", enabledLine(clock, 0L));
    }

    @Test
    void formatsTwelveHourClockAtMidnightAndAfternoon() {
        ClockModule clock = new ClockModule();
        clock.setting("mode").setMode("12H");
        clock.setEnabled(true);

        assertEquals("12:00:00 AM", clock.line(0L));
        assertEquals("01:05:09 PM", clock.line(InstantMillis.utc(13, 5, 9)));
    }

    @Test
    void intervalModeReturnsHoursAndMinutes() {
        ClockModule clock = new ClockModule();
        clock.setting("mode").setMode("INTERVAL");

        assertEquals("13:05", enabledLine(clock, InstantMillis.utc(13, 5, 9)));
    }

    @Test
    void intervalUsesWholePeriodsAndShowsSubMinuteSteps() {
        ClockModule clock = new ClockModule();
        clock.setting("mode").setMode("INTERVAL");
        clock.setting("interval").setNumber(300);
        assertEquals("13:05", enabledLine(clock, InstantMillis.utc(13, 9, 59)));
        clock.setting("interval").setNumber(15);
        assertEquals("13:09:45", clock.line(InstantMillis.utc(13, 9, 59)));
        assertEquals("23:59:45", clock.line(-1L));
    }

    @Test
    void disabledClockReturnsEmptyString() {
        ClockModule clock = new ClockModule();

        assertEquals("", clock.line(0L));
    }

    @Test
    void invalidTimezoneFallsBackToUtc() {
        ClockModule clock = new ClockModule();
        clock.setting("timezone").setText("Not/A_Real_Zone");

        assertEquals("13:05:09", enabledLine(clock, InstantMillis.utc(13, 5, 9)));
    }

    private static String enabledLine(ClockModule clock, long epochMillis) {
        clock.setEnabled(true);
        return clock.line(epochMillis);
    }

    private static final class InstantMillis {
        private InstantMillis() {
        }

        private static long utc(int hour, int minute, int second) {
            return ((hour * 60L + minute) * 60L + second) * 1000L;
        }
    }
}
