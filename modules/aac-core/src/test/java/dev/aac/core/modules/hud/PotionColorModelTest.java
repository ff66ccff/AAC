package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests potion effect color lookup and formatting. */
class PotionColorModelTest {
    @Test
    void returnsExpectedColorsForPotionIds() {
        assertEquals(0xFF7CAFC6, PotionColorModel.colorFor(1));
        assertEquals(0xFF8BA6B0, PotionColorModel.colorFor(2));
        assertEquals(0xFFFF6B6B, PotionColorModel.colorFor(6));
        assertEquals(0xFFFF6B6B, PotionColorModel.colorFor(7));
        assertEquals(0xFF5AB05A, PotionColorModel.colorFor(26));
        assertEquals(0xFFA05A5A, PotionColorModel.colorFor(27));
    }

    @Test
    void formatsColorAsUppercaseRgbHex() {
        assertEquals("#7CAFC6", PotionColorModel.colorHex(1));
        assertEquals("#FF6B6B", PotionColorModel.colorHex(6));
        assertEquals("#9A9AA0", PotionColorModel.colorHex(999));
    }

    @Test
    void clampsAlphaAndPreservesRgb() {
        assertEquals(0x007CAFC6, PotionColorModel.withAlpha(0xFF7CAFC6, -10));
        assertEquals(0x807CAFC6, PotionColorModel.withAlpha(0x127CAFC6, 128));
        assertEquals(0xFF7CAFC6, PotionColorModel.withAlpha(0x007CAFC6, 300));
    }

    @Test
    void returnsDefaultForUnknownIds() {
        assertEquals(0xFF9A9AA0, PotionColorModel.colorFor(0));
        assertEquals(0xFF9A9AA0, PotionColorModel.colorFor(-1));
        assertEquals(0xFF9A9AA0, PotionColorModel.colorFor(28));
    }

    @Test
    void allMappedColorsAreOpaque() {
        for (int potionId = 1; potionId <= 27; potionId++) {
            assertTrue((PotionColorModel.colorFor(potionId) >>> 24) == 0xFF,
                    "Potion id " + potionId + " should be opaque");
        }
    }
}
