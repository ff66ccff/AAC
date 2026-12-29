package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests clear water settings and render behavior. */
final class ClearWaterModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        ClearWaterModule module = new ClearWaterModule();

        assertEquals("clear_water", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("CLEAR", module.setting("mode").asModeName());
        assertEquals(0.25, module.setting("opacity").asNumber(), 0.0);
        assertEquals(0xFF3355FF, module.tint());
        assertEquals(Setting.Kind.MODE, module.setting("mode").kind());
        assertEquals(Setting.Kind.NUMBER, module.setting("opacity").kind());
        assertEquals(Setting.Kind.COLOR, module.setting("color").kind());
        assertEquals(0.05, module.setting("opacity").min(), 0.0);
        assertEquals(1.0, module.setting("opacity").max(), 0.0);
        assertEquals(0.05, module.setting("opacity").step(), 0.0);
    }

    @Test
    void disabledModuleUsesOriginalFogDensity() {
        ClearWaterModule module = new ClearWaterModule();

        assertEquals(1.0f, module.waterFogDensity(), 0.0f);
        assertFalse(module.enabledForRender());
    }

    @Test
    void clearModeRemovesWaterFogWhenEnabled() {
        ClearWaterModule module = new ClearWaterModule();
        module.setEnabled(true);

        assertEquals(0.0f, module.waterFogDensity(), 0.0f);
        assertTrue(module.enabledForRender());
    }

    @Test
    void tintedModeUsesConfiguredOpacityAndTint() {
        ClearWaterModule module = new ClearWaterModule();
        module.setEnabled(true);
        module.setting("mode").setMode("TINTED");
        module.setting("opacity").setNumber(0.65);
        module.setting("color").setColor(0xFF12AB34);

        assertEquals(0.65f, module.waterFogDensity(), 0.000001f);
        assertEquals(0xFF12AB34, module.tint());
    }
}
