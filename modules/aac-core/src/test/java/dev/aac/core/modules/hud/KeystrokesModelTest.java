package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeystrokesModelTest {
    @Test
    void tracksPressAndReleaseAndIgnoresNullKeys() {
        KeystrokesModel model = new KeystrokesModel();
        assertFalse(model.isDown(KeystrokesModel.Key.W));
        model.press(KeystrokesModel.Key.W, true, 10L);
        assertTrue(model.isDown(KeystrokesModel.Key.W));
        model.press(KeystrokesModel.Key.SPACE, true, 20L);
        assertTrue(model.isDown(KeystrokesModel.Key.SPACE));
        model.release(KeystrokesModel.Key.W);
        assertFalse(model.isDown(KeystrokesModel.Key.W));
        model.press(null, true, 30L);
        model.release(null);
        assertFalse(model.isDown(null));
    }

    @Test
    void countsClicksInSlidingOneSecondWindow() {
        KeystrokesModel model = new KeystrokesModel();
        model.click(KeystrokesModel.Key.LMB, 0L);
        model.click(KeystrokesModel.Key.LMB, 0L);
        model.click(KeystrokesModel.Key.LMB, 0L);
        assertTrue(model.isDown(KeystrokesModel.Key.LMB));
        assertEquals(3.0D, model.cps(KeystrokesModel.Key.LMB, 0L));
        assertEquals(3.0D, model.cps(KeystrokesModel.Key.LMB, 1000000000L));
        assertEquals(0.0D, model.cps(KeystrokesModel.Key.LMB, 1200000000L));
    }

    @Test
    void expiresOldClicksAndKeepsRecentMixedClicks() {
        KeystrokesModel model = new KeystrokesModel();
        model.click(KeystrokesModel.Key.RMB, 0L);
        model.click(KeystrokesModel.Key.RMB, 500000000L);
        model.click(KeystrokesModel.Key.RMB, 1000000000L);
        assertEquals(3.0D, model.cps(KeystrokesModel.Key.RMB, 1000000000L));
        model.click(KeystrokesModel.Key.RMB, 1200000000L);
        assertEquals(3.0D, model.cps(KeystrokesModel.Key.RMB, 1200000000L));
        assertEquals(2.0D, model.cps(KeystrokesModel.Key.RMB, 1500000001L));
        assertEquals(0.0D, model.cps(KeystrokesModel.Key.W, 1500000001L));
    }

    @Test
    void resetClearsStateAndClickHistory() {
        KeystrokesModel model = new KeystrokesModel();
        model.press(KeystrokesModel.Key.A, true, 0L);
        model.click(KeystrokesModel.Key.LMB, 0L);
        model.reset();
        assertFalse(model.isDown(KeystrokesModel.Key.A));
        assertFalse(model.isDown(KeystrokesModel.Key.LMB));
        assertEquals(0.0D, model.cps(KeystrokesModel.Key.LMB, 0L));
    }
}
