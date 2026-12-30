package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests player ESP settings, drawing modes and entity filters. */
final class PlayerEspModuleTest {
    private final PlayerEspModule module = new PlayerEspModule();

    @Test
    void registersRenderModuleWithExpectedDefaults() {
        assertEquals("player_esp", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals(13, module.settings().size());
        assertArrayEquals(new String[] {"BOX", "OUTLINE", "BOTH"}, module.setting("mode").modes());
        assertEquals("BOX", module.setting("mode").asModeName());
        assertEquals(Setting.Kind.COLOR, module.setting("color").kind());
        assertEquals(0xFFFF5555, module.color());
        assertEquals(64.0, module.distance());
        assertFalse(module.setting("tracers").asBool());
        assertTrue(module.setting("players_only").asBool());
        assertEquals(1.0, module.setting("scale").asNumber());
    }

    @Test
    void declaresDistanceAndScaleBoundsAndSteps() {
        Setting distance = module.setting("distance");
        assertEquals(8.0, distance.min());
        assertEquals(256.0, distance.max());
        assertEquals(4.0, distance.step());

        Setting scale = module.setting("scale");
        assertEquals(0.5, scale.min());
        assertEquals(2.0, scale.max());
        assertEquals(0.05, scale.step());
    }

    @Test
    void drawingFlagsFollowModeEvenWhenDisabled() {
        assertTrue(module.drawBox());
        assertFalse(module.drawOutline());

        module.setting("mode").setMode("OUTLINE");
        assertFalse(module.drawBox());
        assertTrue(module.drawOutline());

        module.setting("mode").setMode("BOTH");
        assertTrue(module.drawBox());
        assertTrue(module.drawOutline());
    }

    @Test
    void drawsOnlyWhileEnabled() {
        assertFalse(module.shouldDraw(true, 10.0));
        module.setEnabled(true);
        assertTrue(module.shouldDraw(true, 10.0));
        module.setEnabled(false);
        assertFalse(module.shouldDraw(true, 10.0));
    }

    @Test
    void acceptsOnlyPositiveDistancesUpToAndIncludingTheLimit() {
        module.setEnabled(true);
        assertFalse(module.shouldDraw(true, Double.NaN));
        assertFalse(module.shouldDraw(true, -1.0));
        assertFalse(module.shouldDraw(true, 0.0));
        assertTrue(module.shouldDraw(true, Double.MIN_VALUE));
        assertTrue(module.shouldDraw(true, 64.0));
        assertFalse(module.shouldDraw(true, Math.nextUp(64.0)));
    }

    @Test
    void usesConfiguredDistanceAtBothEndsOfTheSettingRange() {
        module.setEnabled(true);
        module.setting("distance").setNumber(8.0);
        assertEquals(8.0, module.distance());
        assertTrue(module.shouldDraw(true, 8.0));
        assertFalse(module.shouldDraw(true, 9.0));

        module.setting("distance").setNumber(256.0);
        assertEquals(256.0, module.distance());
        assertTrue(module.shouldDraw(true, 256.0));
        assertFalse(module.shouldDraw(true, 257.0));
    }

    @Test
    void disablingPlayersOnlyStillEnforcesDistance() {
        module.setEnabled(true);
        assertFalse(module.shouldDraw(false, 10.0));
        module.setting("players_only").setBool(false);
        assertTrue(module.shouldDraw(false, 10.0));
        assertTrue(module.shouldDraw(true, 10.0));
        assertFalse(module.shouldDraw(false, 65.0));
    }

    @Test
    void colorAndTracersCanBeChangedAndReset() {
        module.setting("color").setColor(0x80123456);
        module.setting("tracers").setBool(true);
        assertEquals(0x80123456, module.color());
        assertTrue(module.setting("tracers").asBool());

        module.resetSettings();
        assertEquals(0xFFFF5555, module.color());
        assertFalse(module.setting("tracers").asBool());
    }
}
