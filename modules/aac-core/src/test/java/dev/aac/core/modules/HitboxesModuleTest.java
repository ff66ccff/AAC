package dev.aac.core.modules;

import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HitboxesModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        HitboxesModule module = new HitboxesModule();

        assertEquals("hitboxes", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("EXPAND", module.setting("mode").asModeName());
        assertEquals(0.1, module.setting("expand").asNumber(), 0.000001);
        assertEquals(0.0, module.setting("expand").min(), 0.0);
        assertEquals(0.5, module.setting("expand").max(), 0.0);
        assertEquals(0.01, module.setting("expand").step(), 0.0);
        assertTrue(module.setting("expand").isVisible());
        assertTrue(module.setting("players_only").asBool());
        assertEquals(0xFFFF0000, module.setting("color").asColor());
    }

    @Test
    void expansionIsZeroWhenDisabledAndInNormalMode() {
        HitboxesModule module = new HitboxesModule();

        assertEquals(0.0f, module.expandAmount(), 0.0f);
        module.setEnabled(true);
        assertEquals(0.1f, module.expandAmount(), 0.000001f);

        module.setting("mode").setMode("NORMAL");
        assertFalse(module.setting("expand").isVisible());
        assertEquals(0.0f, module.expandAmount(), 0.0f);
    }

    @Test
    void expansionUsesConfiguredValueInExpandMode() {
        HitboxesModule module = new HitboxesModule();
        module.setEnabled(true);
        module.setting("expand").setNumber(0.37);

        assertEquals(0.37f, module.expandAmount(), 0.000001f);
        module.setEnabled(false);
        assertEquals(0.0f, module.expandAmount(), 0.0f);
    }

    @Test
    void shouldDrawRespectsEnabledAndPlayersOnlySettings() {
        HitboxesModule module = new HitboxesModule();

        assertFalse(module.shouldDraw(true, true));
        module.setEnabled(true);
        assertTrue(module.shouldDraw(true, true));
        assertFalse(module.shouldDraw(false, true));
        assertTrue(module.shouldDraw(true, false));
        assertFalse(module.shouldDraw(false, false));

        module.setting("players_only").setBool(false);
        assertTrue(module.shouldDraw(false, true));
        assertTrue(module.shouldDraw(false, false));

        module.setEnabled(false);
        assertFalse(module.shouldDraw(true, true));
        assertFalse(module.shouldDraw(false, false));
    }
}
