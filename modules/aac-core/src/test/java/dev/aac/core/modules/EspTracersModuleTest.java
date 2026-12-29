package dev.aac.core.modules;

import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests tracer defaults and candidate filtering. */
final class EspTracersModuleTest {
    @Test
    void defaultsAndColorAreExposed() {
        EspTracersModule module = new EspTracersModule();

        assertEquals(0xFF00FF00, module.color());
        assertEquals(Setting.Kind.COLOR, module.setting("color").kind());
        assertEquals(0xFF00FF00, module.setting("color").asColor());
        assertTrue(module.setting("players_only").asBool());
        assertFalse(module.setting("through_walls").asBool());
        assertEquals(64.0, module.setting("distance").asNumber(), 0.0);
        assertEquals(8.0, module.setting("distance").min(), 0.0);
        assertEquals(256.0, module.setting("distance").max(), 0.0);
        assertEquals(4.0, module.setting("distance").step(), 0.0);
        assertEquals(1.5, module.setting("width").asNumber(), 0.0);
        assertEquals(0.5, module.setting("width").min(), 0.0);
        assertEquals(4.0, module.setting("width").max(), 0.0);
        assertEquals(0.5, module.setting("width").step(), 0.0);
    }

    @Test
    void filtersByEnabledStateDistancePlayerTypeAndLineOfSight() {
        EspTracersModule module = new EspTracersModule();
        assertFalse(module.shouldDraw(10.0, true, true));

        module.setEnabled(true);
        assertFalse(module.shouldDraw(0.0, true, true));
        assertFalse(module.shouldDraw(Double.NaN, true, true));
        assertTrue(module.shouldDraw(64.0, true, true));
        assertFalse(module.shouldDraw(64.1, true, true));
        assertFalse(module.shouldDraw(10.0, false, true));
        assertFalse(module.shouldDraw(10.0, true, false));

        module.setting("players_only").setBool(false);
        assertTrue(module.shouldDraw(10.0, false, true));
        assertFalse(module.shouldDraw(10.0, false, false));

        module.setting("through_walls").setBool(true);
        assertTrue(module.shouldDraw(10.0, false, false));
    }
}
