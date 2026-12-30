package dev.aac.core.ui;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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

    private static List<String> ids(List<Setting> settings) {
        List<String> ids = new ArrayList<>();
        for (Setting setting : settings) ids.add(setting.id());
        return ids;
    }
}
