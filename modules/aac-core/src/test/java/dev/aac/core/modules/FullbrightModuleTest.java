package dev.aac.core.modules;

import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the fullbright settings and requested gamma behavior. */
final class FullbrightModuleTest {
    @Test
    void gammaBehaviorFollowsEnabledStateAndMode() {
        FullbrightModule module = new FullbrightModule();
        assertEquals(7.25f, module.gammaToApply(7.25f), 0.0f);
        assertEquals(1.0f, module.targetGamma(), 0.0f);

        module.setEnabled(true);
        assertEquals(10.0f, module.targetGamma(), 0.0f);
        assertEquals(10.0f, module.gammaToApply(2.0f), 0.0f);
        assertEquals(12.0f, module.gammaToApply(12.0f), 0.0f);

        module.setting("gamma").setNumber(13.5);
        assertEquals(13.5f, module.targetGamma(), 0.0f);
        module.setting("mode").setMode("NIGHT_VISION");
        assertEquals(16.0f, module.targetGamma(), 0.0f);
        assertEquals(16.0f, module.gammaToApply(3.0f), 0.0f);
    }

    @Test
    void nightVisionAndSettingVisibilityFollowModeAndEnabledState() {
        FullbrightModule module = new FullbrightModule();
        Setting gamma = module.setting("gamma");
        Setting nightVision = module.setting("night_vision");

        assertFalse(module.wantsNightVision());
        assertTrue(gamma.isVisible());
        assertFalse(nightVision.isVisible());

        module.setEnabled(true);
        module.setting("mode").setMode("NIGHT_VISION");
        assertTrue(module.wantsNightVision());
        assertFalse(gamma.isVisible());
        assertTrue(nightVision.isVisible());

        nightVision.setBool(false);
        assertFalse(module.wantsNightVision());
        nightVision.setBool(true);
        module.setEnabled(false);
        assertFalse(module.wantsNightVision());
    }
}
