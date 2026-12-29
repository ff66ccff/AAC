package dev.aac.core.modules.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Tests empty input, null elements, and mutable display options of the text HUD model. */
class TextGuiModelEdgeTest {
    @Test
    void emptyAndNullInputsProduceEmptyOrSkippedResults() {
        TextGuiModel model = new TextGuiModel(false, false, false);

        assertTrue(model.entries(null).isEmpty());
        assertEquals(0, model.count(null));

        List<TextGuiModel.Entry> entries = model.entries(Arrays.asList(
                null,
                new TextGuiModel.ModuleView("module.id", null, null, 0x12345678)));
        assertEquals(1, entries.size());
        assertEquals("module.id", entries.get(0).name);
        assertTrue(entries.get(0).category == null);
        assertEquals(0x12345678, entries.get(0).colorArgb);
    }

    @Test
    void widthHandlesNullEntriesAndRejectsNullMeasurers() {
        TextGuiModel model = new TextGuiModel(false, false, false);
        List<TextGuiModel.Entry> entries = Arrays.asList(
                null, new TextGuiModel.Entry("abc", "HUD", 1));
        TextGuiModel.TextMeasurer measurer = new TextGuiModel.TextMeasurer() {
            @Override
            public int width(String text) {
                return text.length();
            }
        };

        assertEquals(7, model.width(entries, measurer, 2));
        assertEquals(0, model.width(Collections.<TextGuiModel.Entry>emptyList(), null, 2));
        assertThrows(IllegalArgumentException.class,
                () -> model.width(entries, null, 2));
    }

    @Test
    void settersApplyCategoryPrefixAndReverseTheFinalList() {
        TextGuiModel model = new TextGuiModel(false, false, false);
        List<TextGuiModel.ModuleView> modules = Arrays.asList(
                new TextGuiModel.ModuleView("a", "A", "Combat", 1),
                new TextGuiModel.ModuleView("b", "B", "Movement", 2));

        model.setShowCategory(true);
        model.setShowCount(true);
        model.setReverse(true);

        List<TextGuiModel.Entry> entries = model.entries(modules);
        assertEquals(Arrays.asList("[Movement] B", "[Combat] A"), names(entries));
        assertEquals(2, model.count(entries));
    }

    private static List<String> names(List<TextGuiModel.Entry> entries) {
        java.util.ArrayList<String> result = new java.util.ArrayList<String>();
        for (TextGuiModel.Entry entry : entries) {
            result.add(entry.name);
        }
        return result;
    }
}
