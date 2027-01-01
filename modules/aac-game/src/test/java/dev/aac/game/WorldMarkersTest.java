package dev.aac.game;

import dev.aac.core.modules.ItemEspModule;
import dev.aac.core.modules.ProjectilesModule;
import dev.aac.core.modules.StorageEspModule;
import dev.aac.core.state.ModuleManager;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorldMarkersTest {
    private final ModuleManager modules = new ModuleManager();
    private final ItemEspModule items = new ItemEspModule();
    private final StorageEspModule storage = new StorageEspModule();
    private final ProjectilesModule shots = new ProjectilesModule();

    private final HudSource source = (HudSource) Proxy.newProxyInstance(HudSource.class.getClassLoader(),
            new Class<?>[]{HudSource.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "itemTargets": return Arrays.asList(
                            EspTarget.item(0, 0, 8, "Diamond", "diamond", 12, false),
                            EspTarget.item(0, 0, 9, "Diamond", "diamond", 3, true));
                    case "storageTargets": return Arrays.asList(
                            EspTarget.storage(new double[]{0, 0, 6}, "Chest", "minecraft:chest", true),
                            EspTarget.storage(new double[]{0, 0, 7}, "Chest", "minecraft:chest", false));
                    case "projectileTargets": return Arrays.asList(
                            EspTarget.projectile(0, 0, 5, 0.5, 0.5, "Arrow", 5, false),
                            EspTarget.projectile(0, 0, 8, 0.5, 0.5, "Arrow", 8, true));
                    case "eyeX": case "eyeY": case "eyeZ": return 0.0;
                    case "cameraYaw": case "cameraPitch": return 0f;
                    case "fovDegrees": return 90f;
                    default: throw new AssertionError(method);
                }
            });

    WorldMarkersTest() {
        modules.register(items);
        modules.register(storage);
        modules.register(shots);
        items.setEnabled(true);
        storage.setEnabled(true);
        shots.setEnabled(true);
        storage.setting("ignore_opened").setBool(true);
        storage.setting("limit").setNumber(1);
        items.setting("limit").setNumber(1);
        shots.setting("limit").setNumber(1);
    }

    @Test
    void independentBudgetsAndLabelsRespectVisibilityAndOpenTiles() {
        List<OverlayRenderer.EspMarker> markers = OverlayRenderer.itemStorageMarkers(source, modules, 800, 600);
        assertEquals(2, markers.size());
        assertEquals("Diamond x12", markers.get(0).label);
        items.setting("through_walls").setBool(false);
        items.setting("show_name").setBool(false);
        assertEquals("x3", OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).get(0).label);
        items.setting("show_count").setBool(false);
        assertEquals("", OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).get(0).label);
        storage.setting("limit").setNumber(2);
        assertEquals(2, OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).size());
        storage.setting("ignore_opened").setBool(false);
        assertEquals(3, OverlayRenderer.itemStorageMarkers(source, modules, 800, 600).size());
        shots.setting("limit").setNumber(2);
        assertEquals(2, OverlayRenderer.projectileMarkers(source, modules, 800, 600).size());
        shots.setting("through_walls").setBool(false);
        assertEquals(1, OverlayRenderer.projectileMarkers(source, modules, 800, 600).size());
    }

    @Test
    void targetYawHandlesCardinalsAndUnknownCoordinates() {
        assertEquals(0.0, RenderFacts.yawTo(0, 1), 0.0001);
        assertEquals(-90.0, RenderFacts.yawTo(1, 0), 0.0001);
        assertEquals(90.0, RenderFacts.yawTo(-1, 0), 0.0001);
        assertEquals(180.0, Math.abs(RenderFacts.yawTo(0, -1)), 0.0001);
        assertTrue(Double.isNaN(RenderFacts.yawTo(0, 0)));
        assertTrue(Double.isNaN(RenderFacts.yawTo(Double.NaN, 1)));
    }

    @Test
    void depthIsScopedAndOpenStorageDoesNotConsumeLimit() {
        items.setting("through_walls").setBool(false);
        shots.setting("through_walls").setBool(false);
        shots.setting("mode").setMode("LINE");
        List<String> calls = new ArrayList<>();
        WorldMarkers.Sink sink = (WorldMarkers.Sink) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{WorldMarkers.Sink.class}, (proxy, method, args) -> {
                    calls.add(method.getName() + ":" + (args.length == 1 ? args[0] : args[5]));
                    return null;
                });
        WorldMarkers.draw(sink, source, 0, 0, 0, items, storage, shots);
        // The occluded projectile and item must not displace the HUD's visible targets.
        assertEquals(Arrays.asList("depthTest:true", "line:8.0", "depthTest:true",
                "depthTest:false", "box:8.0", "depthTest:true",
                "depthTest:true", "box:9.125", "depthTest:true"), calls);
    }
}
