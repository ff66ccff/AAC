package dev.aac.game;

import dev.aac.core.modules.FreeCamModule;
import dev.aac.core.modules.InventoryBlurModule;
import dev.aac.core.modules.render.RenderMath;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.*;

class SettingEffectsTest {
    @Test
    void fadeIsFrameRateIndependentAndReversesOnClose() {
        InventoryBlurModule blur = new InventoryBlurModule();
        blur.setEnabled(true);
        blur.setting("fade").setBool(true);
        blur.setting("fade_speed").setNumber(0.1);
        InventoryFade fade = new InventoryFade();
        assertEquals(0f, fade.update(blur, true, 1L));
        assertEquals(0.1f, fade.update(blur, true, 50000001L), 0.0001f);
        assertEquals(0.2f, fade.update(blur, true, 100000001L), 0.0001f);
        assertEquals(0.15f, fade.update(blur, false, 125000001L), 0.0001f);
        assertEquals(0f, fade.update(blur, false, 300000001L));
        blur.setting("fade").setBool(false);
        assertEquals(blur.renderAlpha(), fade.update(blur, true, 300000002L));
        assertEquals(0f, fade.update(null, true, 300000003L));
    }

    @Test
    void tintUsesOriginalPixelsAndPreservesTransparency() {
        BufferedImage source = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        source.setRGB(0, 0, 0x80FF8040);
        assertSame(source, CapeTint.apply(source, 0xFFFFFFFF));
        assertEquals(0x40804000, CapeTint.apply(source, 0x80808000).getRGB(0, 0));
        assertEquals(0x80FF8040, source.getRGB(0, 0));
    }

    @Test
    void changingCapeColorUsesTheOriginalAndTracksEachTextureSeparately() {
        CapeTint cache = new CapeTint();
        BufferedImage source = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        assertTrue(cache.matches("one", 0xFFFFFFFF));
        cache.uploaded("one", source, 0xFFAA0000);
        assertSame(source, cache.original("one"));
        assertFalse(cache.matches("one", 0xFFFFFFFF));
        cache.uploaded("two", source, 0xFF123456);
        assertNull(cache.original("one"));
        assertTrue(cache.matches("one", 0xFFAA0000));
        assertFalse(cache.matches("two", 0xFFAA0000));
    }

    @Test
    void onlyAnExtendedPlayerContainerHasAnOffhand() {
        assertEquals(-1, VanillaBridge.offhandIndex(false, 45));
        assertEquals(-1, VanillaBridge.offhandIndex(true, 46));
        assertEquals(-1, VanillaBridge.offhandIndex(false, 47));
        assertEquals(45, VanillaBridge.offhandIndex(false, 46));
    }

    @Test
    void tracerRequiresActiveCameraAndVisiblePlayer() {
        FreeCamModule cam = new FreeCamModule();
        cam.setEnabled(true);
        cam.onKey(true);
        assertNull(FreeCamTracer.project(cam, 0, 0, 5, 0, 0, 70, 800, 600));
        cam.setting("tracers").setBool(true);
        RenderMath.Projected point = FreeCamTracer.project(cam, 0, 0, 5, 0, 0, 70, 800, 600);
        assertNotNull(point);
        assertEquals(400f, point.screenX, 0.01f);
        assertNull(FreeCamTracer.project(cam, 0, 0, -5, 0, 0, 70, 800, 600));
        assertNull(FreeCamTracer.project(cam, 1000, 0, 5, 0, 0, 70, 800, 600));
        cam.onKey(false);
        assertNull(FreeCamTracer.project(cam, 0, 0, 5, 0, 0, 70, 800, 600));
    }
}
