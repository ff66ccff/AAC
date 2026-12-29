package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HudFormatsTest {
    @Test
    void formatsHudValuesWithRootLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("XYZ: -12.3 / 64.0 / 140.7", HudFormats.formatCoords(-12.34D, 64.0D, 140.67D));
            assertEquals("XYZ: -12, 64, 141", HudFormats.formatCoordsInteger(-12.4D, 64.49D, 140.5D));
            assertEquals("FPS: 120", HudFormats.formatFps(120));
            assertEquals("FPS: -3", HudFormats.formatFps(-3));
            assertEquals("FPS: 0", HudFormats.formatFps(0));
            assertEquals("123:59:59", HudFormats.formatHours(446399L));
            assertEquals("12.3m", HudFormats.formatDistance(12.34D));
            assertEquals("20.0", HudFormats.formatHealth(20.0D));
            assertEquals("12.5", HudFormats.formatCps(12.54D));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void formatsClockInRequestedZoneAndFallsBackToUtc() {
        assertEquals("00:00:00", HudFormats.formatClock(0L, "UTC"));
        assertEquals("08:00:00", HudFormats.formatClock(0L, "Asia/Shanghai"));
        assertEquals("00:00:00", HudFormats.formatClock(0L, "not-a-zone"));
    }

    @Test
    void mapsYawToMinecraftCompassDirectionsIncludingBoundaries() {
        assertEquals("S", HudFormats.direction(0.0F));
        assertEquals("SW", HudFormats.direction(22.5F));
        assertEquals("S", HudFormats.direction(-22.5F));
        assertEquals("W", HudFormats.direction(90.0F));
        assertEquals("N", HudFormats.direction(180.0F));
        assertEquals("E", HudFormats.direction(-90.0F));
        assertEquals("SW", HudFormats.direction(45.0F));
        assertEquals("W", HudFormats.direction(67.5F));
        assertEquals("NW", HudFormats.direction(112.5F));
        assertEquals("N", HudFormats.direction(157.5F));
        assertEquals("NE", HudFormats.direction(-157.5F));
        assertEquals("E", HudFormats.direction(-112.5F));
        assertEquals("SE", HudFormats.direction(-67.5F));
        assertEquals("S", HudFormats.direction(360.0F));
        assertEquals("W", HudFormats.direction(450.0F));
        assertEquals(HudFormats.direction((float) (Float.MAX_VALUE % 360.0D)),
                HudFormats.direction(Float.MAX_VALUE));
    }

    @Test
    void clampsValuesToBounds() {
        assertEquals(0.0D, HudFormats.clamp(-1.0D, 0.0D, 10.0D));
        assertEquals(5.0D, HudFormats.clamp(5.0D, 0.0D, 10.0D));
        assertEquals(10.0D, HudFormats.clamp(11.0D, 0.0D, 10.0D));
    }
}
