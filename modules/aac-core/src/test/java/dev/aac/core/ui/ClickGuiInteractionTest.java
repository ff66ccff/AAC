package dev.aac.core.ui;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Json;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiEditor.Channel;
import dev.aac.core.ui.ClickGuiEditor.Popup;
import dev.aac.core.ui.ClickGuiState.Filter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClickGuiInteractionTest {
    private final ClickGuiState gui = new ClickGuiState();
    private final ClickGuiEditor editor = gui.editor();
    private final ClickGuiPreferences prefs = gui.preferences();

    static final class Demo extends AacModule {
        final Setting key = add(Setting.key("key", -1));
        @Override public String id() { return "demo"; }
        @Override public Category category() { return Category.COMBAT; }
    }

    @Test
    void filtersUseVisibleFieldsAndReflectChangesWithoutReopening() {
        Demo m = new Demo();
        List<AacModule> all = Arrays.<AacModule>asList(m);
        gui.setFilter(Filter.PENDING);
        assertSame(m, gui.navigate(all, 1, false));
        m.key.visibleWhen(() -> false);
        assertNull(gui.navigate(all, 1, false));
        gui.setFilter(Filter.ENABLED);
        assertNull(gui.navigate(all, 1, false));
        m.setEnabled(true);
        assertSame(m, gui.navigate(all, 1, false));
        gui.setFilter(Filter.BOUND);
        assertNull(gui.navigate(all, 1, false));
        m.setKeybind(1003);
        assertSame(m, gui.navigate(all, 1, true));
        assertEquals("demo", gui.selectedModuleId());
        gui.setFilter(Filter.RECENT);
        assertSame(m, gui.navigate(all, 1, false));
        gui.setFilter(Filter.FAVORITES);
        assertNull(gui.navigate(all, 1, false));
        prefs.toggleFavorite("demo");
        assertSame(m, gui.navigate(all, -1, false));
        prefs.toggleFavorite("demo");
        assertNull(gui.navigate(all, 1, false));
    }

    @Test
    void persistenceSeparatesFilteredScrollAndClampsBadPreferences() {
        Category c = Category.COMBAT;
        gui.scrollColumnBy(c, 81, 300);
        gui.setCategoryOpen(c, false);
        gui.setSearch("test");
        gui.scrollColumnBy(c, 22, 100);
        gui.setSearch("");
        assertEquals(81, gui.scrollColumn(c));
        gui.setOpen(false);
        prefs.visit("demo");
        prefs.toggleFavorite("demo");
        prefs.setSound(true);
        prefs.cycleAccent();
        prefs.setOpacity(80);
        prefs.setBlur(9);
        for (int i = 0; i < 10; i++) prefs.rememberColor(i);
        prefs.rememberColor(6);
        assertEquals(6, prefs.colorCount());
        assertEquals(6, prefs.color(0));
        Map<String, Object> data = Json.asObject(Json.parse(Json.stringify(gui.layoutToMap())));
        Map<String, Object> options = Json.asObject(data.get("preferences"));
        options.put("volume", 800);
        data.put("preferences", options);
        ClickGuiState loaded = new ClickGuiState();
        loaded.loadLayout(data);
        assertFalse(loaded.isCategoryOpen(c));
        assertEquals(81, loaded.scrollColumn(c));
        ClickGuiPreferences copy = loaded.preferences();
        assertTrue(copy.favorite("demo"));
        assertTrue(copy.recent("demo"));
        assertTrue(copy.sound());
        assertEquals(100, copy.volume());
        assertEquals(80, copy.opacity());
        assertEquals(3, copy.blur());
        assertEquals(prefs.accent(), copy.accent());
        assertEquals(6, copy.color(0));
    }

    @Test
    void dragSnapsToNeighborsAndCoastsOnlyWithRecentMotion() {
        Category c = Category.COMBAT;
        gui.beginPanelDrag(c.id(), 12, 44);
        gui.dragPanel(3, 45, 100);
        assertEquals(0, gui.guideX());
        assertEquals(44, gui.guideY());
        gui.dragPanel(144, 65, 120);
        assertEquals(146, gui.panelX(c));
        gui.dragPanel(185, 100, 140);
        assertTrue(gui.endPanelDrag(145));
        gui.advance(220);
        assertEquals(198.5f, gui.panelX(c), .01f);
        gui.advance(300);
        assertEquals(203, gui.panelX(c));
        assertEquals(-1, gui.guideX());
        gui.beginPanelDrag(c.id(), 203, 118);
        gui.dragPanel(210, 120, 400);
        gui.dragPanel(240, 125, 420);
        gui.endPanelDrag(600);
        gui.advance(700);
        assertEquals(240, gui.panelX(c));
        gui.resetPanel(c);
        assertEquals(12, gui.panelX(c));
    }

    @Test
    void hsvAndHexPreserveAlphaAndRejectPartialEdits() {
        Setting color = Setting.color("color", 0x80123456);
        editor.open(Popup.COLOR, color);
        type("#00FF00");
        assertEquals(0x8000FF00, editor.argb());
        editor.adjust(Channel.HUE, 2f / 3, 0, prefs);
        assertEquals(0x800000FF, editor.argb());
        editor.adjust(Channel.ALPHA, 0, 0, prefs);
        assertEquals(0x000000FF, editor.argb());
        editor.adjust(Channel.SV, 0, 0, prefs);
        assertEquals(0x00FFFFFF, editor.argb());
        type("FFF");
        assertFalse(editor.apply(prefs));
        assertEquals(0x80123456, color.asColor());
        assertEquals(0, prefs.colorCount());
        type("#01000000");
        assertTrue(editor.apply(prefs));
        assertEquals(0x01000000, color.asColor());
        assertEquals("#01000000", ClickGuiEditor.hex(prefs.color(0)));
    }

    @Test
    void typedValueUsesSettingStepAndBoundsWithoutRoundingToTwoPlaces() {
        Setting value = Setting.number("speed", 0, -1, 1, .001);
        editor.open(Popup.NUMBER, value);
        type("-.1236");
        assertTrue(editor.apply(prefs));
        assertEquals("-0.124", ClickGuiEditor.number(value.asNumber()));
        editor.open(Popup.NUMBER, value);
        type("100");
        assertTrue(editor.apply(prefs));
        assertEquals(1, value.asNumber());
    }

    private void type(String input) {
        for (char c : input.toCharArray()) editor.type(String.valueOf(c), false);
    }
}
