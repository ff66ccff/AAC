package dev.aac.game;

import dev.aac.core.modules.BedPlatesModule;
import dev.aac.core.modules.BlockEspModule;
import dev.aac.core.modules.ClockModule;
import dev.aac.core.modules.CoordsFpsModule;
import dev.aac.core.modules.DuelInfoModule;
import dev.aac.core.modules.EspTracersModule;
import dev.aac.core.modules.FriendsModule;
import dev.aac.core.modules.ItemEspModule;
import dev.aac.core.modules.StorageEspModule;
import dev.aac.core.modules.NameProtectModule;
import dev.aac.core.modules.NametagsModule;
import dev.aac.core.modules.PlayerEspModule;
import dev.aac.core.modules.RadarModule;
import dev.aac.core.modules.SearchModule;
import dev.aac.core.modules.SearchQueryModel;
import dev.aac.core.modules.SpawnerFinderModule;
import dev.aac.core.modules.hud.RadarModel;
import dev.aac.core.modules.hud.TargetInfoModel;
import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.ui.HudEditorState;
import dev.aac.core.modules.hud.HudLayout;
import dev.aac.game.OverlayRenderer.BlockMarker;
import dev.aac.game.OverlayRenderer.EspGeometry;
import dev.aac.game.OverlayRenderer.EspMarker;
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

    private static HudSource espSource(final double eyeX, final double eyeY, final double eyeZ,
                                       final List<EspTarget> items, final List<EspTarget> storages) {
        return (HudSource) Proxy.newProxyInstance(HudSource.class.getClassLoader(),
                new Class<?>[]{HudSource.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "itemTargets": return items;
                        case "storageTargets": return storages;
                        case "eyeX": return eyeX;
                        case "eyeY": return eyeY;
                        case "eyeZ": return eyeZ;
                        case "cameraYaw":
                        case "cameraPitch": return 0f;
                        case "fovDegrees": return 90f;
                        default: throw new IllegalStateException(method.getName());
                    }
                });
    }

    @Test
    void itemEspProjectsFilteredItemsWithColorLabelAndTracer() {
        ModuleManager modules = new ModuleManager();
        ItemEspModule item = new ItemEspModule();
        modules.register(item);
        List<EspTarget> items = new ArrayList<>();
        items.add(new EspTarget(0.5, 0.5, 8.5, 0.25, 0.25, "Diamond", 0, false, 0, "diamond"));
        items.add(new EspTarget(0.5, 0.5, 8.5, 0.25, 0.25, "Dirt", 0, false, 0, "dirt"));
        items.add(new EspTarget(0.5, 0.5, 90.5, 0.25, 0.25, "Diamond", 0, false, 0, "diamond"));
        items.add(new EspTarget(0.5, 0.5, -5.5, 0.25, 0.25, "Diamond", 0, false, 0, "diamond"));
        HudSource source = espSource(0.5, 0.5, 0.5, items, Collections.emptyList());
        assertTrue(OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).isEmpty());

        item.setEnabled(true);
        item.setting("tracers").setBool(true);
        item.setting("color").setColor(0xFF112233);
        List<EspMarker> markers = OverlayRenderer.itemStorageMarkers(source, modules, 800, 600);
        assertEquals(1, markers.size());
        EspMarker marker = markers.get(0);
        assertEquals(0xFF112233, marker.color);
        assertEquals("Diamond", marker.label);
        assertTrue(marker.outline);
        assertFalse(marker.fill);
        assertTrue(marker.tracer);
        assertEquals(400f, marker.centerX(), 1.5f);
        assertEquals(300f, marker.centerY(), 8f);

        item.setting("mode").setMode("ALL");
        assertEquals(2, OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).size());
        item.setting("distance").setNumber(4);
        assertTrue(OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).isEmpty());
        item.setting("distance").setNumber(32);
        item.setting("mode").setMode("VALUABLE");
        items.clear();
        items.add(new EspTarget(0.5, 0.5, 8.5, 0.25, 0.25, "Golden Apple", 0, false, 0, ""));
        List<EspMarker> fallbackId = OverlayRenderer.itemStorageMarkers(source, modules, 800, 600);
        assertEquals(1, fallbackId.size());
        item.setEnabled(false);
        assertTrue(OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).isEmpty());
    }

    @Test
    void storageEspProjectsBlockBoxesWithModeColorAndDistance() {
        ModuleManager modules = new ModuleManager();
        StorageEspModule storage = new StorageEspModule();
        modules.register(storage);
        List<EspTarget> storages = new ArrayList<>();
        storages.add(new EspTarget(0.5, 65.5, 8.5, 1.0, 1.0, "Chest", 0, false, 0, "minecraft:chest"));
        storages.add(new EspTarget(0.5, 65.5, 10.5, 1.0, 1.0, "Ender Chest", 0, false, 0, "minecraft:ender_chest"));
        storages.add(new EspTarget(0.5, 65.5, 80.5, 1.0, 1.0, "Furnace", 0, false, 0, "minecraft:furnace"));
        HudSource source = espSource(0.5, 64.5, 0.5, Collections.emptyList(), storages);
        assertTrue(OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).isEmpty());

        storage.setEnabled(true);
        storage.setting("mode").setMode("BOX");
        List<EspMarker> markers = OverlayRenderer.itemStorageMarkers(source, modules, 800, 600);
        assertEquals(2, markers.size());
        assertEquals(0xFFFFAA00, markers.get(0).color);
        assertEquals(0xFF00CCCC, markers.get(1).color);
        assertEquals("", markers.get(0).label);
        storage.setting("labels").setBool(true);
        assertEquals("Chest", OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).get(0).label);
        assertTrue(markers.get(0).fill);
        assertFalse(markers.get(0).outline);
        assertFalse(markers.get(0).tracer);

        storage.setting("mode").setMode("OUTLINE");
        storage.setting("tracers").setBool(true);
        markers = OverlayRenderer.itemStorageMarkers(source, modules, 800, 600);
        assertTrue(markers.get(0).outline);
        assertFalse(markers.get(0).fill);
        assertTrue(markers.get(0).tracer);
        storage.setting("mode").setMode("BOTH");
        markers = OverlayRenderer.itemStorageMarkers(source, modules, 800, 600);
        assertTrue(markers.get(0).outline);
        assertTrue(markers.get(0).fill);

        storage.setting("distance").setNumber(16);
        assertEquals(2, OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).size());
        storage.setting("distance").setNumber(8);
        assertTrue(OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).isEmpty());
        storage.setting("distance").setNumber(48);
        storage.setting("chance").setNumber(0);
        assertTrue(OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).isEmpty());
        storage.setting("chance").setNumber(100);
        storage.setEnabled(false);
        assertTrue(OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).isEmpty());
    }

    @Test
    void itemStorageMarkersTolerateMissingSourcesAndCameraFailures() {
        ModuleManager modules = new ModuleManager();
        ItemEspModule item = new ItemEspModule();
        item.setEnabled(true);
        modules.register(item);
        HudSource broken = (HudSource) Proxy.newProxyInstance(HudSource.class.getClassLoader(),
                new Class<?>[]{HudSource.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "itemTargets": return null;
                        default: throw new IllegalStateException("no camera");
                    }
                });
        assertTrue(OverlayRenderer.itemStorageMarkers(broken, modules, 800, 600).isEmpty());
        assertTrue(OverlayRenderer.itemStorageMarkers(null, modules, 800, 600).isEmpty());
        assertTrue(OverlayRenderer.itemStorageMarkers(broken, modules, 0, 600).isEmpty());
    }

    @Test
    void bedPlatesProjectBedRecordsAndRespectTextAndDistance() {
        ModuleManager modules = new ModuleManager();
        BedPlatesModule beds = new BedPlatesModule();
        modules.register(beds);
        BlockScene scene = new BlockScene();
        scene.add("minecraft:stone", 0, 0, 8);
        scene.add("minecraft:bed[part=foot]", 0, 0, 9);
        scene.add("minecraft:bedrock", 0, 0, 7);
        assertTrue(OverlayRenderer.bedMarkers(scene.source, modules, 800, 600).isEmpty());

        beds.setEnabled(true);
        List<EspMarker> markers = OverlayRenderer.bedMarkers(scene.source, modules, 800, 600);
        assertEquals(1, markers.size());
        assertEquals("Bed 9.0m", markers.get(0).label);
        assertEquals(0x80000000, markers.get(0).background);
        beds.setting("mode").setMode("SIMPLE");
        assertEquals("Bed", OverlayRenderer.bedMarkers(scene.source, modules, 800, 600).get(0).label);
        beds.setting("mode").setMode("DETAILED");
        beds.setting("show_distance").setBool(false);
        beds.setting("background").setBool(false);
        beds.setting("scale").setNumber(1.5);
        EspMarker plain = OverlayRenderer.bedMarkers(scene.source, modules, 800, 600).get(0);
        assertEquals("Bed", plain.label);
        assertEquals(0, plain.background);
        assertEquals(1.5f, plain.labelScale);
        assertEquals(0xFF55FFFF, markers.get(0).color);
        assertFalse(markers.get(0).outline);
        assertFalse(markers.get(0).fill);
        beds.setting("text").setBool(false);
        assertEquals("", OverlayRenderer.bedMarkers(scene.source, modules, 800, 600).get(0).label);
        beds.setting("distance").setNumber(8);
        assertTrue(OverlayRenderer.bedMarkers(scene.source, modules, 800, 600).isEmpty());
        assertTrue(OverlayRenderer.bedMarkers(null, modules, 800, 600).isEmpty());
        assertTrue(OverlayRenderer.bedMarkers(scene.source, modules, 0, 600).isEmpty());
    }

    private static final class BlockScene {
        final ModuleManager modules = new ModuleManager();
        final BlockEspModule blocks = new BlockEspModule();
        final SearchModule search = new SearchModule();
        final SpawnerFinderModule spawners = new SpawnerFinderModule();
        final VanillaBridge bridge = new VanillaBridge();
        final HudSource source = (HudSource) Proxy.newProxyInstance(HudSource.class.getClassLoader(),
                new Class<?>[]{HudSource.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "blockRecords": return bridge.blockRecords();
                        case "eyeX": return 100.5;
                        case "eyeY": return 64.5;
                        case "eyeZ": return 200.5;
                        case "cameraYaw":
                        case "cameraPitch": return 0f;
                        case "fovDegrees": return 90f;
                        default: throw new IllegalStateException(method.getName());
                    }
                });

        BlockScene() {
            modules.register(blocks);
            modules.register(search);
            modules.register(spawners);
        }

        void add(Object state, int dx, int dy, int dz) {
            class Pos {
                final int x = 100 + dx, y = 64 + dy, z = 200 + dz;
            }
            bridge.onRenderBlock(state);
            bridge.onRenderBlockPos(new Pos());
        }

        List<BlockMarker> markers() {
            return OverlayRenderer.blockMarkers(source, modules, 800, 600);
        }
    }

    @Test
    void blocksProjectCentersAndRejectBehindOffscreenAndBeyondRange() {
        BlockScene scene = new BlockScene();
        scene.blocks.setEnabled(true);
        scene.blocks.setting("distance").setNumber(8);
        scene.blocks.setting("color").setColor(0xFF123456);
        scene.blocks.setting("mode").setMode("FILL");
        scene.add("minecraft:stone", 0, 0, 8);
        scene.add("minecraft:stone", 1, 0, 8);
        scene.add("minecraft:stone", 0, 0, -2);
        scene.add("minecraft:stone", 0, 0, 0);
        scene.add("minecraft:stone", 6, 0, 2);
        List<BlockMarker> markers = scene.markers();
        assertEquals(1, markers.size());
        BlockMarker marker = markers.get(0);
        assertEquals(400f, marker.x, 0.001f);
        assertEquals(300f, marker.y, 0.001f);
        assertEquals(8.0, marker.distance);
        assertEquals(0xFF123456, marker.color);
        assertTrue(marker.fill);
        assertFalse(marker.outline);
        assertFalse(marker.tracer);
        scene.blocks.setting("chance").setNumber(0);
        assertTrue(scene.markers().isEmpty());
    }

    @Test
    void searchUsesRegistryStateAndExclusionsWithOrWithoutBlockEsp() {
        BlockScene scene = new BlockScene();
        scene.search.setEnabled(true);
        scene.add("minecraft:diamond_ore[lit=false]", 0, 0, 10);
        scene.add("minecraft:iron_ore", 0, 0, 11);
        scene.add("minecraft:stone", 0, 0, 12);
        assertEquals(1, scene.markers().size());
        assertEquals(10.0, scene.markers().get(0).distance);
        scene.blocks.setEnabled(true);
        scene.search.setting("list").setText("ORE, gold -DIAMOND");
        scene.search.setting("mode").setMode("TRACER");
        List<BlockMarker> markers = scene.markers();
        assertEquals(1, markers.size());
        assertEquals(11.0, markers.get(0).distance);
        assertTrue(markers.get(0).tracer);
        assertFalse(markers.get(0).outline);
        assertFalse(markers.get(0).fill);
        scene.search.setting("distance").setNumber(8);
        assertTrue(scene.markers().isEmpty());
        scene.search.setting("distance").setNumber(12);
        scene.search.setting("chance").setNumber(0);
        assertTrue(scene.markers().isEmpty());
    }

    @Test
    void spawnersUseTheirOwnColorAndRespectActiveSearchFilter() {
        BlockScene scene = new BlockScene();
        scene.spawners.setEnabled(true);
        scene.spawners.setting("color").setColor(0xFFCC2233);
        scene.add("minecraft:stone", 0, 0, 9);
        scene.add("minecraft:Mob_Spawner", 0, 0, 10);
        assertEquals(1, scene.markers().size());
        assertEquals(0xFFCC2233, scene.markers().get(0).color);
        scene.blocks.setEnabled(true);
        List<BlockMarker> markers = scene.markers();
        assertEquals(2, markers.size());
        assertEquals(0xFFCC2233, markers.get(0).color);
        assertEquals(scene.blocks.color(), markers.get(1).color);
        scene.search.setEnabled(true);
        assertTrue(scene.markers().isEmpty());
        scene.search.setting("list").setText("spawner");
        assertEquals(0xFFCC2233, scene.markers().get(0).color);
    }

    @Test
    void blockListMatchesIdsWithoutPropertiesAndRespectsBlacklist() {
        BlockScene scene = new BlockScene();
        scene.blocks.setEnabled(true);
        scene.blocks.setting("list").setText("stone");
        scene.add("minecraft:stone[variant=stone]", 0, 0, 8);
        scene.add("minecraft:gold_ore", 0, 0, 10);
        assertEquals(8, scene.markers().get(0).distance);
        scene.blocks.setting("blacklist").setBool(true);
        assertEquals(10, scene.markers().get(0).distance);
    }

    @Test
    void blockLimitCountsOnlyVisibleMarkersAndNeverExceeds256() {
        BlockScene scene = new BlockScene();
        scene.blocks.setEnabled(true);
        for (int i = 0; i < 300; i++) scene.add("minecraft:stone", i % 20 - 10, i / 20 - 7, 32);
        scene.add("minecraft:stone", 0, 0, -5);
        scene.blocks.setting("limit").setNumber(3);
        assertEquals(3, scene.markers().size());
        scene.blocks.setting("limit").setNumber(512);
        assertEquals(256, scene.markers().size());
    }

    @Test
    void blockOverlaySkipsInactiveAndUnavailableSources() {
        BlockScene scene = new BlockScene();
        List<String> calls = new ArrayList<>();
        HudSource unavailable = (HudSource) Proxy.newProxyInstance(HudSource.class.getClassLoader(),
                new Class<?>[]{HudSource.class}, (proxy, method, args) -> {
                    calls.add(method.getName());
                    if ("blockRecords".equals(method.getName())) return scene.bridge.blockRecords();
                    throw new IllegalStateException("no camera");
                });
        assertTrue(OverlayRenderer.blockMarkers(unavailable, scene.modules, 800, 600).isEmpty());
        scene.blocks.setEnabled(true);
        assertTrue(OverlayRenderer.blockMarkers(unavailable, scene.modules, 0, 600).isEmpty());
        assertTrue(OverlayRenderer.blockMarkers(null, scene.modules, 800, 600).isEmpty());
        assertTrue(calls.isEmpty());
        assertTrue(scene.markers().isEmpty());
        scene.add(new Object() {
            @Override public String toString() { throw new IllegalStateException("no state ID"); }
        }, 0, 0, 8);
        assertEquals(1, scene.markers().size());
        assertTrue(OverlayRenderer.blockMarkers(unavailable, scene.modules, 800, 600).isEmpty());
        assertEquals(Arrays.asList("blockRecords", "eyeX"), calls);
    }

    @Test
    void blockVisibilityHonorsNearPlaneBoundary() {
        float[] view = CameraMath.viewMatrix(0, 0, 0, 0, 0);
        double near = 0.05f;
        assertTrue(OverlayRenderer.espVisible(view, 0, 0, near));
        assertFalse(OverlayRenderer.espVisible(view, 0, 0, Math.nextDown(near)));
        assertFalse(OverlayRenderer.espVisible(view, 0, 0, -1));
    }

    @Test
    void searchQueryMatchesIncludesAndRejectsExclusionsCaseInsensitively() {
        SearchQueryModel.Query query = SearchQueryModel.parse(" ORE, gold -DIAMOND ");
        assertEquals(Arrays.asList("ore", "gold"), query.include);
        assertEquals(Collections.singletonList("diamond"), query.exclude);
        assertTrue(SearchQueryModel.matches(query, "minecraft:iron_ore"));
        assertTrue(SearchQueryModel.matches(query, "minecraft:GOLD_BLOCK"));
        assertFalse(SearchQueryModel.matches(query, "minecraft:diamond_ore"));
        assertFalse(SearchQueryModel.matches(query, "minecraft:stone"));
        assertTrue(SearchQueryModel.matches("-diamond", "minecraft:stone"));
        assertTrue(SearchQueryModel.matches("", "minecraft:stone"));
        assertFalse(SearchQueryModel.matches("", null));
    }

    @Test
    void hudSourceBlockRecordsDefaultToAnEmptyList() {
        HudSource source = new HudSource() {
            @Override public void fillArmor(dev.aac.core.modules.hud.ArmorStatusModel model) { }
            @Override public void fillPotions(dev.aac.core.modules.hud.PotionStatusModel model) { }
            @Override public String targetName() { return null; }
            @Override public double targetHealth() { return -1; }
            @Override public boolean hasTarget() { return false; }
            @Override public List<EspTarget> espTargets() { return Collections.emptyList(); }
            @Override public double eyeX() { return 0; }
            @Override public double eyeY() { return 0; }
            @Override public double eyeZ() { return 0; }
            @Override public float cameraYaw() { return 0; }
            @Override public float cameraPitch() { return 0; }
            @Override public float fovDegrees() { return 70; }
        };
        assertNotNull(source.blockRecords());
        assertTrue(source.blockRecords().isEmpty());
    }

    @Test
    void searchMarkersUseFallbackColorWithoutBlockEsp() {
        BlockScene scene = new BlockScene();
        scene.search.setEnabled(true);
        scene.search.setting("list").setText("diamond");
        scene.add("minecraft:diamond_ore", 0, 0, 10);
        List<BlockMarker> markers = scene.markers();
        assertEquals(1, markers.size());
        assertEquals(0xFFFFD454, markers.get(0).color);
        assertTrue(markers.get(0).outline);
        assertFalse(markers.get(0).fill);
        assertFalse(markers.get(0).tracer);
    }

    @Test
    void blockMarkersPreferRecentRecordsWhenTheLimitIsReached() {
        BlockScene scene = new BlockScene();
        scene.blocks.setEnabled(true);
        scene.blocks.setting("distance").setNumber(32);
        scene.blocks.setting("limit").setNumber(2);
        scene.add("minecraft:stone", 0, 0, 8);
        scene.add("minecraft:stone", 0, 0, 10);
        scene.add("minecraft:stone", 0, 0, 12);
        List<BlockMarker> markers = scene.markers();
        assertEquals(2, markers.size());
        assertEquals(12.0, markers.get(0).distance);
        assertEquals(10.0, markers.get(1).distance);
    }

    private static EspTarget playerAt(double distance) {
        return new EspTarget(0, 0, distance, 0.6, 1.8, "Alex", 20, true, distance);
    }

    @Test
    void protectionRequiresAnEnabledModuleRealNameAndNonblankAlias() {
        NameProtectModule protection = new NameProtectModule();
        String line = "Target: Alex";
        assertEquals(line, OverlayRenderer.protectText(null, line));
        protection.setEnabled(true);
        assertEquals(line, OverlayRenderer.protectText(protection, line));
        protection.setRealName("Alex");
        assertNull(OverlayRenderer.protectText(protection, null));
        assertEquals("Target: You", OverlayRenderer.protectText(protection, line));
        protection.setting("alias").setText("");
        assertEquals(line, OverlayRenderer.protectText(protection, line));
        protection.setting("alias").setText("  \t");
        assertEquals(line, OverlayRenderer.protectText(protection, line));
        protection.setting("alias").setText("Guest");
        protection.setEnabled(false);
        assertEquals(line, OverlayRenderer.protectText(protection, line));
    }

    @Test
    void protectionUsesLiveNamesAndLiteralAliasesIgnoringCase() {
        NameProtectModule protection = new NameProtectModule();
        protection.setEnabled(true);
        protection.setRealName("Alex");
        protection.setting("alias").setText("$1");
        assertEquals("Duel: $1 vs $1", OverlayRenderer.protectText(protection, "Duel: ALEX vs alex"));
        protection.setting("alias").setText("Guest");
        assertEquals("Target: Guest", OverlayRenderer.protectText(protection, "Target: aLeX"));
        protection.setRealName("Sam");
        assertEquals("Duel: Alex vs Guest", OverlayRenderer.protectText(protection, "Duel: Alex vs SAM"));
    }

    @Test
    void protectionPreservesHudHeadingsAndTargetIdentityWhenNamesMatchLabels() {
        NameProtectModule protection = new NameProtectModule();
        protection.setEnabled(true);
        protection.setting("alias").setText("Guest");
        protection.setRealName("Target");
        TargetInfoModel target = new TargetInfoModel();
        target.begin("TARGET");
        TargetInfoModel.Snapshot snapshot = target.snapshot(0L);
        assertEquals("Target: Guest", OverlayRenderer.protectHeading(protection, target.lines(snapshot).get(0)));
        assertEquals("TARGET", snapshot.name);

        DuelInfoModule duel = new DuelInfoModule();
        duel.setEnabled(true);
        protection.setRealName("Duel");
        assertEquals("No duel", OverlayRenderer.protectHeading(protection, duel.lines().get(0)));
        duel.begin("Duel", "Sam");
        assertEquals("Duel: Guest vs Sam", OverlayRenderer.protectHeading(protection, duel.lines().get(0)));
    }

    @Test
    void friendColorRequiresAnEnabledHighlightAndMatchingPlayer() {
        FriendsModule friends = new FriendsModule();
        friends.addFriend("  aLeX  ");
        friends.setting("color").setColor(0x804488CC);
        int fallback = 0xFF123456;
        EspTarget player = playerAt(8);
        assertEquals(fallback, OverlayRenderer.friendColor(null, player, fallback));
        assertEquals(fallback, OverlayRenderer.friendColor(friends, player, fallback));
        friends.setEnabled(true);
        assertEquals(0x804488CC, OverlayRenderer.friendColor(friends, player, fallback));
        EspTarget mob = new EspTarget(0, 0, 8, 0.6, 1.8, "Alex", 20, false, 8);
        EspTarget unnamed = new EspTarget(0, 0, 8, 0.6, 1.8, null, 20, true, 8);
        assertEquals(fallback, OverlayRenderer.friendColor(friends, mob, fallback));
        assertEquals(fallback, OverlayRenderer.friendColor(friends, unnamed, fallback));
        assertEquals(fallback, OverlayRenderer.friendColor(friends, null, fallback));
        friends.setting("highlight").setBool(false);
        assertEquals(fallback, OverlayRenderer.friendColor(friends, player, fallback));
        friends.setting("highlight").setBool(true);
        friends.removeFriend("Alex");
        assertEquals(fallback, OverlayRenderer.friendColor(friends, player, fallback));
    }

    @Test
    void nametagsUseTheAliasForDisplayAndTheOriginalNameForFriendColor() {
        NameProtectModule protection = new NameProtectModule();
        protection.setRealName("ALEX");
        protection.setting("alias").setText("Guest");
        protection.setEnabled(true);
        NametagsModule tags = new NametagsModule();
        tags.setEnabled(true);
        FriendsModule friends = new FriendsModule();
        friends.setEnabled(true);
        friends.setting("color").setColor(0x804488CC);
        EspTarget player = playerAt(8);
        assertEquals("Alex 20.0hp", OverlayRenderer.nametagLabel(null, player));
        assertEquals("Guest 20.0hp", OverlayRenderer.nametagLabel(protection, player));
        friends.addFriend("Guest");
        assertEquals(tags.color(), OverlayRenderer.nametagColor(tags, player, friends));
        friends.addFriend("Alex");
        assertEquals(friends.color(), OverlayRenderer.nametagColor(tags, player, friends));
        assertEquals(0x404488CC, OverlayRenderer.nametagColor(tags, playerAt(48), friends));
        assertEquals(0, OverlayRenderer.nametagColor(tags, playerAt(64), friends));
        tags.setEnabled(false);
        assertEquals(0, OverlayRenderer.nametagColor(tags, player, friends));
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
        assertEquals(EspGeometry.BOX, OverlayRenderer.espGeometry(null, players, player));
    }

    @Test
    void playerAndTracerVisibilityAreIndependentAndTagsUseRealStats() {
        EspTarget hidden = EspTarget.living(0, 0, 8, 0.6, 1.8, "Alex", 15, 30, true, 8,
                false, true, false, 13, "Pickaxe");
        assertEquals(0.5, hidden.healthRatio());
        EspTracersModule traces = new EspTracersModule();
        PlayerEspModule players = new PlayerEspModule();
        traces.setEnabled(true);
        players.setEnabled(true);
        assertEquals(EspGeometry.NONE, OverlayRenderer.espGeometry(traces, players, hidden));
        players.setting("show_invisible").setBool(true);
        assertEquals(EspGeometry.BOX, OverlayRenderer.espGeometry(traces, players, hidden));
        players.setting("through_walls").setBool(false);
        traces.setting("show_invisible").setBool(true);
        assertEquals(EspGeometry.NONE, OverlayRenderer.espGeometry(traces, players, hidden));
        traces.setting("through_walls").setBool(true);
        assertEquals(EspGeometry.BOX_AND_TRACER, OverlayRenderer.espGeometry(traces, players, hidden));
        NametagsModule tags = new NametagsModule();
        tags.setEnabled(true);
        tags.setting("show_items").setBool(true);
        tags.setting("show_armor").setBool(true);
        assertEquals(Arrays.asList("Alex", "HP: 15.0/30.0", "8.0m", "Armor: 13", "Item: Pickaxe"),
                OverlayRenderer.nametagLabels(null, tags, hidden));
        EspTarget local = EspTarget.living(0, 0, 8, 0.6, 1.8, "Me", -1, 20, true, 8,
                true, false, true, -1, null);
        assertEquals(0, OverlayRenderer.nametagColor(tags, local));
        assertEquals(EspGeometry.BOX, OverlayRenderer.espGeometry(traces, players, local));
        players.setting("render_self").setBool(false);
        assertEquals(EspGeometry.NONE, OverlayRenderer.espGeometry(traces, players, local));
        traces.setting("render_self").setBool(true);
        assertEquals(EspGeometry.BOX_AND_TRACER, OverlayRenderer.espGeometry(traces, players, local));
        assertEquals(Arrays.asList("Me", "8.0m"), OverlayRenderer.nametagLabels(null, tags, local));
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
    void hudAnchorsYieldToSavedEditorPositions() {
        HudEditorState layout = new HudEditorState();
        HudLayout.Box right = OverlayRenderer.placeWidget(layout, HudEditorState.COMPASS, 800, 600,
                100, 20, 4, 52, HudLayout.Anchor.TOP_RIGHT, 8, 12);
        assertEquals(new HudLayout.Box(692, 12, 100, 20), right);
        layout.place(HudEditorState.COMPASS, 37, 49, 100, 20, 800, 600);
        HudLayout.Box saved = OverlayRenderer.placeWidget(layout, HudEditorState.COMPASS, 800, 600,
                100, 20, 4, 52, HudLayout.Anchor.TOP_RIGHT, 8, 12);
        assertEquals(new HudLayout.Box(45, 61, 100, 20), saved);
        HudLayout.Box fallback = OverlayRenderer.placeWidget(null, "unknown", 800, 600,
                20, 12, 4, 7, null, 3, 5);
        assertEquals(new HudLayout.Box(7, 12, 20, 12), fallback);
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
