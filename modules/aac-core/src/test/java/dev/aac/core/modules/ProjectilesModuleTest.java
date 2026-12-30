package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests projectile ESP settings, drawing modes and entity filters. */
final class ProjectilesModuleTest {
    private final ProjectilesModule module = new ProjectilesModule();

    @Test
    void registersRenderModuleWithExpectedDefaults() {
        assertEquals("projectiles", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals(12, module.settings().size());
        assertArrayEquals(new String[] {"BOX", "LINE", "BOTH"}, module.setting("mode").modes());
        assertEquals("BOX", module.setting("mode").asModeName());
        assertEquals(Setting.Kind.COLOR, module.setting("color").kind());
        assertEquals(0xFFFFAA00, module.color());
        assertEquals(48.0, module.setting("distance").asNumber());
        assertTrue(module.setting("arrows").asBool());
        assertTrue(module.setting("throwables").asBool());
        assertTrue(module.setting("pearls").asBool());
    }

    @Test
    void distanceHasExpectedBoundsAndStep() {
        Setting distance = module.setting("distance");
        assertEquals(8.0, distance.min());
        assertEquals(128.0, distance.max());
        assertEquals(8.0, distance.step());
    }

    @Test
    void drawingFlagsFollowSelectedMode() {
        assertTrue(module.drawBox());
        assertFalse(module.drawLine());

        module.setting("mode").setMode("LINE");
        assertFalse(module.drawBox());
        assertTrue(module.drawLine());

        module.setting("mode").setMode("BOTH");
        assertTrue(module.drawBox());
        assertTrue(module.drawLine());
    }

    @Test
    void drawsSupportedProjectileTypesCaseInsensitively() {
        module.setEnabled(true);
        assertTrue(module.shouldDraw("Arrow", 10.0));
        assertTrue(module.shouldDraw("minecraft:snowball", 10.0));
        assertTrue(module.shouldDraw("Thrown_Egg", 10.0));
        assertTrue(module.shouldDraw("EnderPearl", 10.0));
        assertFalse(module.shouldDraw("minecraft:fireball", 10.0));
    }

    @Test
    void eachProjectileSettingFiltersItsOwnType() {
        module.setEnabled(true);
        module.setting("arrows").setBool(false);
        module.setting("throwables").setBool(false);
        module.setting("pearls").setBool(false);

        assertFalse(module.shouldDraw("arrow", 10.0));
        assertFalse(module.shouldDraw("snowball", 10.0));
        assertFalse(module.shouldDraw("egg", 10.0));
        assertFalse(module.shouldDraw("pearl", 10.0));
    }

    @Test
    void drawsOnlyWhileEnabledAndForNonNullEntityNames() {
        assertFalse(module.shouldDraw("arrow", 10.0));
        module.setEnabled(true);
        assertTrue(module.shouldDraw("arrow", 10.0));
        assertFalse(module.shouldDraw(null, 10.0));
        module.setEnabled(false);
        assertFalse(module.shouldDraw("arrow", 10.0));
    }

    @Test
    void acceptsPositiveDistancesUpToConfiguredLimit() {
        module.setEnabled(true);
        assertFalse(module.shouldDraw("arrow", -1.0));
        assertFalse(module.shouldDraw("arrow", 0.0));
        assertTrue(module.shouldDraw("arrow", Double.MIN_VALUE));
        assertTrue(module.shouldDraw("arrow", 48.0));
        assertFalse(module.shouldDraw("arrow", Math.nextUp(48.0)));

        module.setting("distance").setNumber(8.0);
        assertTrue(module.shouldDraw("arrow", 8.0));
        assertFalse(module.shouldDraw("arrow", 8.1));
        module.setting("distance").setNumber(128.0);
        assertTrue(module.shouldDraw("arrow", 128.0));
        assertFalse(module.shouldDraw("arrow", 129.0));
    }

    @Test
    void colorSettingCanBeChangedAndReset() {
        module.setting("color").setColor(0x80123456);
        assertEquals(0x80123456, module.color());
        module.resetSettings();
        assertEquals(0xFFFFAA00, module.color());
    }
}
