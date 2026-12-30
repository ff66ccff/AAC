package dev.aac.game;

import dev.aac.core.modules.InventoryBlurModule;
import dev.aac.core.modules.ProjectilesModule;
import dev.aac.core.state.ModuleManager;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RemainingWiringTest {
    @Test
    void projectileTargetsFilterForeignEntitiesAndKeepTypeLabels() {
        List<Object> raw = new ArrayList<Object>();
        raw.add(new EntityArrow());
        raw.add(new EntitySnowball());
        raw.add(new EntityEgg());
        raw.add(new EntityEnderPearl());
        raw.add(new EntityFireball());
        raw.add(new EntityTrident());
        raw.add(new EntityItem());
        raw.add(null);
        raw.add("not an entity");
        NameResolver names = new NameResolver(NameResolver.Mode.NAMED, null);

        List<EspTarget> targets = VanillaBridge.projectileTargetsFrom(raw, names, 0.0, 0.0, 0.0);

        assertEquals(6, targets.size());
        assertEquals("Fireball", targets.get(4).name);
        assertEquals("Trident", targets.get(5).name);
        assertEquals("Arrow", targets.get(0).name);
        assertEquals("Snowball", targets.get(1).name);
        assertEquals("Egg", targets.get(2).name);
        assertEquals("Ender Pearl", targets.get(3).name);
        assertTrue(targets.get(0).distance > 0.0);
    }

    @Test
    void projectileMarkersRespectModuleFiltersColorAndMode() {
        ModuleManager modules = new ModuleManager();
        ProjectilesModule module = new ProjectilesModule();
        modules.register(module);
        module.setEnabled(true);
        final List<EspTarget> projectiles = Arrays.asList(
                new EspTarget(0.5, 0.5, 8.5, 0.5, 0.5, "Arrow", 0, false, 0, ""),
                new EspTarget(0.5, 0.5, -8.5, 0.5, 0.5, "Arrow", 0, false, 0, ""),
                new EspTarget(0.5, 0.5, 8.5, 0.5, 0.5, "Fireball", 0, false, 0, ""));
        HudSource source = source(0.5, 0.5, 0.5, projectiles,
                Collections.singletonList("Title"));

        List<OverlayRenderer.EspMarker> markers = OverlayRenderer.projectileMarkers(source, modules, 800, 600);

        assertEquals(1, markers.size());
        OverlayRenderer.EspMarker marker = markers.get(0);
        assertEquals(0xFFFFAA00, marker.color);
        assertEquals("Arrow", marker.label);
        assertTrue(marker.outline);
        assertFalse(marker.tracer);
        module.setting("mode").setMode("LINE");
        OverlayRenderer.EspMarker line = OverlayRenderer.projectileMarkers(source, modules, 800, 600).get(0);
        assertFalse(line.outline);
        assertTrue(line.tracer);
        module.setting("arrows").setBool(false);
        assertTrue(OverlayRenderer.projectileMarkers(source, modules, 800, 600).isEmpty());
    }

    @Test
    void scoreboardLinesReadSidebarAndSortByPoints() {
        NameResolver names = new NameResolver(NameResolver.Mode.NAMED, null);

        List<String> lines = VanillaBridge.scoreboardLinesFrom(new FakeWorld(), names);

        assertEquals(Arrays.asList("TEAM", "Alex: 12", "Steve: 4"), lines);
        assertTrue(VanillaBridge.scoreboardLinesFrom(new FakeWorldNoSidebar(), names).isEmpty());
        assertTrue(VanillaBridge.scoreboardLinesFrom(null, names).isEmpty());
    }

    @Test
    void inventoryOverlayUsesModuleModeOpacityAndDetectsContainerScreens() {
        InventoryBlurModule module = new InventoryBlurModule();
        assertEquals(0, OverlayRenderer.inventoryOverlayArgb(module));
        module.setEnabled(true);
        module.setting("mode").setMode("DIM");
        module.setting("opacity").setNumber(0.5);
        assertEquals(0x80000000, OverlayRenderer.inventoryOverlayArgb(module));
        module.setting("mode").setMode("BLUR");
        int blur = OverlayRenderer.inventoryOverlayArgb(module);
        assertTrue((blur >>> 24) > 0 && (blur >>> 24) < 0x80);
        assertTrue(OverlayRenderer.isInventoryScreen(new GuiInventory(), null));
        assertTrue(OverlayRenderer.isInventoryScreen(new GuiChest(), null));
        assertFalse(OverlayRenderer.isInventoryScreen(new Object(), null));
        assertFalse(OverlayRenderer.isInventoryScreen(null, null));
    }

    private static HudSource source(final double ex, final double ey, final double ez,
                                    final List<EspTarget> projectiles, final List<String> scoreboard) {
        return (HudSource) Proxy.newProxyInstance(HudSource.class.getClassLoader(),
                new Class<?>[]{HudSource.class}, (proxy, method, args) -> {
                    String name = method.getName();
                    if ("projectileTargets".equals(name)) return projectiles;
                    if ("scoreboardLines".equals(name)) return scoreboard;
                    if ("espTargets".equals(name)) return Collections.emptyList();
                    if ("itemTargets".equals(name)) return Collections.emptyList();
                    if ("storageTargets".equals(name)) return Collections.emptyList();
                    if ("blockRecords".equals(name)) return Collections.emptyList();
                    if ("eyeX".equals(name)) return ex;
                    if ("eyeY".equals(name)) return ey;
                    if ("eyeZ".equals(name)) return ez;
                    if ("cameraYaw".equals(name)) return 0f;
                    if ("cameraPitch".equals(name)) return 0f;
                    if ("fovDegrees".equals(name)) return 70f;
                    if ("hasTarget".equals(name)) return false;
                    if ("targetName".equals(name)) return null;
                    if ("targetHealth".equals(name)) return -1.0;
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) return false;
                    if (type == int.class) return 0;
                    if (type == double.class) return 0.0;
                    if (type == float.class) return 0f;
                    if (type == long.class) return 0L;
                    return null;
                });
    }

    private static final class EntityArrow {
        double posX = 0.5, posY = 64, posZ = 8.5;
        double width = 0.5, height = 0.5;
    }

    private static final class EntitySnowball {
        double posX = 0.5, posY = 64, posZ = 9.5;
        double width = 0.25, height = 0.25;
    }

    private static final class EntityEgg {
        double posX = 0.5, posY = 64, posZ = 10.5;
        double width = 0.25, height = 0.25;
    }

    private static final class EntityEnderPearl {
        double posX = 0.5, posY = 64, posZ = 11.5;
        double width = 0.25, height = 0.25;
    }

    private static final class EntityFireball { }
    private static final class EntityTrident { }

    private static final class EntityItem {
        double posX, posY, posZ;
        double width = 0.25, height = 0.25;
    }

    private static final class FakeScore {
        private final String name;
        private final int points;

        FakeScore(String name, int points) {
            this.name = name;
            this.points = points;
        }

        public String getPlayerName() {
            return name;
        }

        public int getScorePoints() {
            return points;
        }
    }

    private static final class FakeObjective {
        public String getDisplayName() {
            return "TEAM";
        }
    }

    private static class FakeScoreboard {
        final FakeObjective objective = new FakeObjective();

        public FakeObjective getObjectiveInDisplaySlot(int slot) {
            return slot == 1 ? objective : null;
        }

        public Collection<FakeScore> getSortedScores(FakeObjective objective) {
            return Arrays.asList(new FakeScore("Steve", 4), new FakeScore("Alex", 12));
        }
    }

    private static final class FakeWorld {
        final FakeScoreboard scoreboard = new FakeScoreboard();

        public FakeScoreboard getScoreboard() {
            return scoreboard;
        }
    }

    private static final class FakeWorldNoSidebar {
        public FakeScoreboard getScoreboard() {
            return new FakeScoreboard() {
                @Override
                public FakeObjective getObjectiveInDisplaySlot(int slot) {
                    return null;
                }
            };
        }
    }

    private static final class GuiInventory {
    }

    private static final class GuiChest {
    }
}
