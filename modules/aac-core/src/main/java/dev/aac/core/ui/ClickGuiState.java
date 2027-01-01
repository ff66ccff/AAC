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
    public enum Filter { ALL, RECENT, FAVORITES, ENABLED, BOUND, PENDING }

    private final ClickGuiPreferences preferences = new ClickGuiPreferences();
    private final ClickGuiEditor editor = new ClickGuiEditor();
    private final int[] filteredOffsets = new int[Category.values().length];
    private Filter filter = Filter.ALL;
    private String query = "";
    private AacModule focused;
    private int page;
    private boolean reveal;
    private float guideX = -1, guideY = -1;
    private float lastX, lastY, speedX, speedY;
    private long lastMove, coastStart;
    private Category coasting;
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
            editor.close();
            focused = null;
            reveal = false;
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

    public ClickGuiPreferences preferences() { return preferences; }
    public ClickGuiEditor editor() { return editor; }
    public Filter filter() { return filter; }
    public String query() { return query; }
    public boolean filtering() { return !query.isEmpty() || filter != Filter.ALL; }
    public void setFilter(Filter value) {
        filter = value;
        resetFocus();
    }

    public AacModule focused() { return focused; }
    public int page() { return page; }
    public void switchPage() { page = 1 - page; focused = null; }
    public boolean reveal(AacModule module) {
        if (!reveal || focused != module) return false;
        reveal = false;
        return true;
    }

    public boolean accepts(AacModule m, List<Setting> settings) {
        switch (filter) {
            case ENABLED: return m.isEnabled();
            case BOUND: return m.keybind() > 0;
            case RECENT: return preferences.recent(m.id());
            case FAVORITES: return preferences.favorite(m.id());
            case PENDING:
                for (int i = 0; i < settings.size(); i++) {
                    Setting s = settings.get(i);
                    if ((s.kind() == Setting.Kind.KEY && s.asKey() <= 0
                            || s.kind() == Setting.Kind.TEXT && s.asText().trim().isEmpty()) && s.isVisible()) {
                        return true;
                    }
                }
                return false;
            default: return true;
        }
    }

    /** Navigation is separate from expansion. Enter never toggles a module. */
    public AacModule navigate(List<AacModule> all, int direction, boolean expand) {
        List<AacModule> results = new ArrayList<AacModule>();
        for (Category category : Category.ordered()) {
            for (AacModule m : all) {
                if (m.category() != category || !accepts(m, m.settings())) continue;
                String name = I18n.get().has(m.nameKey()) ? I18n.get().tr(m.nameKey()) : m.id();
                if (!query.isEmpty() && !m.id().toLowerCase(java.util.Locale.ROOT).contains(query)
                        && !name.toLowerCase(java.util.Locale.ROOT).contains(query)) continue;
                results.add(m);
            }
        }
        if (results.isEmpty()) return focused = null;
        int index = results.indexOf(focused);
        if (index < 0) index = direction < 0 ? results.size() - 1 : 0;
        else index = wrapIndex(index + direction, results.size());
        focused = results.get(index);
        reveal = true;
        Category c = focused.category();
        page = c.ordinal() / 3;
        bringToFront(c);
        if (!filtering()) setCategoryOpen(c, true);
        if (expand) {
            selectModule(focused.id().equals(selectedModuleId) ? null : focused.id());
            preferences.visit(focused.id());
        }
        return focused;
    }

    private void resetFocus() {
        focused = null;
        reveal = false;
        java.util.Arrays.fill(filteredOffsets, 0);
    }

    public int panelAt(int i) { return panelOrder[i]; }
    private int[] offsets() { return filtering() ? filteredOffsets : columnOffsets; }
    public int scrollColumn(Category category) { return offsets()[category.ordinal()]; }
    public void scrollColumnBy(Category category, int delta, int max) {
        int i = category.ordinal();
        offsets()[i] = clamp((long) offsets()[i] + delta, 0, Math.max(0, max));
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
    public static final float TOOLBAR_WIDTH = 438f;
    public static final float TOOLBAR_HEIGHT = 26f;
    /** Vertical room kept below a panel header so a dragged panel always shows part of its body. */
    public static final float PANEL_BOTTOM_RESERVE = 54f;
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

    /** Restore one panel without moving its neighbors or changing collapse state. */
    public void resetPanel(Category c) {
        if (c == null) return;
        cancelPanelDrag();
        setPanelPosition(c, 12f + c.ordinal() * 134f, 44f);
        columnOffsets[c.ordinal()] = filteredOffsets[c.ordinal()] = 0;
    }

    public void resetPanelPositions() {
        cancelPanelDrag();
        for (int i = 0; i < panelX.length; i++) {
            panelX[i] = 12f + i * 134f;
            panelY[i] = 44f;
            panelOrder[i] = i;
        }
        toolbarX = 12f;
        toolbarY = 6f;
    }

    public String draggingPanelId() { return draggingPanelId; }
    public boolean isDraggingPanel() { return draggingPanelId != null; }
    public boolean dragMoved() { return dragMoved; }
    public boolean isDraggingPanel(String id) { return draggingPanelId != null && draggingPanelId.equals(id); }

    /** Starts moving a panel header or toolbar; px/py are canvas coordinates. */
    public void beginPanelDrag(String id, float px, float py) {
        if (id == null) return;
        cancelPanelDrag();
        lastMove = 0;
        speedX = speedY = 0;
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
        dragPanel(px, py, System.currentTimeMillis());
    }

    public void dragPanel(float px, float py, long now) {
        if (draggingPanelId == null) return;
        if (!dragMoved && (Math.abs(px - dragStartX) > 2.5f || Math.abs(py - dragStartY) > 2.5f)) {
            dragMoved = true;
        }
        if (!dragMoved) return;
        float x = px - dragOffsetX, y = py - dragOffsetY;
        if (x != lastX || y != lastY || lastMove == 0) {
            long dt = now - lastMove;
            if (lastMove != 0 && dt > 0 && dt < 90) {
                speedX = clamp((x - lastX) / dt, -1f, 1f);
                speedY = clamp((y - lastY) / dt, -1f, 1f);
            } else speedX = speedY = 0;
            lastX = x;
            lastY = y;
            lastMove = now;
        }
        place(Category.byId(draggingPanelId), x, y);
    }

    public float guideX() { return guideX; }
    public float guideY() { return guideY; }

    private void place(Category c, float x, float y) {
        float width = c == null ? TOOLBAR_WIDTH : PANEL_WIDTH;
        float maxX = CANVAS_WIDTH - width;
        float maxY = CANVAS_HEIGHT - (c == null ? TOOLBAR_HEIGHT : PANEL_HEADER_HEIGHT + PANEL_BOTTOM_RESERVE);
        guideX = x <= 4 ? 0 : x >= maxX - 4 ? maxX : -1;
        guideY = y <= 4 ? 0 : y >= maxY - 4 ? maxY : -1;
        for (int i = 0; c != null && i < panelX.length; i++) {
            if (i == c.ordinal()) continue;
            float gap = PANEL_WIDTH + 10f;
            if (guideX < 0) {
                if (Math.abs(x - panelX[i]) <= 3) guideX = panelX[i];
                else if (Math.abs(x - panelX[i] - gap) <= 3) guideX = panelX[i] + gap;
                else if (Math.abs(x - panelX[i] + gap) <= 3) guideX = panelX[i] - gap;
            }
            if (guideY < 0 && Math.abs(y - panelY[i]) <= 3) guideY = panelY[i];
        }
        if (guideX >= 0) x = guideX;
        if (guideY >= 0) y = guideY;
        if (c == null) setToolbarPosition(x, y);
        else setPanelPosition(c, x, y);
    }

    /** Decay over 150 ms with at most 18 logical pixels of travel per axis. */
    public void advance(long now) {
        if (coasting == null) return;
        float t = clamp((now - coastStart) / 150f, 0, 1);
        float distance = 18f * t * (2 - t);
        place(coasting, lastX + speedX * distance, lastY + speedY * distance);
        if (t >= 1) cancelPanelDrag();
    }

    /** Ends the active drag; returns true when the header actually moved (not a click). */
    public boolean endPanelDrag() {
        return endPanelDrag(System.currentTimeMillis());
    }

    public boolean endPanelDrag(long now) {
        boolean moved = draggingPanelId != null && dragMoved;
        if (moved && preferences.motion() && now - lastMove < 70) {
            if (guideX >= 0) { speedX = 0; lastX = guideX; }
            if (guideY >= 0) { speedY = 0; lastY = guideY; }
            if (speedX != 0 || speedY != 0) {
                coasting = Category.byId(draggingPanelId);
                coastStart = now;
            }
        }
        guideX = guideY = -1;
        draggingPanelId = null;
        dragMoved = false;
        return moved;
    }

    public void cancelPanelDrag() {
        coasting = null;
        guideX = guideY = -1;
        draggingPanelId = null;
        dragMoved = false;
    }

    /** Serialises panel/toolbar positions for config persistence. */
    public Map<String, Object> layoutToMap() {
        Map<String, Object> out = new java.util.LinkedHashMap<String, Object>();
        out.put("preferences", preferences.save());
        out.put(TOOLBAR_ID, position(toolbarX, toolbarY));
        for (Category category : Category.ordered()) {
            List<Object> panel = position(panelX(category), panelY(category));
            panel.add(isCategoryOpen(category));
            panel.add(columnOffsets[category.ordinal()]);
            out.put(category.id(), panel);
        }
        return out;
    }

    /** Loads persisted panel/toolbar positions, ignoring malformed or unknown entries. */
    public void loadLayout(Map<String, Object> in) {
        if (in == null) return;
        preferences.load(in.get("preferences"));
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
                if (category == null) continue;
                setPanelPosition(category, x, y);
                if (coords.size() > 2 && coords.get(2) instanceof Boolean) {
                    setCategoryOpen(category, (Boolean) coords.get(2));
                }
                if (coords.size() > 3 && coords.get(3) instanceof Number) {
                    columnOffsets[category.ordinal()] = clamp(((Number) coords.get(3)).longValue(), 0, 100000);
                }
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
        query = search.trim().toLowerCase(java.util.Locale.ROOT);
        resetFocus();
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
