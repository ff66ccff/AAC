package dev.aac.game;

import dev.aac.core.modules.ClockModule;
import dev.aac.core.modules.CoordsFpsModule;
import dev.aac.core.modules.EspTracersModule;
import dev.aac.core.modules.NametagsModule;
import dev.aac.core.modules.PlayerEspModule;
import dev.aac.core.modules.RadarModule;
import dev.aac.core.modules.hud.RadarModel;
import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.ui.HudEditorState;
import dev.aac.game.OverlayRenderer.EspGeometry;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
        assertTrue(visible.test(HudEditorState.RADAR));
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
    void radarSizeTracksScaleIncludingFractionalPixels() {
        RadarModule radar = new RadarModule();
        assertEquals(64, OverlayRenderer.radarSize(null));
        assertEquals(64, OverlayRenderer.radarSize(radar));
        radar.setting("scale").setNumber(0.5);
        assertEquals(32, OverlayRenderer.radarSize(radar));
        radar.setting("scale").setNumber(1.15);
        assertEquals(74, OverlayRenderer.radarSize(radar));
        radar.setting("scale").setNumber(2.0);
        assertEquals(128, OverlayRenderer.radarSize(radar));
    }

    @Test
    void radarSizeUsesClampedScaleBounds() {
        RadarModule radar = new RadarModule();
        radar.setting("scale").setNumber(0.1);
        assertEquals(32, OverlayRenderer.radarSize(radar));
        radar.setting("scale").setNumber(9.0);
        assertEquals(128, OverlayRenderer.radarSize(radar));
    }

    @Test
    void radarUsesLiveRangeAndTargetFilters() {
        RadarModule radar = new RadarModule();
        radar.setEnabled(true);
        EspTarget player = new EspTarget(50, 164, -5, 0.6, 1.8, "Alex", 20, true, 108);
        EspTarget mob = new EspTarget(50, 64, -5, 0.6, 1.8, "Mob", 20, false, 40);
        assertNull(OverlayRenderer.radarBlip(radar, false, player, 10, 64, -5, 30));
        radar.setting("range").setNumber(80);
        RadarModel.Blip blip = OverlayRenderer.radarBlip(radar, false, player, 10, 64, -5, 30);
        assertNotNull(blip);
        assertEquals(0.5, blip.normalizedDistance);
        assertEquals(60.0, blip.angleDeg, 1e-9);
        assertNull(OverlayRenderer.radarBlip(radar, false, mob, 10, 64, -5, 30));
        radar.setting("players").setBool(false);
        radar.setting("mobs").setBool(true);
        assertNull(OverlayRenderer.radarBlip(radar, false, player, 10, 64, -5, 30));
        assertNotNull(OverlayRenderer.radarBlip(radar, false, mob, 10, 64, -5, 30));
    }

    @Test
    void radarPreviewWorksWithMissingOrDisabledModule() {
        EspTarget target = new EspTarget(0, 64, 32, 0.6, 1.8, "Alex", 20, true, 32);
        assertNull(OverlayRenderer.radarBlip(null, false, target, 0, 64, 0, 0));
        assertNotNull(OverlayRenderer.radarBlip(null, true, target, 0, 64, 0, 0));

        RadarModule radar = new RadarModule();
        assertNull(OverlayRenderer.radarBlip(radar, false, target, 0, 64, 0, 0));
        radar.setting("range").setNumber(28);
        assertNull(OverlayRenderer.radarBlip(radar, true, target, 0, 64, 0, 0));
        radar.setting("range").setNumber(32);
        assertNotNull(OverlayRenderer.radarBlip(radar, true, target, 0, 64, 0, 0));
        radar.setting("players").setBool(false);
        assertNull(OverlayRenderer.radarBlip(radar, true, target, 0, 64, 0, 0));
        assertFalse(radar.isEnabled());
    }

    @Test
    void radarBlipsUseHorizontalDistanceAndEditorMobFilter() {
        RadarModule radar = new RadarModule();
        radar.setting("range").setNumber(500.0);
        EspTarget mob = new EspTarget(8, 1000, 0, 0.6, 1.8, "Mob", 20, false, 1000);
        assertNull(OverlayRenderer.radarBlip(radar, false, mob, 0, 0, 0, 0));

        radar.setting("range").setNumber(0.0);
        assertEquals(8.0, radar.setting("range").asNumber());
        assertNull(OverlayRenderer.radarBlip(radar, true, mob, 0, 0, 0, 0));
        radar.setting("mobs").setBool(true);
        RadarModel.Blip preview = OverlayRenderer.radarBlip(radar, true, mob, 0, 0, 0, 0);
        assertNotNull(preview);
        assertEquals(8.0, preview.distance);
        assertEquals(90.0, preview.angleDeg, 1e-9);
        assertNull(OverlayRenderer.radarBlip(radar, false, mob, 0, 0, 0, 0));
        radar.setting("range").setNumber(500.0);
        assertEquals(128.0, radar.setting("range").asNumber());
        assertEquals(8.0 / 128.0,
                OverlayRenderer.radarBlip(radar, true, mob, 0, 0, 0, 0).normalizedDistance);
        assertFalse(radar.isEnabled());
    }

    private static EspTarget playerAt(double distance) {
        return new EspTarget(0, 0, distance, 0.6, 1.8, "Alex", 20, true, distance);
    }

    @Test
    void playerEspDrawsBoxesWithoutTracersAndRespectsItsFilters() {
        PlayerEspModule players = new PlayerEspModule();
        EspTarget player = playerAt(12);
        EspTarget mob = new EspTarget(0, 0, 12, 0.6, 1.8, "Mob", 20, false, 12);
        assertEquals(EspGeometry.NONE, OverlayRenderer.espGeometry(null, players, player));
        players.setEnabled(true);
        players.setting("distance").setNumber(12);
        assertEquals(EspGeometry.BOX, OverlayRenderer.espGeometry(null, players, player));
        assertEquals(EspGeometry.NONE, OverlayRenderer.espGeometry(null, players, playerAt(13)));
        assertEquals(EspGeometry.NONE, OverlayRenderer.espGeometry(null, players, mob));
        players.setting("players_only").setBool(false);
        assertEquals(EspGeometry.BOX, OverlayRenderer.espGeometry(null, players, mob));
        players.setting("mode").setMode("OUTLINE");
        assertEquals(EspGeometry.NONE, OverlayRenderer.espGeometry(null, players, player));
    }

    @Test
    void tracersKeepTheirBoxAndDoNotRestrictPlayerEsp() {
        EspTracersModule tracers = new EspTracersModule();
        PlayerEspModule players = new PlayerEspModule();
        EspTarget player = playerAt(16);
        tracers.setEnabled(true);
        assertEquals(EspGeometry.BOX_AND_TRACER, OverlayRenderer.espGeometry(tracers, null, player));
        players.setEnabled(true);
        assertEquals(EspGeometry.BOX_AND_TRACER, OverlayRenderer.espGeometry(tracers, players, player));
        tracers.setting("distance").setNumber(8);
        assertEquals(EspGeometry.BOX, OverlayRenderer.espGeometry(tracers, players, player));
        tracers.setEnabled(false);
        assertEquals(EspGeometry.BOX, OverlayRenderer.espGeometry(tracers, players, playerAt(4)));
    }

    @Test
    void nametagsRequireAnEnabledModuleAndANamedTarget() {
        NametagsModule tags = new NametagsModule();
        EspTarget player = playerAt(8);
        assertEquals(0, OverlayRenderer.nametagColor(null, player));
        assertEquals(0, OverlayRenderer.nametagColor(tags, player));
        tags.setEnabled(true);
        assertEquals(EspGeometry.NONE, OverlayRenderer.espGeometry(null, null, player));
        assertEquals(tags.color(), OverlayRenderer.nametagColor(tags, player));
        assertEquals(0, OverlayRenderer.nametagColor(tags, new EspTarget(0, 0, 8, 0.6, 1.8, null, 20, true, 8)));
        assertEquals(0, OverlayRenderer.nametagColor(tags, playerAt(Double.NaN)));
    }

    @Test
    void nametagsFadeTheConfiguredAlphaWithoutChangingRgb() {
        NametagsModule tags = new NametagsModule();
        tags.setEnabled(true);
        tags.setting("color").setColor(0x8042A1FE);
        assertEquals(0x8042A1FE, OverlayRenderer.nametagColor(tags, playerAt(32)));
        assertEquals(0x4042A1FE, OverlayRenderer.nametagColor(tags, playerAt(48)));
        assertEquals(0, OverlayRenderer.nametagColor(tags, playerAt(63.5)));
        assertEquals(0, OverlayRenderer.nametagColor(tags, playerAt(64)));
    }

    @Test
    void nametagColorSuppressesAlphaValuesTheFontRendererWouldTreatAsOpaque() {
        NametagsModule tags = new NametagsModule();
        tags.setEnabled(true);
        tags.setting("color").setColor(0x03010203);
        assertEquals(0, OverlayRenderer.nametagColor(tags, playerAt(1)));
        tags.setting("color").setColor(0x04010203);
        assertEquals(0x04010203, OverlayRenderer.nametagColor(tags, playerAt(1)));
    }

    @Test
    void espSkipsInactiveSourcesAndContainsCameraFailuresWithOnlyNametagsEnabled() {
        ModuleManager modules = new ModuleManager();
        NametagsModule tags = new NametagsModule();
        modules.register(tags);
        List<String> calls = new ArrayList<String>();
        HudSource source = (HudSource) Proxy.newProxyInstance(HudSource.class.getClassLoader(),
                new Class<?>[]{HudSource.class}, (proxy, method, args) -> {
                    calls.add(method.getName());
                    if ("espTargets".equals(method.getName())) return Collections.singletonList(playerAt(8));
                    throw new IllegalStateException("camera unavailable");
                });
        OverlayRenderer renderer = new OverlayRenderer(null, null, null, null, source);
        renderer.drawEsp(modules, 800, 600);
        assertTrue(calls.isEmpty());
        tags.setEnabled(true);
        assertDoesNotThrow(() -> new OverlayRenderer(null, null, null, null, null).drawEsp(modules, 800, 600));
        assertDoesNotThrow(() -> renderer.drawEsp(modules, 800, 600));
        assertEquals(Arrays.asList("espTargets", "eyeX"), calls);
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
