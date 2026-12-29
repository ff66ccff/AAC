package dev.aac.core.modules;

import dev.aac.core.modules.hud.TargetIndicatorModel;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests target indicator settings and model synchronization. */
final class TargetIndicatorModuleTest {
    @Test
    void exposesExpectedIdentityAndDefaults() {
        TargetIndicatorModule module = new TargetIndicatorModule();

        assertEquals("target_indicator", module.id());
        assertEquals(Category.HUD, module.category());
        assertEquals(Setting.Kind.BOOL, module.setting("show_health").kind());
        assertEquals(Setting.Kind.BOOL, module.setting("show_distance").kind());
        assertEquals(Setting.Kind.BOOL, module.setting("show_direction").kind());
        assertEquals(Setting.Kind.NUMBER, module.setting("scale").kind());
        assertEquals(Setting.Kind.COLOR, module.setting("color").kind());
        assertTrue(module.setting("show_health").asBool());
        assertTrue(module.setting("show_distance").asBool());
        assertTrue(module.setting("show_direction").asBool());
        assertEquals(1.0, module.setting("scale").asNumber(), 0.0);
        assertEquals(0.5, module.setting("scale").min(), 0.0);
        assertEquals(2.0, module.setting("scale").max(), 0.0);
        assertEquals(0.05, module.setting("scale").step(), 0.0);
        assertEquals(0xFFFF5555, module.color());

        TargetIndicatorModel model = module.model();
        assertNotNull(model);
        assertTrue(model.showHealth());
        assertTrue(model.showDistance());
        assertTrue(model.showDirection());
        assertEquals(1.0, model.scale(), 0.0);
    }

    @Test
    void synchronizesModelAndColorAfterSettingsChange() {
        TargetIndicatorModule module = new TargetIndicatorModule();
        module.setting("show_health").setBool(false);
        module.setting("show_distance").setBool(false);
        module.setting("show_direction").setBool(false);
        module.setting("scale").setNumber(1.37);
        module.setting("color").setColor(0xFF123456);

        TargetIndicatorModel model = module.model();
        assertFalse(model.showHealth());
        assertFalse(model.showDistance());
        assertFalse(model.showDirection());
        assertEquals(1.35, model.scale(), 0.0);
        assertEquals(0xFF123456, module.color());

        module.setting("show_health").setBool(true);
        module.setting("scale").setNumber(1.8);
        assertTrue(module.model().showHealth());
        assertEquals(1.8, model.scale(), 0.0);
    }

    @Test
    void startsDisabledAndRemainsDisabledUntilEnabled() {
        TargetIndicatorModule module = new TargetIndicatorModule();

        assertFalse(module.isEnabled());
        assertTrue(module.model().showHealth());
        module.setEnabled(true);
        assertTrue(module.isEnabled());
        module.setEnabled(false);
        assertFalse(module.isEnabled());
        assertTrue(module.model().showHealth());
    }
}
