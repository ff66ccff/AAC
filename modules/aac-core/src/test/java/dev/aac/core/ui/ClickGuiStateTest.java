package dev.aac.core.ui;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Json;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClickGuiStateTest {

    private static final class DummyModule extends AacModule {
        private final String id;
        private final Category category;
        private final Setting primary;
        private final Setting dependent;

        DummyModule(String id, Category category) {
            this.id = id;
            this.category = category;
            this.primary = Setting.mode("mode", 0, "A", "B");
            this.dependent = Setting.number("range", 3.0, 1.0, 6.0, 0.1)
                    .visibleWhen(() -> primary.asMode() == 1);
            add(primary);
            add(dependent);
        }

        @Override public Category category() { return category; }
        @Override public String id() { return id; }
        @Override public void onTick(GameApi game) { }
    }

    private static List<AacModule> sampleModules() {
        return new ArrayList<AacModule>(Arrays.<AacModule>asList(
                new DummyModule("aim_assist", Category.COMBAT),
                new DummyModule("auto_clicker", Category.COMBAT),
                new DummyModule("sprint", Category.MOVEMENT),
                new DummyModule("fullbright", Category.RENDER)));
    }

    @Test
    void openAndCloseResetsTransientState() {
        ClickGuiState s = new ClickGuiState();
        assertFalse(s.isOpen());
        s.setOpen(true);
        s.setHudEditor(true);
        s.setMenuKeyListening(true);
        s.scrollModulesBy(5, 20);
        s.scrollSettingsBy(3, 20);
        assertTrue(s.isOpen());
        assertTrue(s.isHudEditor());
        assertTrue(s.isMenuKeyListening());
        s.setOpen(false);
        assertFalse(s.isOpen());
        assertFalse(s.isHudEditor());
        assertFalse(s.isMenuKeyListening());
        assertEquals(0, s.scrollModules());
        assertEquals(0, s.scrollSettings());
        s.toggleOpen();
        assertTrue(s.isOpen());
        s.toggleOpen();
        assertFalse(s.isOpen());
    }

    @Test
    void vapeStateTracksCategoriesProfilesAndTextEditing() {
        ClickGuiState s = new ClickGuiState();
        assertTrue(s.isCategoryOpen(Category.COMBAT));
        s.toggleCategoryOpen(Category.COMBAT);
        assertFalse(s.isCategoryOpen(Category.COMBAT));
        s.setCategoryOpen(Category.COMBAT, true);
        assertTrue(s.isCategoryOpen(Category.COMBAT));

        s.setProfileMenuOpen(true);
        s.setListeningSettingId("range");
        Setting range = Setting.number("range", 3.0, 1.0, 6.0, 0.1);
        assertTrue(s.isListeningSetting(range));
        s.beginTextEdit(range);
        assertTrue(s.isEditingText(range));
        s.setTextEditingBuffer("abc");
        assertEquals("abc", s.textEditingBuffer());
        s.setOpen(false);
        assertFalse(s.isProfileMenuOpen());
        assertFalse(s.isEditingText());
        assertFalse(s.isListeningSetting(range));
    }

    @Test
    void categorySelectionAndCyclingWrapsAndResetsSelection() {
        ClickGuiState s = new ClickGuiState();
        assertEquals(Category.COMBAT, s.selectedCategory());
        s.selectModule("aim_assist");
        s.scrollModulesBy(4, 10);
        s.selectCategory(Category.HUD);
        assertEquals(Category.HUD, s.selectedCategory());
        assertNull(s.selectedModuleId());
        assertEquals(0, s.scrollModules());

        s.cycleCategory(1);
        assertEquals(Category.COMBAT, s.selectedCategory());
        s.cycleCategory(-1);
        assertEquals(Category.HUD, s.selectedCategory());
        s.cycleCategory(-1);
        assertEquals(Category.INVENTORY, s.selectedCategory());
        s.cycleCategory(6);
        assertEquals(Category.INVENTORY, s.selectedCategory());
        s.selectCategory(null);
        assertEquals(Category.INVENTORY, s.selectedCategory());
    }

    @Test
    void searchMatchesLocalizedNameOrIdAcrossCategories() {
        List<AacModule> all = sampleModules();
        ClickGuiState s = new ClickGuiState();

        List<AacModule> combat = s.visibleModules(all);
        assertEquals(2, combat.size());
        assertEquals("aim_assist", combat.get(0).id());
        assertEquals("auto_clicker", combat.get(1).id());

        s.setSearch("  SPRINT ");
        List<AacModule> found = s.visibleModules(all);
        assertEquals(1, found.size());
        assertEquals("sprint", found.get(0).id());

        s.setSearch("full");
        found = s.visibleModules(all);
        assertEquals(1, found.size());
        assertEquals("fullbright", found.get(0).id());

        s.setSearch("zzz-no-match");
        assertTrue(s.visibleModules(all).isEmpty());

        s.setSearch(null);
        assertEquals("", s.search());
        s.setSearch("aim");
        assertEquals(1, s.visibleModules(all).size());
        assertTrue(s.visibleModules(null).isEmpty());
    }

    @Test
    void scrollPositionsAreClamped() {
        ClickGuiState s = new ClickGuiState();
        s.scrollModulesBy(11, 10);
        assertEquals(10, s.scrollModules());
        s.scrollModulesBy(20, 10);
        assertEquals(10, s.scrollModules());
        s.scrollModulesBy(-4, 10);
        assertEquals(6, s.scrollModules());
        s.scrollModulesBy(-100, 10);
        assertEquals(0, s.scrollModules());
        s.scrollModulesBy(5, -3);
        assertEquals(0, s.scrollModules());

        s.scrollSettingsBy(3, 5);
        assertEquals(3, s.scrollSettings());
        s.scrollSettingsBy(100, 5);
        assertEquals(5, s.scrollSettings());
    }

    @Test
    void scrollPositionsRemainClampedForExtremeDeltas() {
        ClickGuiState s = new ClickGuiState();
        s.scrollModulesBy(Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, s.scrollModules());
        s.scrollModulesBy(1, Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, s.scrollModules());
        s.scrollModulesBy(Integer.MIN_VALUE, Integer.MAX_VALUE);
        assertEquals(0, s.scrollModules());

        s.scrollSettingsBy(Integer.MAX_VALUE, Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, s.scrollSettings());
        s.scrollSettingsBy(Integer.MIN_VALUE, Integer.MAX_VALUE);
        assertEquals(0, s.scrollSettings());
    }

    @Test
    void moduleSelectionAndCycling() {
        List<AacModule> all = sampleModules();
        ClickGuiState s = new ClickGuiState();
        assertEquals(-1, s.selectedIndex(all));
        AacModule first = s.cycleModule(all, 1);
        assertEquals("aim_assist", first.id());
        assertEquals(0, s.selectedIndex(all));
        AacModule next = s.cycleModule(all, 1);
        assertEquals("auto_clicker", next.id());
        AacModule wrapped = s.cycleModule(all, 10);
        assertEquals("fullbright", wrapped.id());
        AacModule back = s.cycleModule(all, -1);
        assertEquals("sprint", back.id());
        assertNull(s.cycleModule(new ArrayList<AacModule>(), 1));
        assertNull(s.cycleModule(null, 1));

        ClickGuiState fresh = new ClickGuiState();
        assertEquals("fullbright", fresh.cycleModule(all, -1).id());
    }

    @Test
    void selectingAnotherModuleResetsSettingsScroll() {
        ClickGuiState s = new ClickGuiState();
        s.selectModule("aim_assist");
        s.selectModule("aim_assist");
        s.scrollSettingsBy(4, 10);
        s.selectModule("auto_clicker");
        assertEquals(0, s.scrollSettings());
        assertEquals("auto_clicker", s.selectedModuleId());
    }

    @Test
    void visibleSettingsHonorVisibilityCondition() {
        List<AacModule> all = sampleModules();
        AacModule aim = all.get(0);
        ClickGuiState s = new ClickGuiState();
        assertEquals(1, s.visibleSettings(aim, 8).size());
        assertEquals(1, s.visibleSettingCount(aim));
        aim.setting("mode").setMode(1);
        List<Setting> visible = s.visibleSettings(aim, 8);
        assertEquals(2, visible.size());
        assertEquals(2, s.visibleSettingCount(aim));
        assertEquals("range", visible.get(1).id());
        assertTrue(s.visibleSettings(null, 8).isEmpty());
        assertEquals(0, s.visibleSettingCount(null));
    }

    @Test
    void visibleSettingsWindowClampsAndPreservesOrder() {
        DummyModule module = new DummyModule("aim_assist", Category.COMBAT);
        module.setting("mode").setMode(1);
        ClickGuiState s = new ClickGuiState();

        assertEquals(Arrays.asList("mode"), ids(s.visibleSettingsWindow(module, -5, 1)));
        assertEquals(Arrays.asList("range"), ids(s.visibleSettingsWindow(module, 50, 1)));
        assertTrue(s.visibleSettingsWindow(module, 0, 0).isEmpty());
        assertEquals(Arrays.asList("mode", "range"),
                ids(s.visibleSettingsWindow(module, 0, Integer.MAX_VALUE)));
        assertEquals(Arrays.asList("mode", "range"),
                ids(s.visibleSettingsWindow(module, Integer.MAX_VALUE, Integer.MAX_VALUE)));
    }

    @Test
    void cyclingHandlesExtremeDeltasWithoutOverflow() {
        List<AacModule> all = sampleModules();
        ClickGuiState s = new ClickGuiState();
        s.selectModule("aim_assist");
        assertEquals("fullbright", s.cycleModule(all, Integer.MAX_VALUE).id());
        assertEquals("fullbright", s.cycleModule(all, Integer.MIN_VALUE).id());

        s.selectCategory(Category.COMBAT);
        s.cycleCategory(Integer.MAX_VALUE);
        assertEquals(Category.MOVEMENT, s.selectedCategory());
        s.cycleCategory(Integer.MIN_VALUE);
        assertEquals(Category.HUD, s.selectedCategory());
    }

    @Test
    void floatingPanelsStartAtRestAndClampToCanvas() {
        ClickGuiState s = new ClickGuiState();
        assertEquals(12f, s.panelX(Category.COMBAT), 0.001f);
        assertEquals(44f, s.panelY(Category.COMBAT), 0.001f);
        assertEquals(12f + 5f * 134f, s.panelX(Category.HUD), 0.001f);
        assertEquals(12f, s.toolbarX(), 0.001f);
        assertEquals(6f, s.toolbarY(), 0.001f);
        assertEquals(0f, s.panelX(null), 0.001f);
        s.setPanelPosition(Category.COMBAT, -50f, 9999f);
        assertEquals(0f, s.panelX(Category.COMBAT), 0.001f);
        assertEquals(ClickGuiState.canvasHeight() - ClickGuiState.panelHeaderHeight()
                - ClickGuiState.PANEL_BOTTOM_RESERVE, s.panelY(Category.COMBAT), 0.001f);
        s.setPanelPosition(Category.COMBAT, 9999f, -10f);
        assertEquals(ClickGuiState.canvasWidth() - ClickGuiState.panelWidth(), s.panelX(Category.COMBAT), 0.001f);
        assertEquals(0f, s.panelY(Category.COMBAT), 0.001f);
        s.setPanelPosition(null, 10f, 10f);
        s.setToolbarPosition(9999f, 9999f);
        assertEquals(ClickGuiState.canvasWidth() - ClickGuiState.TOOLBAR_WIDTH, s.toolbarX(), 0.001f);
        assertEquals(ClickGuiState.canvasHeight() - ClickGuiState.TOOLBAR_HEIGHT, s.toolbarY(), 0.001f);
    }

    @Test
    void panelDragNeedsMovementPastThresholdAndKeepsGrabOffset() {
        ClickGuiState s = new ClickGuiState();
        s.beginPanelDrag(Category.COMBAT.id(), 80f, 55f);
        assertTrue(s.isDraggingPanel(Category.COMBAT.id()));
        s.dragPanel(81f, 55f);
        assertFalse(s.dragMoved());
        assertEquals(12f, s.panelX(Category.COMBAT), 0.001f);
        s.dragPanel(140f, 95f);
        assertTrue(s.dragMoved());
        assertEquals(140f - 68f, s.panelX(Category.COMBAT), 0.001f);
        assertEquals(95f - 11f, s.panelY(Category.COMBAT), 0.001f);
        assertTrue(s.endPanelDrag());
        assertFalse(s.isDraggingPanel());
        assertFalse(s.endPanelDrag());
        // Unknown ids are ignored, a new press resets the movement flag and clicks do not move.
        s.beginPanelDrag(Category.MOVEMENT.id(), 200f, 60f);
        s.dragPanel(201f, 60f);
        assertFalse(s.endPanelDrag());
        assertEquals(146f, s.panelX(Category.MOVEMENT), 0.001f);
        s.beginPanelDrag("nope", 1f, 1f);
        assertFalse(s.isDraggingPanel());
        s.beginPanelDrag(null, 1f, 1f);
        assertFalse(s.isDraggingPanel());
    }

    @Test
    void toolbarDragClampsAndResetRestoresDefaults() {
        ClickGuiState s = new ClickGuiState();
        s.beginPanelDrag(ClickGuiState.TOOLBAR_ID, 50f, 15f);
        s.dragPanel(100f, 60f);
        assertEquals(62f, s.toolbarX(), 0.001f);
        assertEquals(51f, s.toolbarY(), 0.001f);
        s.dragPanel(2000f, 2000f);
        assertEquals(ClickGuiState.canvasWidth() - ClickGuiState.TOOLBAR_WIDTH, s.toolbarX(), 0.001f);
        assertEquals(ClickGuiState.canvasHeight() - ClickGuiState.TOOLBAR_HEIGHT, s.toolbarY(), 0.001f);
        s.setPanelPosition(Category.RENDER, 300f, 200f);
        s.setCategoryOpen(Category.COMBAT, false);
        s.resetPanelPositions();
        assertEquals(12f, s.toolbarX(), 0.001f);
        assertEquals(6f, s.toolbarY(), 0.001f);
        assertEquals(12f + 2f * 134f, s.panelX(Category.RENDER), 0.001f);
        assertEquals(44f, s.panelY(Category.RENDER), 0.001f);
        assertFalse(s.isDraggingPanel());
        assertFalse(s.isCategoryOpen(Category.COMBAT));
    }

    @Test
    void layoutMapRoundTripsThroughJsonAndIgnoresMalformedEntries() {
        ClickGuiState s = new ClickGuiState();
        s.setPanelPosition(Category.COMBAT, 232.5f, 180.25f);
        s.setPanelPosition(Category.HUD, 500f, 300f);
        s.setToolbarPosition(120f, 90f);
        Object parsed = Json.parse(Json.stringify(s.layoutToMap()));
        ClickGuiState reloaded = new ClickGuiState();
        reloaded.loadLayout(Json.asObject(parsed));
        assertEquals(232.5f, reloaded.panelX(Category.COMBAT), 0.001f);
        assertEquals(180.25f, reloaded.panelY(Category.COMBAT), 0.001f);
        assertEquals(500f, reloaded.panelX(Category.HUD), 0.001f);
        assertEquals(120f, reloaded.toolbarX(), 0.001f);
        assertEquals(90f, reloaded.toolbarY(), 0.001f);

        Map<String, Object> bad = new java.util.LinkedHashMap<String, Object>();
        bad.put("combat", "oops");
        bad.put("movement", Arrays.<Object>asList(Float.valueOf(Float.NaN), Float.valueOf(1f)));
        bad.put("render", Arrays.<Object>asList("x", Float.valueOf(2f)));
        bad.put("world", Arrays.<Object>asList(Float.valueOf(99999f), Float.valueOf(-5f)));
        bad.put("unknown", Arrays.<Object>asList(Float.valueOf(1f), Float.valueOf(2f)));
        ClickGuiState fresh = new ClickGuiState();
        fresh.loadLayout(bad);
        fresh.loadLayout(null);
        assertEquals(12f, fresh.panelX(Category.COMBAT), 0.001f);
        assertEquals(146f, fresh.panelX(Category.MOVEMENT), 0.001f);
        assertEquals(ClickGuiState.canvasWidth() - ClickGuiState.panelWidth(), fresh.panelX(Category.WORLD), 0.001f);
        assertEquals(0f, fresh.panelY(Category.WORLD), 0.001f);
    }

    @Test
    void bringToFrontReordersPanelsAndResetRestoresDrawOrder() {
        ClickGuiState s = new ClickGuiState();
        int[] initial = s.panelOrder();
        for (int i = 0; i < initial.length; i++) assertEquals(i, initial[i]);
        s.bringToFront(Category.HUD);
        assertArrayEquals(initial, s.panelOrder());
        s.bringToFront(Category.COMBAT);
        int[] moved = s.panelOrder();
        assertEquals(Category.COMBAT.ordinal(), moved[moved.length - 1]);
        assertEquals(Category.MOVEMENT.ordinal(), moved[0]);
        s.bringToFront(null);
        assertArrayEquals(moved, s.panelOrder());
        s.bringToFront(Category.COMBAT);
        assertArrayEquals(moved, s.panelOrder());
        s.resetPanelPositions();
        assertArrayEquals(initial, s.panelOrder());
    }

    @Test
    void closingCancelsPanelDragButKeepsPositions() {
        ClickGuiState s = new ClickGuiState();
        s.setOpen(true);
        s.beginPanelDrag(Category.COMBAT.id(), 80f, 55f);
        s.dragPanel(200f, 120f);
        s.setOpen(false);
        assertFalse(s.isDraggingPanel());
        assertTrue(s.panelX(Category.COMBAT) > 12f);
        assertTrue(s.panelY(Category.COMBAT) > 44f);
    }

    private static List<String> ids(List<Setting> settings) {
        List<String> ids = new ArrayList<>();
        for (Setting setting : settings) ids.add(setting.id());
        return ids;
    }
}
