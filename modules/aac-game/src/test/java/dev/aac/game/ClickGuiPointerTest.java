package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.BindManager;
import dev.aac.core.state.Category;
import dev.aac.core.state.KeyNames;
import dev.aac.core.state.MenuKeyConfig;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.ui.ClickGuiState;
import dev.aac.game.ui.ClickGuiView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Drive the real hit list and pointer conversion without a window or a device event queue. */
class ClickGuiPointerTest {
    private static final Category FIRST = Category.values()[0];
    private static final Category SECOND = Category.values()[1];

    private static final class Item extends AacModule {
        private final String id;
        private final Category category;

        Item(String id, Category category) {
            this.id = id;
            this.category = category;
        }

        public String id() { return id; }
        public Category category() { return category; }
    }

    private final OverlayRenderer overlay = new OverlayRenderer(null, Object.class, null, null, null);
    private final ModuleManager modules = RootState.get().modules();
    private final List<AacModule> previous = new ArrayList<>(modules.all());
    private final Item first = new Item("first", FIRST);
    private Field menuConfig;
    private Object previousConfig;
    private ClickGuiState gui;
    private Method draw, sample;
    // Default projection is one canvas unit per pixel with a four-pixel margin.
    private int width = 828, height = 478;
    private int displayWidth = width, displayHeight = height;

    @BeforeEach
    void open() throws Exception {
        menuConfig = RootState.class.getDeclaredField("menuKeyConfig");
        menuConfig.setAccessible(true);
        previousConfig = menuConfig.get(RootState.get());
        menuConfig.set(RootState.get(), MenuKeyConfig.inMemory());
        for (AacModule item : previous) modules.unregister(item.id());
        modules.register(first);

        Field state = OverlayRenderer.class.getDeclaredField("gui");
        state.setAccessible(true);
        gui = (ClickGuiState) state.get(overlay);
        gui.setOpen(true);
        draw = OverlayRenderer.class.getDeclaredMethod("drawClickGui", int.class, int.class);
        draw.setAccessible(true);
        sample = OverlayRenderer.class.getDeclaredMethod("mouseSample", int.class, int.class,
                int.class, int.class, int.class, int.class, boolean.class, boolean.class, int.class);
        sample.setAccessible(true);
    }

    @AfterEach
    void restore() throws Exception {
        for (AacModule item : new ArrayList<>(modules.all())) modules.unregister(item.id());
        for (AacModule item : previous) modules.register(item);
        menuConfig.set(RootState.get(), previousConfig);
    }

    private void draw() throws Exception {
        draw.invoke(overlay, width, height);
    }

    private void pointer(int x, int y, boolean left, boolean right, int wheel) throws Exception {
        // Sample a physical pixel near the center of this GUI pixel, from the bottom left.
        int rawX = (int) ((x + 0.5) * displayWidth / width);
        int rawY = (int) ((height - y - 0.5) * displayHeight / height);
        sample.invoke(overlay, rawX, rawY, displayWidth, displayHeight, width, height, left, right, wheel);
    }

    private void leftClick(int x, int y) throws Exception {
        pointer(x, y, true, false, 0);
        pointer(x, y, false, false, 0);
    }

    private void rightClick(int x, int y) throws Exception {
        pointer(x, y, false, true, 0);
        pointer(x, y, false, false, 0);
    }

    private void wheel(int x, int y, int delta) throws Exception {
        pointer(x, y, false, false, delta);
    }

    private List<Item> addRows(Category category, int count) {
        List<Item> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Item row = new Item("row-" + category.ordinal() + "-" + i, category);
            modules.register(row);
            rows.add(row);
        }
        return rows;
    }

    @Test
    void rightCollapseDiscardsBodyHitsBeforeTheNextDraw() throws Exception {
        addRows(FIRST, 23);
        draw();
        rightClick(64, 82);
        assertEquals(first.id(), gui.selectedModuleId());
        assertFalse(first.isEnabled());
        draw();

        rightClick(64, 59);
        assertFalse(gui.isCategoryOpen(FIRST));
        assertNull(gui.selectedModuleId());
        // Further events in this batch must not reach the now hidden rows.
        wheel(64, 100, -120);
        leftClick(64, 82);
        assertEquals(0, gui.scrollColumn(FIRST));
        assertFalse(first.isEnabled());
        assertNull(gui.selectedModuleId());

        draw();
        pointer(64, 59, false, true, 0);
        draw();
        pointer(64, 59, false, true, 0);
        pointer(64, 59, false, false, 0);
        assertTrue(gui.isCategoryOpen(FIRST), "Holding the right button must not toggle twice");
        leftClick(64, 82);
        assertTrue(first.isEnabled());
    }

    @Test
    void wheelStopsAtTheFrontPanelHeaderAndToolbar() throws Exception {
        addRows(FIRST, 23);
        addRows(SECOND, 24);
        gui.setPanelPosition(SECOND, 12, 120);
        gui.setToolbarPosition(12, 210);
        draw();

        wheel(64, 100, -120);
        wheel(64, 160, -120);
        assertEquals(16, gui.scrollColumn(FIRST));
        assertEquals(16, gui.scrollColumn(SECOND));
        wheel(64, 135, -120);
        wheel(64, 225, -120);
        assertEquals(16, gui.scrollColumn(FIRST));
        assertEquals(16, gui.scrollColumn(SECOND));
    }

    @Test
    void wheelBurstsAccumulateOnceAndClampWhenTheContentShrinks() throws Exception {
        List<Item> rows = addRows(FIRST, 23);
        addRows(SECOND, 24);
        draw();
        wheel(64, 100, -120);
        wheel(64, 100, -1);
        wheel(64, 100, -240);
        wheel(64, 100, 120);
        wheel(190, 100, -120);
        assertEquals(32, gui.scrollColumn(FIRST));
        assertEquals(16, gui.scrollColumn(SECOND));

        // Repainting and sampling an idle pointer must not replay a wheel delta.
        for (int frame = 0; frame < 3; frame++) {
            draw();
            pointer(64, 100, false, false, 0);
        }
        assertEquals(32, gui.scrollColumn(FIRST));
        assertEquals(16, gui.scrollColumn(SECOND));

        // 21 rows of 19 units now overflow the 392-unit viewport by just 7.
        for (Item row : rows.subList(20, 23)) modules.unregister(row.id());
        draw();
        assertEquals(7, gui.scrollColumn(FIRST));
        wheel(64, 100, -120);
        assertEquals(7, gui.scrollColumn(FIRST));
        wheel(64, 100, 120);
        assertEquals(0, gui.scrollColumn(FIRST));
        assertEquals(16, gui.scrollColumn(SECOND));
        gui.setSearch("first");
        draw();
        assertEquals(0, gui.scrollColumn(SECOND));
    }

    @Test
    void rightClickClearsOnlyTheSelectedBindingAndResolvesItsConflict() throws Exception {
        Item second = new Item("second", SECOND);
        modules.register(second);
        first.setKeybind(KeyNames.mouseCode(1));
        second.setKeybind(first.keybind());
        BindManager bindings = new BindManager(modules);
        assertEquals(1, bindings.conflicts().size());
        draw();
        rightClick(64, 82);
        draw();
        rightClick(64, 101);
        assertEquals(-1, first.keybind());
        assertEquals(KeyNames.mouseCode(1), second.keybind());
        assertTrue(bindings.conflicts().isEmpty());
        assertFalse(first.isEnabled());
        assertEquals(first.id(), gui.selectedModuleId());
    }

    @Test
    void doubleClickOnTitleDoesNotMoveOrCollapseAndDragSuppressesWheel() throws Exception {
        addRows(FIRST, 23);
        gui.selectModule(first.id());
        draw();
        leftClick(64, 59);
        pointer(64, 59, true, false, 0);
        pointer(66, 57, true, false, 0);
        pointer(66, 57, false, false, 0);
        assertFalse(gui.isDraggingPanel());
        assertTrue(gui.isCategoryOpen(FIRST));
        assertEquals(first.id(), gui.selectedModuleId());
        assertEquals(12f, gui.panelX(FIRST));
        assertEquals(44f, gui.panelY(FIRST));

        pointer(64, 59, true, false, 0);
        pointer(0, 0, true, false, 0);
        assertTrue(gui.dragMoved());
        assertEquals(0f, gui.panelX(FIRST));
        assertEquals(0f, gui.panelY(FIRST));
        pointer(64, 100, true, false, -120);
        pointer(64, 100, false, false, -120);
        assertFalse(gui.isDraggingPanel());
        assertEquals(0, gui.scrollColumn(FIRST));
    }

    @Test
    void partiallyClippedRowsHaveNoHitUntilFullyVisible() throws Exception {
        List<Item> rows = addRows(FIRST, 2);
        gui.setPanelPosition(FIRST, 12, 400);
        draw();
        // Screen viewport [430, 466]. The second row ends at 468.
        rightClick(64, 458);
        assertNull(gui.selectedModuleId());
        wheel(64, 458, -120);
        draw();
        // The first row now spans [414, 433] and only its last pixels remain.
        rightClick(64, 431);
        assertNull(gui.selectedModuleId());
        rightClick(64, 442);
        assertEquals(rows.get(0).id(), gui.selectedModuleId());
        assertFalse(first.isEnabled());
    }

    static Stream<Arguments> scales() {
        // A narrow and a wide window exercise both axes of the fit calculation.
        return Stream.of(100, 125, 150, 200)
                .flatMap(dpi -> IntStream.rangeClosed(1, 4).boxed()
                        .flatMap(scale -> Stream.of(1201, 1601).map(w -> Arguments.of(dpi, scale, w))));
    }

    @ParameterizedTest(name = "{0}% DPI, GUI scale {1}, {2}x901 window")
    @MethodSource("scales")
    void scaledDragAndAdjacentPixelsAtTheLastPanelPosition(int dpi, int guiScale, int windowWidth) throws Exception {
        // Model framebuffer rounding and GUI resolution independently of the canvas transform.
        displayWidth = Math.round(windowWidth * dpi / 100f);
        displayHeight = Math.round(901 * dpi / 100f);
        width = (displayWidth + guiScale - 1) / guiScale;
        height = (displayHeight + guiScale - 1) / guiScale;
        draw();
        float scale = ClickGuiView.canvasScale(width, height);
        float ox = ClickGuiView.canvasOriginX(width, height);
        float oy = ClickGuiView.canvasOriginY(width, height);
        assertTrue(scale > 0 && scale <= 2f);
        assertTrue(ox >= 3.999f && oy >= 3.999f);
        assertEquals(width, 2 * ox + scale * ClickGuiState.canvasWidth(), 0.001f);
        assertEquals(height, 2 * oy + scale * ClickGuiState.canvasHeight(), 0.001f);
        if (scale < 2f) assertEquals(4f, Math.min(ox, oy), 0.001f);

        int titleX = Math.round(ox + 60 * scale);
        int titleY = Math.round(oy + 55 * scale);
        pointer(titleX, titleY, true, false, 0);
        assertTrue(gui.isDraggingPanel(FIRST.id()));
        pointer(width - 1, height - 1, true, false, 0);
        float x = ClickGuiState.canvasWidth() - ClickGuiState.panelWidth();
        float y = ClickGuiState.canvasHeight() - ClickGuiState.panelHeaderHeight()
                - ClickGuiState.PANEL_BOTTOM_RESERVE;
        assertEquals(x, gui.panelX(FIRST));
        assertEquals(y, gui.panelY(FIRST));
        draw();
        pointer(width - 1, height - 1, false, false, 0);

        // The first row is inset five units from the left and five below the header.
        float rowTop = y + ClickGuiState.panelHeaderHeight() + 5;
        int left = (int) Math.ceil(ox + (x + 5) * scale);
        int top = (int) Math.ceil(oy + rowTop * scale);
        int right = (int) Math.floor(ox + (x + ClickGuiState.panelWidth() - 5) * scale);
        int bottom = (int) Math.floor(oy + (rowTop + 16) * scale);
        leftClick(left - 1, top);
        leftClick(left, top - 1);
        assertNull(gui.selectedModuleId());
        leftClick(right + 1, bottom);
        assertNull(gui.selectedModuleId());
        leftClick(right, bottom + 1);
        assertFalse(first.isEnabled());
        assertNull(gui.selectedModuleId());

        // The chevron expands without toggling. The opposite corner toggles the row.
        leftClick(right, bottom);
        assertEquals(first.id(), gui.selectedModuleId());
        assertFalse(first.isEnabled());
        leftClick(left, top);
        assertTrue(first.isEnabled());
        assertEquals(first.id(), gui.selectedModuleId());
    }
}
