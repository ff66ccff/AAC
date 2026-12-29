package dev.aac.core.modules.hud;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TextGuiModelTest {
    @Test
    void groupsByCategoryAndPreservesOrder() {
        TextGuiModel model = new TextGuiModel(false, false, false);
        List<TextGuiModel.ModuleView> modules = Arrays.asList(
                new TextGuiModel.ModuleView("a", "A", "Combat", 1),
                new TextGuiModel.ModuleView("b", "B", "Movement", 2),
                new TextGuiModel.ModuleView("c", "C", "Combat", 3),
                new TextGuiModel.ModuleView("d", null, "Movement", 4));

        List<TextGuiModel.Entry> entries = model.entries(modules);

        assertEquals(Arrays.asList("A", "C", "B", "d"), names(entries));
        assertEquals(4, model.count(entries));
    }

    @Test
    void reverseReversesTheFinalList() {
        TextGuiModel model = new TextGuiModel(false, false, true);
        List<TextGuiModel.ModuleView> modules = Arrays.asList(
                new TextGuiModel.ModuleView("a", "A", "Combat", 1),
                new TextGuiModel.ModuleView("b", "B", "Movement", 2),
                new TextGuiModel.ModuleView("c", "C", "Combat", 3));

        assertEquals(Arrays.asList("B", "C", "A"), names(model.entries(modules)));
    }

    @Test
    void categoryPrefixAndCountSettingDoNotChangeNamesOrCount() {
        TextGuiModel model = new TextGuiModel(true, true, false);
        List<TextGuiModel.ModuleView> modules = Arrays.asList(
                new TextGuiModel.ModuleView("a", "A", "Combat", 1),
                new TextGuiModel.ModuleView("b", null, "Movement", 2));

        List<TextGuiModel.Entry> entries = model.entries(modules);

        assertEquals(Arrays.asList("[Combat] A", "[Movement] b"), names(entries));
        assertEquals(2, model.count(entries));
        model.setShowCount(false);
        assertEquals(Arrays.asList("[Combat] A", "[Movement] b"), names(model.entries(modules)));
    }

    @Test
    void calculatesWidthAndReturnsZeroForEmptyList() {
        TextGuiModel model = new TextGuiModel(false, false, false);
        List<TextGuiModel.Entry> entries = model.entries(Arrays.asList(
                new TextGuiModel.ModuleView("a", "AB", "Combat", 1),
                new TextGuiModel.ModuleView("b", "ABCDE", "Combat", 2)));

        assertEquals(5 * 6 + 4, model.width(entries, new TextGuiModel.TextMeasurer() {
            @Override
            public int width(String text) {
                return text.length() * 6;
            }
        }, 2));
        assertEquals(0, model.width(Arrays.<TextGuiModel.Entry>asList(),
                new TextGuiModel.TextMeasurer() {
                    @Override
                    public int width(String text) {
                        return text.length() * 6;
                    }
                }, 2));
    }

    private static List<String> names(List<TextGuiModel.Entry> entries) {
        java.util.ArrayList<String> names = new java.util.ArrayList<String>();
        for (TextGuiModel.Entry entry : entries) {
            names.add(entry.name);
        }
        return names;
    }
}


