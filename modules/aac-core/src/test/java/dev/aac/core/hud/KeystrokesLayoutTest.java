package dev.aac.core.hud;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.aac.core.modules.hud.KeystrokesModel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeystrokesLayoutTest {
    @Test
    void laysOutKeysInExpectedOrderAndCoordinates() {
        List<KeystrokesLayout.KeyBox> boxes = KeystrokesLayout.boxes(10, 20, 16, 2);

        assertEquals(7, boxes.size());
        assertEquals(Arrays.asList("W", "A", "S", "D", "SPACE", "LMB", "RMB"),
                Arrays.asList(boxes.get(0).label, boxes.get(1).label, boxes.get(2).label,
                        boxes.get(3).label, boxes.get(4).label, boxes.get(5).label,
                        boxes.get(6).label));
        assertEquals(new KeystrokesLayout.KeyBox("W", 28, 20, 16, 16), boxes.get(0));
        assertEquals(new KeystrokesLayout.KeyBox("A", 10, 38, 16, 16), boxes.get(1));
        assertEquals(new KeystrokesLayout.KeyBox("S", 28, 38, 16, 16), boxes.get(2));
        assertEquals(new KeystrokesLayout.KeyBox("D", 46, 38, 16, 16), boxes.get(3));
        assertEquals(new KeystrokesLayout.KeyBox("SPACE", 10, 56, 52, 16), boxes.get(4));
        assertEquals(new KeystrokesLayout.KeyBox("LMB", 10, 74, 25, 16), boxes.get(5));
        assertEquals(new KeystrokesLayout.KeyBox("RMB", 37, 74, 25, 16), boxes.get(6));
    }

    @Test
    void keyBoxUsesValueEquality() {
        KeystrokesLayout.KeyBox box = new KeystrokesLayout.KeyBox("W", 1, 2, 16, 16);
        assertEquals(box, new KeystrokesLayout.KeyBox("W", 1, 2, 16, 16));
        assertEquals(box.hashCode(), new KeystrokesLayout.KeyBox("W", 1, 2, 16, 16).hashCode());
    }

    @Test
    void isPressedDelegatesToModel() {
        KeystrokesModel model = new KeystrokesModel();
        assertFalse(KeystrokesLayout.isPressed(KeystrokesModel.Key.W, model));
        model.press(KeystrokesModel.Key.W, true, 1L);
        assertTrue(KeystrokesLayout.isPressed(KeystrokesModel.Key.W, model));
    }
}
