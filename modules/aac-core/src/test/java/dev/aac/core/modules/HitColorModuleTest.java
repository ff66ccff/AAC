package dev.aac.core.modules;

import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HitColorModuleTest {
    @Test
    void exposesIdentityAndCustomDefaults() {
        HitColorModule module = new HitColorModule();

        assertEquals("hit_color", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("CUSTOM", module.setting("mode").asModeName());
        assertEquals(0xFFFF3333, module.setting("color").asColor());
        assertEquals(0xFFFFAA00, module.setting("hurt_color").asColor());
        assertEquals(-1, module.colorFor(false));
        assertEquals(-1, module.colorFor(true));
    }

    @Test
    void normalModeDoesNotOverrideTheColor() {
        HitColorModule module = new HitColorModule();
        module.setEnabled(true);
        module.setting("mode").setMode("NORMAL");

        assertEquals(-1, module.colorFor(false));
        assertEquals(-1, module.colorFor(true));
    }

    @Test
    void customModeUsesNormalAndHurtColors() {
        HitColorModule module = new HitColorModule();
        module.setEnabled(true);

        assertEquals(0xFFFF3333, module.colorFor(false));
        assertEquals(0xFFFFAA00, module.colorFor(true));

        module.setting("color").setColor(0xFF123456);
        module.setting("hurt_color").setColor(0xFF654321);
        assertEquals(0xFF123456, module.colorFor(false));
        assertEquals(0xFF654321, module.colorFor(true));
    }
}
