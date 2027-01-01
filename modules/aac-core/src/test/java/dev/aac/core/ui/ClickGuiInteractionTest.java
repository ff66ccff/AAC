package dev.aac.core.ui;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ClickGuiInteractionTest {
    private final ClickGuiState gui = new ClickGuiState();

    private static AacModule row(String id, Category category) {
        return new AacModule() {
            @Override public String id() { return id; }
            @Override public Category category() { return category; }
        };
    }

    @Test
    void upAndDownWrapWithinFilteredRowsWhenThePreviousSelectionIsHidden() {
        AacModule first = row("item_first", Category.COMBAT);
        AacModule other = row("other", Category.COMBAT);
        AacModule last = row("item_last", Category.HUD);
        List<AacModule> all = Arrays.asList(first, other, last);
        gui.selectModule(other.id());
        gui.scrollSettingsBy(3, 5);
        gui.setSearch("item_");
        List<AacModule> results = gui.visibleModules(all);

        assertEquals(-1, gui.selectedIndex(results));
        assertSame(last, gui.cycleModule(results, -1));
        assertEquals(0, gui.scrollSettings());
        assertSame(first, gui.cycleModule(results, 1));
        assertEquals(0, gui.selectedIndex(results));
        assertSame(last, gui.cycleModule(results, -1));
        assertEquals(last.id(), gui.selectedModuleId());
        assertEquals(Category.COMBAT, gui.selectedCategory());
        assertFalse(first.isEnabled() || other.isEnabled() || last.isEnabled());
    }

    @Test
    void clearingAnEmptyResultRestartsNavigationAtTheFirstVisibleRow() {
        AacModule first = row("first", Category.COMBAT);
        List<AacModule> all = Arrays.asList(first, row("second", Category.COMBAT));
        gui.scrollModulesBy(4, 5);
        gui.scrollColumnBy(Category.COMBAT, 2, 5);
        gui.scrollColumnBy(Category.HUD, 3, 5);
        gui.setSearch("no-match");
        assertEquals(0, gui.scrollModules());
        assertEquals(0, gui.scrollColumn(Category.COMBAT));
        assertEquals(0, gui.scrollColumn(Category.HUD));
        assertNull(gui.cycleModule(gui.visibleModules(all), -1));
        assertNull(gui.cycleModule(gui.visibleModules(all), 1));
        assertNull(gui.selectedModuleId());

        gui.setSearch("");
        assertSame(first, gui.cycleModule(gui.visibleModules(all), 1));
    }

    @Test
    void switchingFieldsAndReopeningAfterResetUsesTheCurrentSettingValue() {
        Setting title = Setting.text("title", "original");
        Setting note = Setting.text("note", "second");
        title.setText("custom");
        gui.beginTextEdit(title);
        assertEquals("custom", gui.textEditingBuffer());
        gui.setTextEditingBuffer("draft");
        gui.beginTextEdit(note);
        assertFalse(gui.isEditingText(title));
        assertTrue(gui.isEditingText(note));
        assertEquals("second", gui.textEditingBuffer());
        assertEquals("custom", title.asText());

        gui.beginTextEdit(null);
        assertFalse(gui.isEditingText());
        assertEquals("", gui.textEditingBuffer());
        title.reset();
        gui.beginTextEdit(title);
        assertEquals("original", gui.textEditingBuffer());
    }

    @Test
    void resettingDuringHudDragDiscardsLateMovementAndRestoresDefaultHitArea() {
        HudEditorState hud = new HudEditorState();
        hud.place("label", 80, 40, 20, 10, 200, 100);
        assertTrue(hud.beginDrag("label", 82, 43, 5, 5, 20, 10));
        hud.reset();
        assertFalse(hud.drag(100, 60, 20, 10, 200, 100));
        assertNull(hud.position("label"));
        assertFalse(hud.beginDrag("label", 82, 43, 5, 5, 20, 10));
        assertTrue(hud.beginDrag("label", 7, 8, 5, 5, 20, 10));
        assertTrue(hud.drag(50, 30, 20, 10, 200, 100));
        assertArrayEquals(new int[]{48, 27}, hud.position("label"));
    }
}
