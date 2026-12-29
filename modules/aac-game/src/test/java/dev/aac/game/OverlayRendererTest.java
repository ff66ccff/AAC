package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OverlayRendererTest {
    @Test
    void clockTextUsesTwentyFourHourHoursAndMinutesInLocalZone() {
        long epochMillis = Instant.parse("2024-06-01T23:07:59Z").toEpochMilli();
        String expected = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
                .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMillis));
        assertEquals(expected, OverlayRenderer.clockText(epochMillis));
    }
}
