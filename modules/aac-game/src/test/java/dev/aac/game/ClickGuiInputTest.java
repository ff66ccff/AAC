package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.MenuKeyConfig;
import dev.aac.core.state.Profile;
import dev.aac.core.state.ProfileStore;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Drive the real view and input handlers with a headless LWJGL 2 event queue. */
class ClickGuiInputTest {
    private final RootState root = RootState.get();
    private final List<AacModule> previous = new ArrayList<>(root.modules().all());
    private final ProfileStore previousProfiles = root.profiles();
    private final String previousProfile = root.activeProfile();
    private final boolean previousOpen = OverlayRenderer.menuOpen;
    private final Client client = new Client();
    private final CbBridge bridge = new CbBridge();
    private final OverlayRenderer overlay = new OverlayRenderer(client, Client.class, null, null, bridge);
    private final Module module = new Module("one", Category.COMBAT);
    private Object previousMenu;
    private ClickGuiState gui;
    private static Input input;

    static class Client {
        boolean focus = true;
        Object screen;
    }

    static class Module extends AacModule {
        final String id;
        final Category category;
        final Setting text = add(Setting.text("text", ""));
        final Setting key = add(Setting.key("key", 19));
        final Setting color = add(Setting.color("color", 0xFFFFFFFF));
        final Setting slider = add(Setting.number("slider", 25, 0, 100, 1));
        final Setting flag = add(Setting.bool("flag", false));
        final Setting mode = add(Setting.mode("mode", 0, "A", "B"));

        Module(String id, Category category) { this.id = id; this.category = category; }
        public String id() { return id; }
        public Category category() { return category; }
        void addRows() {
            for (int i = 0; i < 20; i++) add(Setting.text("extra" + i, ""));
        }
    }

    static class Input {
        // 828 x 478 logical pixels, unit canvas scale and a four-pixel margin.
        final ArrayDeque<int[]> mouse = new ArrayDeque<>();
        final ArrayDeque<int[]> keyboard = new ArrayDeque<>();
        int[] event;
        boolean active = true, grabbed = true, menu, left;
        int grabs, resets, heldKey, x, y;
        int width = 1657, height = 957;
        static int dGetWidth() { return input.width; }
        static int dGetHeight() { return input.height; }
        static boolean dIsActive() { return input.active; }
        static boolean mIsGrabbed() { return input.grabbed; }
        static void mSetGrabbed(boolean on) {
            input.grabs++;
            input.grabbed = on;
            input.mouse.clear(); // LWJGL resetMouse, including redundant calls
        }
        static boolean kIsKeyDown(int code) {
            return code == input.heldKey || (code == MenuKeyConfig.DEFAULT_KEY && input.menu);
        }
        static boolean mIsButtonDown(int button) { return button == 0 && input.left; }
        static int mGetMouseX() { return input.x; }
        static int mGetMouseY() { return input.y; }
        static boolean mNext() { return (input.event = input.mouse.poll()) != null; }
        static int mEventX() { return input.event[0]; }
        static int mEventY() { return input.event[1]; }
        static int mEventButton() { return input.event[2]; }
        static boolean mEventState() { return input.event[3] != 0; }
        static int mEventWheel() { return input.event[4]; }
        static boolean kNext() { return (input.event = input.keyboard.poll()) != null; }
        static int kEventKey() { return input.event[0]; }
        static char kEventChar() { return (char) input.event[1]; }
        static boolean kEventState() { return input.event[2] != 0; }
        static void resetKeys() { input.resets++; }
    }

    @BeforeEach
    void open(@TempDir Path temp) throws Exception {
        for (AacModule m : previous) root.modules().unregister(m.id());
        root.modules().register(module);
        previousMenu = field(root, "menuKeyConfig").get(root);
        field(root, "menuKeyConfig").set(root, MenuKeyConfig.inMemory());
        field(root, "profiles").set(root, new ProfileStore(temp));
        field(root, "activeProfile").set(root, "default");
        root.saveActiveProfile();
        input = new Input();
        for (Method method : Input.class.getDeclaredMethods()) {
            if (!method.getName().equals("resetKeys")) field(overlay, method.getName()).set(overlay, method);
        }
        field(overlay, "cbMode").setBoolean(overlay, true);
        field(overlay, "bound").setBoolean(overlay, true);
        field(overlay, "fScreen").set(overlay, field(client, "screen"));
        field(overlay, "fInGameHasFocus").set(overlay, field(client, "focus"));
        field(bridge, "overlay").set(bridge, overlay);
        field(bridge, "mUnPressAllKeys").set(bridge, Input.class.getDeclaredMethod("resetKeys"));
        gui = (ClickGuiState) field(overlay, "gui").get(overlay);
        input.menu = true;
        key(MenuKeyConfig.DEFAULT_KEY, '`');
        overlay.pollCbInput();
        input.menu = false;
        assertTrue(gui.isOpen());
        draw();
    }

    @AfterEach
    void restore() throws Exception {
        OverlayRenderer.menuOpen = previousOpen;
        for (AacModule m : new ArrayList<>(root.modules().all())) root.modules().unregister(m.id());
        for (AacModule m : previous) root.modules().register(m);
        field(root, "profiles").set(root, previousProfiles);
        field(root, "activeProfile").set(root, previousProfile);
        field(root, "menuKeyConfig").set(root, previousMenu);
    }

    private static Field field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private void draw() throws Exception {
        Method draw = OverlayRenderer.class.getDeclaredMethod("drawClickGui", int.class, int.class);
        draw.setAccessible(true);
        draw.invoke(overlay, Input.dGetWidth() / 2, Input.dGetHeight() / 2);
    }

    private void event(int x, int y, int button, int state, int wheel) {
        input.x = 2 * (x + 4) + 1;
        input.y = 2 * (473 - y) + 1;
        input.mouse.add(new int[]{input.x, input.y, button, state, wheel});
    }

    private void click(int x, int y, int button) {
        event(x, y, button, 1, 0);
        event(x, y, button, 0, 0);
        overlay.pollCbInput();
    }

    private void key(int code, char ch) {
        input.keyboard.add(new int[]{code, ch, 1});
        input.keyboard.add(new int[]{code, 0, 0});
    }

    private void select() throws Exception {
        click(222, 44, 0);
        assertEquals(module.id(), gui.selectedModuleId());
        assertFalse(module.isEnabled());
        draw();
    }

    @Test
    void tickConsumesQueuedClicksWheelAndKeysBeforeGameplay() throws Exception {
        assertEquals(1, input.resets);
        client.focus = true;
        event(150, 44, 0, 1, 0);
        event(150, 44, 0, 0, 0);
        event(150, 44, -1, 0, -120);
        key(17, 'w');
        bridge.tick(client);
        assertTrue(module.isEnabled());
        assertEquals(2, input.resets);
        assertTrue(input.mouse.isEmpty() && input.keyboard.isEmpty());
        assertFalse(client.focus || input.grabbed);
        assertEquals(1, input.grabs);
        key(1, (char) 0);
        overlay.pollCbInput();
        assertFalse(OverlayRenderer.menuOpen);
        assertTrue(input.keyboard.isEmpty());
        assertTrue(client.focus && input.grabbed);
        key(17, 'w');
        overlay.pollCbInput();
        assertEquals(2, input.keyboard.size());
    }

    @Test
    void bindingHeldAtCloseRequiresReleaseAndANewPress() throws Exception {
        select();
        click(790, 48, 0);
        input.heldKey = 37;
        input.keyboard.add(new int[]{37, 'k', 1});
        key(1, (char) 0);
        overlay.pollCbInput();
        assertEquals(37, module.keybind());
        assertFalse(gui.isOpen());
        Method poll = OverlayRenderer.class.getDeclaredMethod("pollInput");
        poll.setAccessible(true);
        poll.invoke(overlay);
        assertFalse(module.isEnabled());
        input.heldKey = 0;
        poll.invoke(overlay);
        input.heldKey = 37;
        poll.invoke(overlay);
        assertTrue(module.isEnabled());
    }

    @Test
    void fractionalScaleUsesTheSameScreenCoordinatesForHitsAndDrawing() throws Exception {
        input.width = 1280;
        input.height = 720;
        draw();
        // 640 x 360 projection. Canvas scale 352/470, origin (12.94, 4).
        input.mouse.add(new int[]{359, 645, 0, 1, 0});
        input.mouse.add(new int[]{359, 645, 0, 0, 0});
        overlay.pollCbInput();
        assertEquals(module.id(), gui.selectedModuleId());
        assertFalse(module.isEnabled());
        draw();
        input.mouse.add(new int[]{1059, 501, 0, 1, 0});
        input.mouse.add(new int[]{1059, 501, 0, 0, 0});
        overlay.pollCbInput();
        assertEquals(50, module.slider.asNumber(), 1);
    }

    @Test
    void realScreenKeepsItsInputAndClosingDoesNotGrab() {
        client.screen = new Object();
        key(18, 'e');
        event(150, 44, 0, 1, 0);
        overlay.pollCbInput();
        input.menu = true;
        overlay.pollCbInput();
        assertFalse(gui.isOpen() || client.focus || input.grabbed);
        assertEquals(2, input.keyboard.size());
        assertEquals(1, input.mouse.size());
    }

    @Test
    void titleAndInactiveDisplayDoNotGrab() throws Exception {
        client.screen = new Object();
        field(overlay, "cbMainMenu").set(overlay, Object.class.getName());
        overlay.pollCbInput();
        assertTrue(gui.isOpen());
        key(1, (char) 0);
        overlay.pollCbInput();
        assertFalse(gui.isOpen() || client.focus || input.grabbed);
        client.screen = null;
        input.menu = true;
        overlay.pollCbInput();
        input.menu = false;
        assertTrue(gui.isOpen());
        input.active = false;
        key(1, (char) 0);
        overlay.pollCbInput();
        assertFalse(gui.isOpen() || client.focus || input.grabbed);
    }

    @Test
    void profilesSaveSwitchAndDismissWithoutClickingThrough() throws Exception {
        click(50, 395, 0);
        draw();
        assertTrue(gui.isProfileMenuOpen());
        click(45, 366, 0);
        assertEquals("profile-2", root.activeProfile());
        module.text.setText("second");
        draw();
        click(50, 395, 0);
        draw();
        click(50, 321, 0);
        assertEquals("default", root.activeProfile());
        assertEquals("", module.text.asText());
        draw();
        click(50, 395, 0);
        draw();
        click(50, 341, 0);
        assertEquals("second", module.text.asText());
        draw();
        click(50, 395, 0);
        draw();
        click(150, 44, 0);
        assertFalse(gui.isProfileMenuOpen() || module.isEnabled());
    }

    @Test
    void textAndKeyCapturesAreExclusiveAndEscapeStaysInMenu() throws Exception {
        select();
        click(650, 77, 0);
        key(17, 'W');
        key(18, 'e');
        key(14, (char) 8);
        key(0, (char) 0x4E2D);
        key(28, (char) 13);
        overlay.pollCbInput();
        assertEquals("W" + (char) 0x4E2D, module.text.asText());
        assertFalse(gui.isEditingText());
        click(650, 77, 0);
        key(14, (char) 8);
        key(1, (char) 0);
        overlay.pollCbInput();
        assertTrue(gui.isOpen());
        assertEquals("W", module.text.asText());
        click(650, 77, 1);
        assertEquals("", module.text.asText());
        click(650, 95, 0);
        key(30, 'a');
        overlay.pollCbInput();
        assertEquals(30, module.key.asKey());
        click(650, 95, 0);
        key(1, (char) 0);
        overlay.pollCbInput();
        assertTrue(gui.isOpen());
        assertFalse(gui.isListeningSetting(module.key));
        assertEquals(30, module.key.asKey());
        click(650, 95, 1);
        assertEquals(19, module.key.asKey());
    }

    @Test
    void sliderDragClampsAndResetsAndColorsCycle() throws Exception {
        select();
        click(650, 114, 0);
        assertEquals(0xFFFF5555, module.color.asColor());
        click(650, 114, 1);
        assertEquals(0xFFFFFFFF, module.color.asColor());
        click(690, 140, 0);
        assertEquals(50, module.slider.asNumber());
        input.left = true;
        event(690, 140, 0, 1, 0);
        overlay.pollCbInput();
        draw();
        event(380, 210, -1, 0, 0);
        overlay.pollCbInput();
        assertEquals(0, module.slider.asNumber());
        input.left = false;
        event(817, 250, 0, 0, 0);
        overlay.pollCbInput();
        assertEquals(100, module.slider.asNumber());
        click(690, 140, 1);
        assertEquals(25, module.slider.asNumber());
        click(690, 155, 0);
        click(690, 176, 0);
        assertTrue(module.flag.asBool());
        assertEquals(1, module.mode.asMode());
        click(690, 155, 1);
        click(690, 176, 1);
        assertFalse(module.flag.asBool());
        assertEquals(0, module.mode.asMode());
    }

    @Test
    void collapseDropsStaleHitsAndPanelBlocksCoveredColumns() throws Exception {
        for (Category c : Category.ordered()) {
            if (c != Category.COMBAT) root.modules().register(new Module(c.id(), c));
        }
        select();
        click(607, 44, 0);
        assertFalse(root.modules().get("inventory").isEnabled());
        assertEquals("one", gui.selectedModuleId());
        click(50, 95, 0);
        draw();
        assertFalse(gui.isCategoryOpen(Category.COMBAT));
        assertNull(gui.selectedModuleId());
        click(150, 44, 1);
        assertEquals("movement", gui.selectedModuleId());
        click(50, 115, 0);
        draw();
        click(150, 44, 1);
        assertEquals("render", gui.selectedModuleId());
        gui.setSearch("unmatched");
        draw();
        click(150, 44, 0);
        assertFalse(module.isEnabled());
        assertFalse(root.modules().get("render").isEnabled());
    }

    @Test
    void overflowListsScrollIndependentlyAndLastRowsAreClickable() throws Exception {
        for (int i = 1; i < 30; i++) root.modules().register(new Module("m" + i, Category.COMBAT));
        module.addRows();
        draw();
        for (int i = 0; i < 25; i++) event(160, 44, -1, 0, -120);
        overlay.pollCbInput();
        draw();
        click(150, 444, 1);
        assertEquals("m29", gui.selectedModuleId());
        gui.selectModule(module.id());
        draw();
        for (int i = 0; i < 25; i++) event(650, 140, -1, 0, -120);
        overlay.pollCbInput();
        draw();
        click(650, 427, 0);
        assertTrue(gui.isEditingText(module.setting("extra19")));
        assertEquals(4, gui.scrollColumn(Category.COMBAT));
        for (int i = 10; i < 30; i++) root.profiles().save(new Profile("p" + i, root.modules().saveState()));
        click(50, 395, 0);
        draw();
        for (int i = 0; i < 25; i++) event(55, 96, -1, 0, -120);
        overlay.pollCbInput();
        draw();
        click(55, 341, 0);
        assertEquals("p29", root.activeProfile());
    }
}
