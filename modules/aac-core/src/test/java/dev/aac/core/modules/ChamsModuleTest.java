package dev.aac.core.modules;

import dev.aac.core.modules.render.ChamsModel;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests chams settings and rendering decisions. */
final class ChamsModuleTest {
    @Test
    void exposesIdentityAndDefaultSettings() {
        ChamsModule module = new ChamsModule();

        assertEquals("chams", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("FLAT", module.setting("mode").asModeName());
        assertEquals(0xFF00FFFF, module.visibleColor());
        assertEquals(0xFFFF0000, module.hiddenColor());
        assertTrue(module.setting("players_only").asBool());
        assertEquals(1.0, module.setting("opacity").asNumber(), 0.0);
        assertEquals(0.1, module.setting("opacity").min(), 0.0);
        assertEquals(1.0, module.setting("opacity").max(), 0.0);
        assertEquals(0.05, module.setting("opacity").step(), 0.0);
    }

    @Test
    void colorsApplyConfiguredOpacity() {
        ChamsModule module = new ChamsModule();

        module.setting("opacity").setNumber(0.5);

        assertEquals(0x8000FFFF, module.visibleColor());
        assertEquals(0x80FF0000, module.hiddenColor());

        module.setting("visible_color").setColor(0x80112233);
        assertEquals(0x40112233, module.visibleColor());
    }

    @Test
    void shouldRenderRequiresEnabledAndRespectsPlayersOnly() {
        ChamsModule module = new ChamsModule();

        assertFalse(module.shouldRender(true));
        assertFalse(module.shouldRender(false));

        module.setEnabled(true);
        assertTrue(module.shouldRender(true));
        assertFalse(module.shouldRender(false));

        module.setting("players_only").setBool(false);
        assertTrue(module.shouldRender(false));
    }

    @Test
    void renderTypeFollowsModeSetting() {
        ChamsModule module = new ChamsModule();

        assertEquals(ChamsModel.RenderType.FLAT, module.renderType());

        module.setting("mode").setMode("TEXTURED");
        assertEquals(ChamsModel.RenderType.TEXTURED, module.renderType());

        module.setting("mode").setMode("WIREFRAME");
        assertEquals(ChamsModel.RenderType.WIREFRAME, module.renderType());
    }
}
