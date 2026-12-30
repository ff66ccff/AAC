package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PotionStatusModelTest {
    @Test
    void ticksFiniteEffectsAndRemovesExpiredEffects() {
        PotionStatusModel model = new PotionStatusModel();
        model.set(new PotionStatusModel.Effect("Strength", 0, 100, false));
        model.set(new PotionStatusModel.Effect("Speed", 1, 40, false));
        model.tick(20);
        assertEquals(Arrays.asList("Speed II 0:01", "Strength I 0:04"), model.lines(true));
        model.tick(40);
        assertEquals(Arrays.asList("Strength I 0:02"), model.lines(true));
        assertEquals(1, model.count());
    }

    @Test
    void keepsInfiniteEffectsAndReplacesByName() {
        PotionStatusModel model = new PotionStatusModel();
        model.set(new PotionStatusModel.Effect("Strength", 0, 0, false));
        model.set(new PotionStatusModel.Effect("Strength", 1, -1, true));
        model.tick(1000);
        assertEquals(1, model.count());
        assertEquals(Arrays.asList("Strength II **:** (ambient)"), model.lines(true));
    }

    @Test
    void formatsSortedNamesAmplifiersAndDurationSwitch() {
        PotionStatusModel model = new PotionStatusModel();
        model.set(new PotionStatusModel.Effect("Strength", 1, 1660, false));
        model.set(new PotionStatusModel.Effect("Haste", 10, 200, false));
        model.set(new PotionStatusModel.Effect("Absorption", 0, 0, false));

        assertEquals(Arrays.asList("Absorption I **:**", "Haste 11 0:10", "Strength II 1:23"),
                model.lines(true));
        assertEquals(Arrays.asList("Absorption I", "Haste 11", "Strength II"), model.lines(false));
    }

    @Test
    void appendsAmbientMarkerAndClearsAllEffects() {
        PotionStatusModel model = new PotionStatusModel();
        model.set(new PotionStatusModel.Effect("Night Vision", 0, 1200, true));
        assertEquals(Arrays.asList("Night Vision I 1:00 (ambient)"), model.lines(true));
        assertEquals(Arrays.asList("Night Vision I (ambient)"), model.lines(false));
        assertEquals(1, model.count());
        model.clear();
        assertEquals(0, model.count());
        assertEquals(0, model.lines(true).size());
    }

    @Test
    void suppliesOneColorPerLineAndFallsBackToKnownPotionColors() {
        PotionStatusModel model = new PotionStatusModel();
        model.set(new PotionStatusModel.Effect("Strength", 0, 100, false, 0xFF112233));
        model.set(new PotionStatusModel.Effect("Speed", 0, 100, false));
        model.set(new PotionStatusModel.Effect("Ambient", 0, 100, true, 0xFF445566));
        model.setMaxEffects(10);

        assertEquals(2, model.lines(true, false).size());
        java.util.List<Integer> visible = model.lineColors(true, false);
        assertEquals(2, visible.size());
        assertEquals(0xFF7CAFC6, visible.get(0).intValue());
        assertEquals(0xFF112233, visible.get(1).intValue());
        java.util.List<Integer> all = model.lineColors(true, true);
        assertEquals(0xFF445566, all.get(0).intValue());
    }
}
