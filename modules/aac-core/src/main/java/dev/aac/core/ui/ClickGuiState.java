package dev.aac.core.ui;

import dev.aac.core.i18n.I18n;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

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
    private final float[] panelX = new float[Category.values().length];
    private final float[] panelY = new float[Category.values().length];
    private final int[] panelOrder = new int[Category.values().length];
    private float toolbarX;
    private float toolbarY;
    private String draggingPanelId;
    private float dragStartX;
    private float dragStartY;
    private float dragOffsetX;
    private float dragOffsetY;
    private boolean dragMoved;
    private String listeningSettingId;
    private String textEditingId;
    private String textEditingBuffer = "";
    private int scrollModules;
    private int scrollSettings;

    public ClickGuiState() {
        for (int i = 0; i < categoryOpen.length; i++) {
            categoryOpen[i] = true;
            panelX[i] = 12f + i * 134f;
            panelY[i] = 44f;
            panelOrder[i] = i;
        }
        toolbarX = 12f;
        toolbarY = 6f;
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
            cancelPanelDrag();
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

    private static final float CANVAS_WIDTH = 820f;
    private static final float CANVAS_HEIGHT = 470f;
    public static final float PANEL_WIDTH = 124f;
    public static final float PANEL_HEADER_HEIGHT = 22f;
    public static final float TOOLBAR_WIDTH = 344f;
    public static final float TOOLBAR_HEIGHT = 26f;
    /** Vertical room kept below a panel header so a dragged panel always shows part of its body. */
    public static final float PANEL_BOTTOM_RESERVE = 48f;
    public static final String TOOLBAR_ID = "toolbar";

    public static float canvasWidth() { return CANVAS_WIDTH; }
    public static float canvasHeight() { return CANVAS_HEIGHT; }
    public static float panelWidth() { return PANEL_WIDTH; }
    public static float panelHeaderHeight() { return PANEL_HEADER_HEIGHT; }

    public float toolbarX() { return toolbarX; }
    public float toolbarY() { return toolbarY; }
    public void setToolbarPosition(float x, float y) {
        toolbarX = clamp(x, 0f, CANVAS_WIDTH - TOOLBAR_WIDTH);
        toolbarY = clamp(y, 0f, CANVAS_HEIGHT - TOOLBAR_HEIGHT);
    }

    public float panelX(Category category) {
        return category == null ? 0f : panelX[category.ordinal()];
    }

    public float panelY(Category category) {
        return category == null ? 0f : panelY[category.ordinal()];
    }

    public void setPanelPosition(Category category, float x, float y) {
        if (category == null) return;
        int i = category.ordinal();
        panelX[i] = clamp(x, 0f, CANVAS_WIDTH - PANEL_WIDTH);
        panelY[i] = clamp(y, 0f, CANVAS_HEIGHT - PANEL_HEADER_HEIGHT - PANEL_BOTTOM_RESERVE);
    }

    /** Category draw order from back to front; the last entry receives clicks first. */
    public int[] panelOrder() {
        return java.util.Arrays.copyOf(panelOrder, panelOrder.length);
    }

    /** Moves a category panel to the front of the stacking order. */
    public void bringToFront(Category category) {
        if (category == null) return;
        int target = category.ordinal();
        int index = -1;
        for (int i = 0; i < panelOrder.length; i++) {
            if (panelOrder[i] == target) {
                index = i;
                break;
            }
        }
        if (index < 0 || index == panelOrder.length - 1) return;
        for (int i = index; i < panelOrder.length - 1; i++) panelOrder[i] = panelOrder[i + 1];
        panelOrder[panelOrder.length - 1] = target;
    }

    /** Resets every floating panel and the toolbar to their rest positions. */
    public void resetPanelPositions() {
        for (int i = 0; i < panelX.length; i++) {
            panelX[i] = 12f + i * 134f;
            panelY[i] = 44f;
            panelOrder[i] = i;
        }
        toolbarX = 12f;
        toolbarY = 6f;
        draggingPanelId = null;
        dragMoved = false;
    }

    public String draggingPanelId() { return draggingPanelId; }
    public boolean isDraggingPanel() { return draggingPanelId != null; }
    public boolean dragMoved() { return dragMoved; }
    public boolean isDraggingPanel(String id) { return draggingPanelId != null && draggingPanelId.equals(id); }

    /** Starts moving a panel header or toolbar; px/py are canvas coordinates. */
    public void beginPanelDrag(String id, float px, float py) {
        if (id == null) return;
        draggingPanelId = id;
        dragMoved = false;
        dragStartX = px;
        dragStartY = py;
        if (TOOLBAR_ID.equals(id)) {
            dragOffsetX = px - toolbarX;
            dragOffsetY = py - toolbarY;
        } else {
            Category category = Category.byId(id);
            if (category == null) {
                draggingPanelId = null;
                return;
            }
            dragOffsetX = px - panelX(category);
            dragOffsetY = py - panelY(category);
        }
    }

    /** Continues the active drag to canvas coordinates; movement is clamped to the canvas. */
    public void dragPanel(float px, float py) {
        if (draggingPanelId == null) return;
        if (!dragMoved && (Math.abs(px - dragStartX) > 2.5f || Math.abs(py - dragStartY) > 2.5f)) {
            dragMoved = true;
        }
        if (!dragMoved) return;
        if (TOOLBAR_ID.equals(draggingPanelId)) {
            setToolbarPosition(px - dragOffsetX, py - dragOffsetY);
            return;
        }
        Category category = Category.byId(draggingPanelId);
        if (category != null) setPanelPosition(category, px - dragOffsetX, py - dragOffsetY);
    }

    /** Ends the drag and returns whether the pointer crossed the drag threshold, even when clamped. */
    public boolean endPanelDrag() {
        boolean moved = draggingPanelId != null && dragMoved;
        draggingPanelId = null;
        dragMoved = false;
        return moved;
    }

    public void cancelPanelDrag() {
        draggingPanelId = null;
        dragMoved = false;
    }

    /** Serialises panel/toolbar positions for config persistence. */
    public Map<String, Object> layoutToMap() {
        Map<String, Object> out = new java.util.LinkedHashMap<String, Object>();
        out.put(TOOLBAR_ID, position(toolbarX, toolbarY));
        for (Category category : Category.ordered()) {
            out.put(category.id(), position(panelX[category.ordinal()], panelY[category.ordinal()]));
        }
        return out;
    }

    /** Loads persisted panel/toolbar positions, ignoring malformed or unknown entries. */
    public void loadLayout(Map<String, Object> in) {
        if (in == null) return;
        for (Map.Entry<String, Object> entry : in.entrySet()) {
            Object value = entry.getValue();
            if (!(value instanceof List)) continue;
            List<?> coords = (List<?>) value;
            if (coords.size() < 2 || !(coords.get(0) instanceof Number) || !(coords.get(1) instanceof Number)) {
                continue;
            }
            float x = ((Number) coords.get(0)).floatValue();
            float y = ((Number) coords.get(1)).floatValue();
            if (Float.isNaN(x) || Float.isNaN(y) || Float.isInfinite(x) || Float.isInfinite(y)) continue;
            if (TOOLBAR_ID.equals(entry.getKey())) {
                setToolbarPosition(x, y);
            } else {
                Category category = Category.byId(entry.getKey());
                if (category != null) setPanelPosition(category, x, y);
            }
        }
    }

    private static List<Object> position(float x, float y) {
        List<Object> list = new ArrayList<Object>(2);
        list.add(Float.valueOf(x));
        list.add(Float.valueOf(y));
        return list;
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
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

    /**
     * Returns all visible settings of the supplied module in registration order.
     * This method ignores {@code rowsPerPage}. For pagination, use
     * {@link #visibleSettingsWindow(AacModule, int, int)}.
     */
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
