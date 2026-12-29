package dev.aac.core.modules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests the state and angle handling of {@link FreeLookModel}. */
public final class FreeLookModelTest {
    @Test
    void enableSavesViewAndDisableClearsActiveState() {
        FreeLookModel model = new FreeLookModel();

        assertFalse(model.isActive());
        model.enable(45.0f, -20.0f);
        assertTrue(model.isActive());
        assertEquals(45.0f, model.savedYaw());
        assertEquals(-20.0f, model.savedPitch());

        model.disable();
        assertFalse(model.isActive());
        assertEquals(45.0f, model.savedYaw());
        assertEquals(-20.0f, model.savedPitch());
    }

    @Test
    void activeLookUsesSavedViewAndAddsDeltas() {
        FreeLookModel model = new FreeLookModel();
        model.enable(30.0f, -10.0f);

        assertArrayEquals(new float[] {45.0f, 15.0f},
                model.applyLook(999.0f, 999.0f, 15.0f, 25.0f), 0.0f);
        assertArrayEquals(new float[] {0.0f, -30.0f},
                model.applyLook(-999.0f, -999.0f, -30.0f, -20.0f), 0.0f);
    }

    @Test
    void lookWrapsYawAndClampsPitch() {
        FreeLookModel model = new FreeLookModel();
        model.enable(170.0f, 80.0f);

        assertArrayEquals(new float[] {-170.0f, 90.0f},
                model.applyLook(0.0f, 0.0f, 20.0f, 25.0f), 0.0f);
        assertArrayEquals(new float[] {180.0f, -90.0f},
                model.applyLook(0.0f, 0.0f, 10.0f, -200.0f), 0.0f);
    }

    @Test
    void inactiveLookNormalizesCurrentView() {
        FreeLookModel model = new FreeLookModel();

        assertArrayEquals(new float[] {180.0f, 90.0f},
                model.applyLook(-180.0f, 120.0f, 1.0f, 1.0f), 0.0f);
        assertArrayEquals(new float[] {180.0f, -90.0f},
                model.applyLook(540.0f, -120.0f, 1.0f, 1.0f), 0.0f);
    }

    @Test
    void restoreReturnsSavedViewAndResetClearsState() {
        FreeLookModel model = new FreeLookModel();
        model.enable(-135.0f, 55.0f);

        assertArrayEquals(new float[] {-135.0f, 55.0f}, model.restore(), 0.0f);
        assertFalse(model.isActive());

        model.reset();
        assertFalse(model.isActive());
        assertEquals(0.0f, model.savedYaw());
        assertEquals(0.0f, model.savedPitch());
        assertArrayEquals(new float[] {0.0f, 0.0f}, model.restore(), 0.0f);
    }
}
