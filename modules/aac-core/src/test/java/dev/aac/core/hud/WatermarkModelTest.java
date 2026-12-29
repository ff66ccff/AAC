package dev.aac.core.hud;

import dev.aac.core.modules.hud.HudFormats;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WatermarkModelTest {
    @Test
    void includesAllLinesByDefaultInDisplayOrder() {
        WatermarkModel model = new WatermarkModel();

        assertEquals(Arrays.asList("AAC Client", "FPS 144", "Ping 35ms", "08:00:00"),
                model.lines("AAC Client", 144, 35, 0L, "Asia/Shanghai"));
    }

    @Test
    void combinesEnabledAndDisabledLines() {
        WatermarkModel model = new WatermarkModel();
        model.setShowName(false);
        model.setShowFps(false);

        assertEquals(Arrays.asList("Ping 42ms", "00:00:00"),
                model.lines("Client", 60, 42, 0L, "UTC"));

        model.setShowPing(false);
        model.setShowTime(false);
        model.setShowName(true);
        assertEquals(Arrays.asList("Client"), model.lines("Client", 60, 42, 0L, "UTC"));
    }

    @Test
    void blankClientNameFallsBackToAacWhenNameIsShown() {
        WatermarkModel model = new WatermarkModel();
        model.setShowFps(false);
        model.setShowPing(false);
        model.setShowTime(false);

        assertEquals(Arrays.asList("AAC"), model.lines("  \t", 0, 0, 0L, "UTC"));
        assertEquals(Arrays.asList("AAC"), model.lines(null, 0, 0, 0L, "UTC"));
    }

    @Test
    void usesRequestedTimeZoneAndReturnsImmutableList() {
        WatermarkModel model = new WatermarkModel();
        model.setShowName(false);
        model.setShowFps(false);
        model.setShowPing(false);
        List<String> lines = model.lines("Client", 0, 0, 0L, "Asia/Shanghai");

        assertEquals(Arrays.asList(HudFormats.formatClock(0L, "Asia/Shanghai")), lines);
        assertThrows(UnsupportedOperationException.class, () -> lines.add("extra"));
    }
}
