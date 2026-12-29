package dev.aac.core.modules;

import dev.aac.core.modules.hud.CapeModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure logic tests for freecam/freelook/rearview/cape/clear_water/inventory_blur additions. */
final class RenderCameraFeatureTest {
    @Test
    void freeCamMoveVectorFollowsMinecraftYawConvention() {
        double[] forward = FreeCamModule.moveVector(0.0f, 1.0, 0.0);
        assertEquals(0.0, forward[0], 1e-9);
        assertEquals(1.0, forward[1], 1e-9);

        double[] right = FreeCamModule.moveVector(0.0f, 0.0, 1.0);
        assertEquals(-1.0, right[0], 1e-9);
        assertEquals(0.0, right[1], 1e-9);

        double[] eastForward = FreeCamModule.moveVector(90.0f, 1.0, 0.0);
        assertEquals(-1.0, eastForward[0], 1e-9);
        assertEquals(0.0, eastForward[1], 1e-9);

        double[] northRight = FreeCamModule.moveVector(90.0f, 0.0, 1.0);
        assertEquals(0.0, northRight[0], 1e-9);
        assertEquals(-1.0, northRight[1], 1e-9);
    }

    @Test
    void freeCamStepScalesBySpeedAndRespectsActiveState() {
        FreeCamModule module = new FreeCamModule();
        module.setting("speed").setNumber(2.0);
        module.setPosition(10.0, 64.0, -3.0);
        module.step(0.0f, 1.0, 0.0, 1.0);
        assertArrayEquals(new double[] {10.0, 64.0, -3.0}, module.position(), 0.0);

        module.onKey(true);
        module.step(0.0f, 1.0, 0.0, 1.0);
        assertArrayEquals(new double[] {10.0, 64.0 + 0.215 * 2.0, -3.0 + 0.215 * 2.0},
                module.position(), 1e-9);
    }

    @Test
    void freeLookModuleExposesSavedRealView() {
        FreeLookModule module = new FreeLookModule();
        FakeGame game = new FakeGame();
        game.yaw = 33.0f;
        game.pitch = -12.0f;
        module.onKey(true, game);
        assertEquals(33.0f, module.savedYaw(), 0.0f);
        assertEquals(-12.0f, module.savedPitch(), 0.0f);
        game.yaw = 50.0f;
        module.onKey(false, game);
        assertFalse(module.isActive());
    }

    @Test
    void rearviewCameraRotatesOppositeAndWrapsYaw() {
        RearviewModule module = new RearviewModule();
        assertEquals(180.0f, module.cameraYaw(0.0f), 0.0f);
        assertEquals(-170.0f, module.cameraYaw(10.0f), 0.0f);
        assertEquals(0.0f, module.cameraYaw(180.0f), 0.0f);
        assertEquals(-30.0f, module.cameraPitch(-30.0f), 0.0f);
    }

    @Test
    void capeModelBuildsPlayerSpecificOptifineUrlAndKeepsExistingCapes() {
        assertEquals("http://s.optifine.net/capes/player.png",
                CapeModel.textureUrl(CapeModel.Cape.OPTIFINE, ""));
        assertEquals("http://s.optifine.net/capes/Alex_123.png",
                CapeModel.textureUrl(CapeModel.Cape.OPTIFINE, "", "Alex_123"));
        assertEquals("http://s.optifine.net/capes/player.png",
                CapeModel.textureUrl(CapeModel.Cape.OPTIFINE, "", "../bad name"));
        assertEquals("", CapeModel.sanitizePlayerName("invalid name"));
        assertTrue(CapeModel.keepExistingCape(CapeModel.Cape.MOJANG, true));
        assertTrue(CapeModel.keepExistingCape(CapeModel.Cape.OPTIFINE, true));
        assertFalse(CapeModel.keepExistingCape(CapeModel.Cape.CUSTOM, true));
        assertFalse(CapeModel.keepExistingCape(CapeModel.Cape.MOJANG, false));
    }

    @Test
    void capeModuleResolvesPlayerNameForOptifine() {
        CapeModule module = new CapeModule();
        module.setEnabled(true);
        module.setting("mode").setMode("OPTIFINE");
        assertEquals(CapeModel.Cape.OPTIFINE, module.capeType());
        assertEquals("http://s.optifine.net/capes/Steve.png",
                module.textureUrlForPlayer("Steve"));
        module.setEnabled(false);
        assertEquals("", module.textureUrlForPlayer("Steve"));
    }

    @Test
    void clearWaterFogColorFollowsModeAndTint() {
        ClearWaterModule module = new ClearWaterModule();
        assertArrayEquals(new float[] {0.88f, 0.95f, 1.0f}, module.fogColor(), 1e-6f);
        module.setting("mode").setMode("TINTED");
        module.setting("color").setColor(0xFF12AB34);
        assertArrayEquals(new float[] {0x12 / 255.0f, 0xAB / 255.0f, 0x34 / 255.0f},
                module.fogColor(), 1e-6f);
    }

    @Test
    void inventoryBlurLevelsAndDimensionsRespectRadiusAndMode() {
        InventoryBlurModule module = new InventoryBlurModule();
        module.setEnabled(true);
        module.setting("radius").setNumber(6.0);
        assertEquals(3, module.blurLevels());
        assertEquals(0.6f, module.blurAlpha(), 1e-6f);
        assertEquals(800, InventoryBlurModule.scaledDimension(6400, 3));
        assertEquals(1, InventoryBlurModule.scaledDimension(4, 5));

        module.setting("mode").setMode("DIM");
        assertEquals(0, module.blurLevels());
        assertEquals(0.0f, module.blurAlpha(), 0.0f);
    }
}
