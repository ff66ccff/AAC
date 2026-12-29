package dev.aac.game;

import dev.aac.core.modules.ClockModule;
import dev.aac.core.modules.CoordsFpsModule;
import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.ui.HudEditorState;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverlayRendererTest {
    @Test
    void visibilityResolvesWidgetIdsAndTracksModuleState() {
        ModuleManager modules = new ModuleManager();
        CoordsFpsModule coords = new CoordsFpsModule();
        modules.register(coords);
        Predicate<String> visible = OverlayRenderer.visibleWidgets(modules, false);

        assertFalse(visible.test(HudEditorState.COORDS));
        coords.setEnabled(true);
        assertTrue(visible.test(HudEditorState.COORDS));
        assertFalse(visible.test(coords.id()));
        assertFalse(visible.test(HudEditorState.ARRAYLIST));
    }

    @Test
    void editorPreviewsKnownWidgetsEvenWithoutModules() {
        Predicate<String> visible = OverlayRenderer.visibleWidgets(new ModuleManager(), true);
        assertTrue(visible.test(HudEditorState.CLOCK));
        assertTrue(visible.test(HudEditorState.TARGET_INFO));
        assertFalse(visible.test("target_indicator"));
    }

    @Test
    void clockTextUsesTwentyFourHourHoursAndMinutesInLocalZone() {
        long epochMillis = Instant.parse("2024-06-01T23:07:59Z").toEpochMilli();
        String expected = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
                .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(epochMillis));
        assertEquals(expected, OverlayRenderer.clockText(epochMillis));
    }

    @Test
    void clockTextFollowsModuleModeAndSuppliedTime() {
        ClockModule clock = new ClockModule();
        long time = LocalDateTime.of(2024, 6, 1, 13, 5, 9)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        assertEquals("13:05:09", OverlayRenderer.clockText(time, clock));
        clock.setting("mode").setMode("12H");
        assertEquals("1:05:10 PM", OverlayRenderer.clockText(time + 1000, clock));
        clock.setting("mode").setMode("INTERVAL");
        assertEquals("13:05", OverlayRenderer.clockText(time, clock));
    }

    @Test
    void espIncludesRangeBoundaryAndChecksAllThreeAxes() {
        float[] view = CameraMath.viewMatrix(0, 0, 0, 0, 0);
        assertTrue(OverlayRenderer.espVisible(view, 0, 0, 64));
        assertFalse(OverlayRenderer.espVisible(view, 0, 0, 64.01));
        assertFalse(OverlayRenderer.espVisible(view, 1, 0, 64));
        assertFalse(OverlayRenderer.espVisible(view, 0, 1, 64));
    }

    @Test
    void espUsesEyeRelativeOffsetsWithoutApplyingViewTranslationTwice() {
        float[] view = CameraMath.viewMatrix(100, 70, 200, 0, 0);
        assertTrue(OverlayRenderer.espVisible(view, 0, 0, 5));
        assertFalse(OverlayRenderer.espVisible(view, 0, 0, -5));
        assertFalse(OverlayRenderer.espVisible(view, 0, 0, 0.01));
    }

    @Test
    void espFollowsCameraYawAndPitch() {
        float[] view = CameraMath.viewMatrix(100, 70, 200, 90, 45);
        assertTrue(OverlayRenderer.espVisible(view, -5, 0, 0));
        assertFalse(OverlayRenderer.espVisible(view, 5, 0, 0));
        assertTrue(OverlayRenderer.espVisible(view, 0, -5, 0));
        assertFalse(OverlayRenderer.espVisible(view, 0, 5, 0));
    }
}
