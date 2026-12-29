package dev.aac.core.modules;

import dev.aac.core.modules.hud.RadarModel;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests radar settings, target filtering and horizontal range. */
final class RadarModuleTest {
    private final RadarModule module = new RadarModule();

    @Test
    void exposesHudIdentityAndNumericSettings() {
        assertEquals("radar", module.id());
        assertEquals(Category.HUD, module.category());
        Setting range = module.setting("range");
        assertEquals(32.0, range.asNumber());
        assertEquals(8.0, range.min());
        assertEquals(128.0, range.max());
        assertEquals(4.0, range.step());
        Setting scale = module.setting("scale");
        assertEquals(1.0, scale.asNumber());
        assertEquals(0.5, scale.min());
        assertEquals(2.0, scale.max());
        assertEquals(0.05, scale.step());
    }

    @Test
    void circleTracksTheSelectedMode() {
        Setting mode = module.setting("mode");
        assertArrayEquals(new String[] {"CIRCLE", "SQUARE"}, mode.modes());
        assertTrue(module.circle());
        mode.setMode("SQUARE");
        assertFalse(module.circle());
        mode.setMode("CIRCLE");
        assertTrue(module.circle());
    }

    @Test
    void hidesBothTargetTypesWhileDisabled() {
        module.setting("mobs").setBool(true);
        assertNull(blipAt(4.0, true));
        assertNull(blipAt(4.0, false));

        module.setEnabled(true);
        assertNotNull(blipAt(4.0, true));
        assertNotNull(blipAt(4.0, false));
        module.setEnabled(false);
        assertNull(blipAt(4.0, true));
        assertNull(blipAt(4.0, false));
    }

    @Test
    void filtersPlayersAndMobsIndependently() {
        module.setEnabled(true);
        RadarModel.Blip player = blipAt(4.0, true);
        assertNotNull(player);
        assertTrue(player.player);
        assertNull(blipAt(4.0, false));

        module.setting("players").setBool(false);
        assertNull(blipAt(4.0, true));
        assertNull(blipAt(4.0, false));
        module.setting("mobs").setBool(true);
        assertNull(blipAt(4.0, true));
        RadarModel.Blip mob = blipAt(4.0, false);
        assertNotNull(mob);
        assertFalse(mob.player);
    }

    @Test
    void includesRangeBoundaryAndUsesUpdatedRangeForNormalization() {
        module.setEnabled(true);
        assertNotNull(blipAt(32.0, true));
        assertNull(blipAt(33.0, true));

        module.setting("range").setNumber(80.0);
        RadarModel.Blip blip = module.blip("Alex", 10, 64, -5, 30.0f, 50, 164, -5, true);
        assertNotNull(blip);
        assertEquals("Alex", blip.name);
        assertEquals(40.0, blip.distance);
        assertEquals(60.0, blip.angleDeg, 1e-9);
        assertEquals(0.5, blip.normalizedDistance);
        assertNull(blipAt(81.0, true));
    }

    private RadarModel.Blip blipAt(double distance, boolean isPlayer) {
        return module.blip("target", 0, 64, 0, 0.0f, 0, 64, distance, isPlayer);
    }
}
