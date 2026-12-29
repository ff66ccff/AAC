package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AntiDebuffModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        AntiDebuffModule module = new AntiDebuffModule();

        assertEquals("anti_debuff", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("HIDE", module.setting("mode").asModeName());
        assertEquals(0xFFAA00AA, module.tint());
        assertTrue(module.setting("keep_strength").asBool());
    }

    @Test
    void hidesNegativeEffectsExceptStrengthByDefault() {
        AntiDebuffModule module = enabledModule();

        assertTrue(module.shouldHide("poison", false));
        assertFalse(module.shouldHide("strength", false));
        assertFalse(module.shouldHide("StReNgTh", false));
    }

    @Test
    void doesNotHideWhenDisabledPositiveOrUnnamed() {
        AntiDebuffModule module = new AntiDebuffModule();

        assertFalse(module.shouldHide("poison", false));
        module.setEnabled(true);
        assertFalse(module.shouldHide("speed", true));
        assertFalse(module.shouldHide(null, false));
    }

    @Test
    void canHideStrengthAndUpdateTint() {
        AntiDebuffModule module = enabledModule();
        module.setting("keep_strength").setBool(false);
        module.setting("color").setColor(0xFF123456);

        assertTrue(module.shouldHide("strength", false));
        assertEquals(0xFF123456, module.tint());
    }

    @Test
    void modeSettingSupportsTint() {
        AntiDebuffModule module = new AntiDebuffModule();
        Setting mode = module.setting("mode");

        mode.setMode("TINT");

        assertEquals("TINT", mode.asModeName());
    }

    private static AntiDebuffModule enabledModule() {
        AntiDebuffModule module = new AntiDebuffModule();
        module.setEnabled(true);
        return module;
    }
}
