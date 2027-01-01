package dev.aac.core.modules;

import dev.aac.core.modules.render.CameraMath;
import dev.aac.core.modules.render.RenderCullingModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RenderBoundariesTest {
    @Test
    void lookingStraightUpOrDownPreservesYawAndHandedness() {
        for (float pitch : new float[]{90, -90}) {
            for (float yaw : new float[]{0, 45, 90, -140}) {
                float[] near = CameraMath.viewMatrix(0, 0, 0, yaw, pitch * 0.9999f);
                float[] pole = CameraMath.viewMatrix(0, 0, 0, yaw, pitch);
                assertArrayEquals(near, pole, 0.0002f);
            }
        }
    }

    @Test
    void positionalChanceIsStableAndMonotonic() {
        int shown = 0;
        for (long key = 0; key < 1000; key++) {
            assertFalse(RenderCullingModel.sample(key, 0));
            assertTrue(RenderCullingModel.sample(key, 100));
            if (RenderCullingModel.sample(key, 40)) {
                assertTrue(RenderCullingModel.sample(key, 40));
                assertTrue(RenderCullingModel.sample(key, 50));
                shown++;
            }
        }
        assertTrue(shown > 300 && shown < 500);
    }

    @Test
    void noFogDoesNotInstallCameraAndMissingCapeDoesNotFetchPlaceholder() {
        ClearWaterModule water = new ClearWaterModule();
        water.setEnabled(true);
        water.setting("affect_fog").setBool(false);
        assertFalse(water.enabledForRender());
        assertEquals(1f, water.waterFogDensity());

        CapeModule cape = new CapeModule();
        cape.setEnabled(true);
        cape.setting("mode").setMode("OPTIFINE");
        assertEquals("", cape.textureUrlForPlayer(null));
        assertEquals("", cape.textureUrlForPlayer("../bad"));
        cape.setting("mode").setMode("CUSTOM");
        for (String url : new String[]{"", "https://", "https://bad host/x", "file:/cape", "data:,x"}) {
            cape.setting("url").setText(url);
            assertEquals("", cape.textureUrlForPlayer("Player"));
        }
        cape.setting("url").setText(" https://example.test/cape.png ");
        assertEquals("https://example.test/cape.png", cape.textureUrlForPlayer("Player"));
    }

    @Test
    void disablingFillSuppressesHitOverlayWithoutChangingEntityFilter() {
        HitColorModule hit = new HitColorModule();
        hit.setEnabled(true);
        hit.setting("fill").setBool(false);
        assertTrue(hit.shouldApply(true));
        assertEquals(-1, hit.colorFor(true, 5));
        assertEquals(-1, hit.colorFor(false));
    }
}
