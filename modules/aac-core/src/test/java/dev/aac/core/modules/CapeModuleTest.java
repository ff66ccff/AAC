package dev.aac.core.modules;

import dev.aac.core.modules.hud.CapeModel;
import dev.aac.core.state.Category;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests cape source selection, enable state, and elytra visibility. */
final class CapeModuleTest {
    @Test
    void defaultsAndIdentityAreConfigured() {
        CapeModule module = new CapeModule();

        assertEquals("cape", module.id());
        assertEquals(Category.RENDER, module.category());
        assertEquals("NONE", module.setting("mode").asModeName());
        assertEquals("", module.setting("url").asText());
        assertFalse(module.setting("show_elytra").asBool());
        assertEquals("", module.textureUrl(false));
        assertFalse(module.isEnabled(false));
    }

    @Test
    void textureUrlFollowsEachSelectedMode() {
        CapeModule module = new CapeModule();
        module.setEnabled(true);

        assertEquals("", module.textureUrl(false));

        module.setting("mode").setMode("CUSTOM");
        assertEquals("", module.textureUrl(false));
        module.setting("url").setText("https://example.test/cape.png");
        assertEquals("https://example.test/cape.png", module.textureUrl(false));

        module.setting("mode").setMode("MOJANG");
        assertEquals(CapeModel.textureUrl(CapeModel.Cape.MOJANG, ""), module.textureUrl(false));

        module.setting("mode").setMode("OPTIFINE");
        assertEquals(CapeModel.textureUrl(CapeModel.Cape.OPTIFINE, ""), module.textureUrl(false));
    }

    @Test
    void elytraVisibilityRequiresItsSettingAndCapeModelApproval() {
        CapeModule module = new CapeModule();
        module.setEnabled(true);
        module.setting("mode").setMode("CUSTOM");
        module.setting("url").setText("https://example.test/cape.png");

        assertEquals("", module.textureUrl(true));
        assertFalse(module.isEnabled(true));

        module.setting("show_elytra").setBool(true);
        assertEquals("https://example.test/cape.png", module.textureUrl(true));
        assertFalse(module.isEnabled(true));

        assertEquals("https://example.test/cape.png", module.textureUrl(false));
        assertTrue(module.isEnabled(false));
    }

    @Test
    void disablingModuleHidesCapeAndElytra() {
        CapeModule module = new CapeModule();
        module.setEnabled(true);
        module.setting("mode").setMode("MOJANG");
        assertTrue(module.isEnabled(false));

        module.setEnabled(false);

        assertEquals("", module.textureUrl(false));
        assertEquals("", module.textureUrl(true));
        assertFalse(module.isEnabled(false));
        assertFalse(module.isEnabled(true));
    }
}
