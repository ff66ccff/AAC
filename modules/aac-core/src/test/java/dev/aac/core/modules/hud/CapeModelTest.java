package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CapeModelTest {
    @Test
    void returnsExpectedTextureUrlsForAllCapeSources() {
        assertEquals("", CapeModel.textureUrl(CapeModel.Cape.NONE, "https://custom.example/cape.png"));
        assertEquals("", CapeModel.textureUrl(CapeModel.Cape.CUSTOM, "  \t"));
        assertEquals("", CapeModel.textureUrl(CapeModel.Cape.CUSTOM, null));
        assertEquals("https://custom.example/cape.png",
                CapeModel.textureUrl(CapeModel.Cape.CUSTOM, "https://custom.example/cape.png"));
        assertEquals("https://textures.minecraft.net/texture/2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933",
                CapeModel.textureUrl(CapeModel.Cape.MOJANG, "ignored"));
        assertEquals("http://s.optifine.net/capes/player.png",
                CapeModel.textureUrl(CapeModel.Cape.OPTIFINE, "ignored"));
    }

    @Test
    void enablesConfiguredCapesWithoutElytra() {
        assertFalse(CapeModel.isEnabled(CapeModel.Cape.NONE, false));
        assertTrue(CapeModel.isEnabled(CapeModel.Cape.CUSTOM, false));
        assertTrue(CapeModel.isEnabled(CapeModel.Cape.MOJANG, false));
        assertTrue(CapeModel.isEnabled(CapeModel.Cape.OPTIFINE, false));
    }

    @Test
    void disablesEveryCapeWhileWearingElytra() {
        for (CapeModel.Cape cape : CapeModel.Cape.values()) {
            assertFalse(CapeModel.isEnabled(cape, true));
        }
    }
}
