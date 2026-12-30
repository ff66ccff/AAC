package dev.aac.core.ui;

import dev.aac.core.i18n.I18n;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Game-independent model behind the ClickGUI: selected category, search query, selected
 * module and the filtered lists it shows. The in-game OpenGL renderer only reads this model
 * and forwards user input; all behaviour is testable without a window.
 */
public final class ClickGuiState {
    private Category selectedCategory = Category.COMBAT;
    private String search = "";
    private String selectedModuleId;
    private boolean open;
    private boolean hudEditor;
    private boolean menuKeyListening;
    private boolean profileMenuOpen;
    private int scrollProfiles;
    private final boolean[] categoryOpen = new boolean[Category.values().length];
    private final int[] columnOffsets = new int[Category.values().length];
    private String listeningSettingId;
    private String textEditingId;
    private String textEditingBuffer = "";
    private int scrollModules;
    private int scrollSettings;

    public ClickGuiState() {
        for (int i = 0; i < categoryOpen.length; i++) categoryOpen[i] = true;
    }

    public boolean isOpen() { return open; }
    public void setOpen(boolean open) {
        this.open = open;
        menuKeyListening = false;
        setProfileMenuOpen(false);
        listeningSettingId = null;
        endTextEdit();
        if (!open) {
            hudEditor = false;
            scrollModules = scrollSettings = 0;
            java.util.Arrays.fill(columnOffsets, 0);
        }
    }
    public void toggleOpen() { setOpen(!open); }

    public boolean isMenuKeyListening() { return menuKeyListening; }
    public void setMenuKeyListening(boolean on) { this.menuKeyListening = on; }

    public boolean isProfileMenuOpen() { return profileMenuOpen; }
    public void setProfileMenuOpen(boolean open) {
        profileMenuOpen = open;
        if (!open) scrollProfiles = 0;
    }

    public int scrollProfiles() { return scrollProfiles; }
    public void scrollProfilesBy(int delta, int max) {
        scrollProfiles = clamp((long) scrollProfiles + delta, 0, Math.max(0, max));
    }

    public int scrollColumn(Category category) { return columnOffsets[category.ordinal()]; }
    public void scrollColumnBy(Category category, int delta, int max) {
        int i = category.ordinal();
        columnOffsets[i] = clamp((long) columnOffsets[i] + delta, 0, Math.max(0, max));
    }

    public boolean isCategoryOpen(Category category) {
        if (category == null) return false;
        int i = category.ordinal();
        return categoryOpen[i];
    }

    public void setCategoryOpen(Category category, boolean open) {
        if (category == null) return;
        categoryOpen[category.ordinal()] = open;
    }

    public void toggleCategoryOpen(Category category) {
        if (category == null) return;
        categoryOpen[category.ordinal()] = !categoryOpen[category.ordinal()];
    }

    public String listeningSettingId() { return listeningSettingId; }
    public void setListeningSettingId(String id) { this.listeningSettingId = id; }
    public boolean isListeningSetting(Setting setting) {
        return setting != null && listeningSettingId != null && listeningSettingId.equals(setting.id());
    }

    public boolean isEditingText() { return textEditingId != null; }
    public String textEditingId() { return textEditingId; }
    public String textEditingBuffer() { return textEditingBuffer; }
    public boolean isEditingText(Setting setting) {
        return setting != null && textEditingId != null && textEditingId.equals(setting.id());
    }
    public void beginTextEdit(Setting setting) {
        if (setting == null) { endTextEdit(); return; }
        textEditingId = setting.id();
        textEditingBuffer = setting.asText() == null ? "" : setting.asText();
    }
    public void setTextEditingBuffer(String text) {
        textEditingBuffer = text == null ? "" : text;
    }
    public void endTextEdit() {
        textEditingId = null;
        textEditingBuffer = "";
    }

    public boolean isHudEditor() { return hudEditor; }
    public void setHudEditor(boolean on) { this.hudEditor = on; }

    public Category selectedCategory() { return selectedCategory; }

    public void selectCategory(Category c) {
        if (c == null) return;
        if (c != selectedCategory) {
            selectedCategory = c;
            scrollModules = 0;
            scrollSettings = 0;
            selectedModuleId = null;
        }
    }

    /** Moves the category selection by {@code delta} with wrap-around. */
    public void cycleCategory(int delta) {
        List<Category> all = Category.ordered();
        int idx = all.indexOf(selectedCategory);
        int n = all.size();
        selectCategory(all.get(wrapIndex((long) idx + delta, n)));
    }

    public String search() { return search; }

    public void setSearch(String q) {
        search = q == null ? "" : q;
        scrollModules = 0;
        java.util.Arrays.fill(columnOffsets, 0);
    }

    public String selectedModuleId() { return selectedModuleId; }

    public void selectModule(String moduleId) {
        if (moduleId != null && !moduleId.equals(selectedModuleId)) scrollSettings = 0;
        selectedModuleId = moduleId;
    }

    public int scrollModules() { return scrollModules; }
    public void scrollModulesBy(int delta, int max) {
        scrollModules = clamp((long) scrollModules + delta, 0, Math.max(0, max));
    }

    public int scrollSettings() { return scrollSettings; }
    public void scrollSettingsBy(int delta, int max) {
        scrollSettings = clamp((long) scrollSettings + delta, 0, Math.max(0, max));
    }

    /**
     * Modules visible for the current category and search text. Search matches the
     * localized module name or id, case-insensitively. While searching the category filter
     * is ignored so results from every category show up.
     */
    public List<AacModule> visibleModules(List<AacModule> all) {
        List<AacModule> out = new ArrayList<>();
        if (all == null) return out;
        String q = search.trim().toLowerCase(java.util.Locale.ROOT);
        for (AacModule m : all) {
            if (q.isEmpty()) {
                if (m.category() == selectedCategory) out.add(m);
            } else {
                String name = I18n.get().tr(m.nameKey());
                if (name.toLowerCase(java.util.Locale.ROOT).contains(q)
                        || m.id().toLowerCase(java.util.Locale.ROOT).contains(q)) {
                    out.add(m);
                }
            }
        }
        return out;
    }

    /** Settings of the selected module that are currently visible, in registration order. */
    public List<Setting> visibleSettings(AacModule module, int rowsPerPage) {
        if (module == null) return Collections.emptyList();
        List<Setting> out = new ArrayList<>();
        for (Setting s : module.settings()) {
            if (s.isVisible()) out.add(s);
        }
        return out;
    }

    /** Number of settings that currently pass their visibility conditions. */
    public int visibleSettingCount(AacModule module) {
        if (module == null) return 0;
        int count = 0;
        for (Setting setting : module.settings()) {
            if (setting.isVisible()) count++;
        }
        return count;
    }

    /** Returns a bounded settings window while preserving registration order. */
    public List<Setting> visibleSettingsWindow(AacModule module, int first, int limit) {
        if (module == null) return Collections.emptyList();
        List<Setting> visible = visibleSettings(module, 0);
        int size = Math.max(0, limit);
        int start = clamp(first, 0, Math.max(0, visible.size() - size));
        int end = start + Math.min(size, visible.size() - start);
        return new ArrayList<>(visible.subList(start, end));
    }

    /** Index of the selected module inside {@code list}, or -1. */
    public int selectedIndex(List<AacModule> list) {
        if (list == null || selectedModuleId == null) return -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(selectedModuleId)) return i;
        }
        return -1;
    }

    /** Moves the module selection by delta with wrap-around; returns the newly selected module or null. */
    public AacModule cycleModule(List<AacModule> list, int delta) {
        if (list == null || list.isEmpty()) return null;
        int idx = selectedIndex(list);
        int n = list.size();
        int next = idx < 0 ? (delta >= 0 ? 0 : n - 1) : wrapIndex((long) idx + delta, n);
        AacModule m = list.get(next);
        selectModule(m.id());
        return m;
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static int clamp(long v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : (int) v);
    }

    private static int wrapIndex(long value, int size) {
        return (int) ((value % size + size) % size);
    }
}
