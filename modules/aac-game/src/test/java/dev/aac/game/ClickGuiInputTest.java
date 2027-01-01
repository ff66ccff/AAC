package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Json;
import dev.aac.core.state.MenuKeyConfig;
import dev.aac.core.state.Profile;
import dev.aac.core.state.ProfileStore;
import dev.aac.core.state.Setting;
import dev.aac.core.ui.ClickGuiState;
import dev.aac.core.ui.ClickGuiEditor.Popup;
import dev.aac.core.ui.ClickGuiKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    private final VanillaBridge vanillaBridge = new VanillaBridge();
    private final OverlayRenderer vanillaOverlay = new OverlayRenderer(client, Client.class, null, null, vanillaBridge);
    private final Module module = new Module("one", Category.COMBAT);
    private Object previousMenu;
    private ClickGuiState gui;
    private static Input input;
    private Path home;
    private String previousHome;

    static class Client {
        boolean focus = true;
        Object screen;
    }

    static class Resolution {
        final int scaledWidth;
        final int scaledHeight;
        Resolution(Client ignored) {
            scaledWidth = Math.max(1, input.width / 2);
            scaledHeight = Math.max(1, input.height / 2);
        }
    }

    static class GuiChat {}
    static class GuiInventory {}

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
        boolean active = true, grabbed = true, menu, left, right;
        int grabs, resets, heldKey, x, y, side;
        final Set<Integer> heldKeys = new HashSet<Integer>();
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
            return code == input.heldKey || input.heldKeys.contains(Integer.valueOf(code))
                    || (code == MenuKeyConfig.DEFAULT_KEY && input.menu);
        }
        static boolean mIsButtonDown(int button) {
            return button == 0 ? input.left : button == 1 ? input.right : button == input.side;
        }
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
        home = temp.resolve("home");
        previousHome = System.getProperty("aac.home");
        System.setProperty("aac.home", home.toString());
        for (AacModule m : previous) root.modules().unregister(m.id());
        root.modules().register(module);
        previousMenu = field(root, "menuKeyConfig").get(root);
        field(root, "menuKeyConfig").set(root, MenuKeyConfig.inMemory());
        field(root, "profiles").set(root, new ProfileStore(temp));
        field(root, "activeProfile").set(root, "default");
        root.saveActiveProfile();
        input = new Input();
        injectInput(overlay);
        field(overlay, "cbMode").setBoolean(overlay, true);
        field(overlay, "bound").setBoolean(overlay, true);
        field(overlay, "fScreen").set(overlay, field(client, "screen"));
        field(overlay, "fInGameHasFocus").set(overlay, field(client, "focus"));
        field(bridge, "overlay").set(bridge, overlay);
        field(bridge, "mUnPressAllKeys").set(bridge, Input.class.getDeclaredMethod("resetKeys"));
        injectInput(vanillaOverlay);
        field(vanillaOverlay, "activeMc").set(vanillaOverlay, client);
        field(vanillaOverlay, "fScreen").set(vanillaOverlay, field(client, "screen"));
        field(vanillaOverlay, "fInGameHasFocus").set(vanillaOverlay, field(client, "focus"));
        field(vanillaOverlay, "ctScaled").set(vanillaOverlay, Resolution.class.getDeclaredConstructor(Client.class));
        field(vanillaOverlay, "fScaledW").set(vanillaOverlay, field(Resolution.class, "scaledWidth"));
        field(vanillaOverlay, "fScaledH").set(vanillaOverlay, field(Resolution.class, "scaledHeight"));
        field(vanillaOverlay, "inputBound").setBoolean(vanillaOverlay, true);
        field(vanillaBridge, "overlay").set(vanillaBridge, vanillaOverlay);
        gui = (ClickGuiState) field(overlay, "gui").get(overlay);
        // Immediate geometry for queue tests. The view suite steps a clock through both transitions.
        gui.preferences().setMotion(false);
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
        if (previousHome == null) System.clearProperty("aac.home");
        else System.setProperty("aac.home", previousHome);
    }

    private static Field field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void injectInput(OverlayRenderer target) throws Exception {
        for (Method method : Input.class.getDeclaredMethods()) {
            if (!method.getName().equals("resetKeys")) field(target, method.getName()).set(target, method);
        }
    }

    private static final class RunTickHarness {
        final Client client;
        int gameplayKeyboardEvents;
        int gameplayMouseEvents;
        int screenKeyboardEvents;
        int screenMouseEvents;
        int focusRequests;

        RunTickHarness(Client client) { this.client = client; }

        void runTick() {
            int[] event;
            while ((event = input.keyboard.poll()) != null) {
                if (client.screen != null) screenKeyboardEvents++;
                else if (client.focus) gameplayKeyboardEvents++;
            }
            while ((event = input.mouse.poll()) != null) {
                if (client.screen != null) screenMouseEvents++;
                else if (client.focus) gameplayMouseEvents++;
                else if (event[2] >= 0 && event[3] != 0 && !OverlayRenderer.menuOpen) {
                    // Models runTick's click-to-focus path. The installed focus hook cancels it
                    // while the menu is open, as verified against each HookPlan namespace.
                    focusRequests++;
                }
            }
            if (client.screen == null && !client.focus) {
                gameplayKeyboardEvents = 0;
                gameplayMouseEvents = 0;
            }
        }
    }

    @Test
    void vanillaRunTickInputIsConsumedBeforeGameplayAndScreenInputStillWins() throws Exception {
        RunTickHarness tick = new RunTickHarness(client);
        input.menu = true;
        key(MenuKeyConfig.DEFAULT_KEY, '`');
        key(17, 'w');
        event(60, 78, 0, 1, 0);

        // VanillaBridge.tick is the injected runTick entry callback.
        vanillaBridge.tick(client);
        assertTrue(OverlayRenderer.menuOpen);
        assertFalse(client.focus || input.grabbed);
        assertTrue(input.keyboard.isEmpty() && input.mouse.isEmpty());
        tick.runTick();
        assertEquals(0, tick.gameplayKeyboardEvents + tick.gameplayMouseEvents + tick.focusRequests);

        input.menu = false;
        key(17, 'w');
        key(2, '1');
        key(57, ' ');
        event(60, 78, 0, 1, 0);
        event(60, 78, 1, 1, 0);
        event(60, 78, -1, 0, -120);
        vanillaBridge.tick(client);
        assertTrue(input.keyboard.isEmpty() && input.mouse.isEmpty());
        tick.runTick();
        assertEquals(0, tick.gameplayKeyboardEvents + tick.gameplayMouseEvents + tick.focusRequests);
        assertFalse(client.focus || input.grabbed);

        client.screen = new GuiChat();
        key(18, 'e');
        event(60, 78, 0, 1, 0);
        vanillaOverlay.pollOverlayInput();
        assertFalse(OverlayRenderer.menuOpen);
        assertFalse(client.focus || input.grabbed);
        assertEquals(2, input.keyboard.size());
        assertEquals(1, input.mouse.size());
        tick.runTick();
        assertEquals(2, tick.screenKeyboardEvents);
        assertEquals(1, tick.screenMouseEvents);
        assertEquals(0, tick.gameplayKeyboardEvents + tick.gameplayMouseEvents);

        client.screen = new GuiInventory();
        key(18, 'e');
        event(60, 78, 1, 1, 0);
        vanillaOverlay.pollOverlayInput();
        tick.runTick();
        assertEquals(4, tick.screenKeyboardEvents);
        assertEquals(2, tick.screenMouseEvents);
        assertEquals(0, tick.gameplayKeyboardEvents + tick.gameplayMouseEvents);
    }

    @Test
    void vanillaClickGuiDoesNotOpenOrGrabWhenWindowIsInactive() throws Exception {
        OverlayRenderer.menuOpen = false;
        client.focus = true;
        input.active = false;
        input.grabbed = true;
        input.grabs = 0;
        input.menu = true;
        key(MenuKeyConfig.DEFAULT_KEY, '`');
        event(60, 78, 0, 1, 0);

        vanillaOverlay.pollOverlayInput();

        assertFalse(OverlayRenderer.menuOpen);
        assertTrue(client.focus && input.grabbed);
        assertEquals(2, input.keyboard.size());
        assertEquals(1, input.mouse.size());
    }

    @Test
    void vanillaCloseWaitsForHeldKeysToReleaseBeforeRestoringGameFocus() throws Exception {
        input.menu = true;
        key(MenuKeyConfig.DEFAULT_KEY, '`');
        vanillaOverlay.pollOverlayInput();
        assertTrue(OverlayRenderer.menuOpen);

        input.menu = false;
        input.heldKeys.add(Integer.valueOf(1));
        input.heldKeys.add(Integer.valueOf(17));
        key(1, (char) 0);
        vanillaOverlay.pollOverlayInput();
        assertFalse(OverlayRenderer.menuOpen);
        assertFalse(client.focus || input.grabbed);

        input.heldKeys.remove(Integer.valueOf(1));
        vanillaOverlay.pollOverlayInput();
        assertFalse(client.focus || input.grabbed);
        input.heldKeys.remove(Integer.valueOf(17));
        vanillaOverlay.pollOverlayInput();
        assertTrue(client.focus && input.grabbed);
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

    private void drag(int x1, int y1, int x2, int y2) {
        input.left = true;
        event(x1, y1, 0, 1, 0);
        overlay.pollCbInput();
        event(x2, y2, -1, 0, 0);
        overlay.pollCbInput();
        input.left = false;
        event(x2, y2, 0, 0, 0);
        overlay.pollCbInput();
    }

    private void key(int code, char ch) {
        input.keyboard.add(new int[]{code, ch, 1});
        input.keyboard.add(new int[]{code, 0, 0});
    }

    private void select() throws Exception {
        // Click the module's expand chevron: selects it without toggling.
        click(124, 79, 0);
        assertEquals(module.id(), gui.selectedModuleId());
        assertFalse(module.isEnabled());
        draw();
    }

    @Test
    void tickConsumesQueuedClicksWheelAndKeysBeforeGameplay() throws Exception {
        assertEquals(1, input.resets);
        client.focus = true;
        event(60, 78, 0, 1, 0);
        event(60, 78, 0, 0, 0);
        event(60, 78, -1, 0, -120);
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
        click(70, 97, 0);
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
        // Canvas (60, 79) falls on the first Combat module; raw mouse (116, 592) maps there.
        input.mouse.add(new int[]{116, 592, 0, 1, 0});
        input.mouse.add(new int[]{116, 592, 0, 0, 0});
        overlay.pollCbInput();
        assertEquals(module.id(), gui.selectedModuleId());
        assertTrue(module.isEnabled());
        draw();
        // Canvas (74, 185) is the middle of the expanded slider track; raw (136, 434) maps there.
        input.mouse.add(new int[]{136, 434, 0, 1, 0});
        input.mouse.add(new int[]{136, 434, 0, 0, 0});
        overlay.pollCbInput();
        assertEquals(50, module.slider.asNumber(), 1);
    }

    @Test
    void realScreenKeepsItsInputAndClosingDoesNotGrab() {
        client.screen = new Object();
        key(18, 'e');
        event(60, 78, 0, 1, 0);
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
        // Open the profile dropdown from the toolbar chip.
        click(180, 19, 0);
        draw();
        assertTrue(gui.isProfileMenuOpen());
        // With one profile the "New Profile" row sits at y = 80..98.
        click(180, 89, 0);
        assertEquals("profile-2", root.activeProfile());
        assertFalse(gui.isProfileMenuOpen());
        module.text.setText("second");
        draw();
        // Reopen: two rows (default at 56..74, profile-2 at 74..92).
        click(180, 19, 0);
        draw();
        click(180, 65, 0);
        assertEquals("default", root.activeProfile());
        assertEquals("", module.text.asText());
        assertFalse(gui.isProfileMenuOpen());
        draw();
        click(180, 19, 0);
        draw();
        click(180, 83, 0);
        assertEquals("profile-2", root.activeProfile());
        assertEquals("second", module.text.asText());
        draw();
        // Clicking outside the dropdown dismisses it without toggling the module behind it.
        click(180, 19, 0);
        draw();
        click(60, 78, 0);
        assertFalse(gui.isProfileMenuOpen() || module.isEnabled());
    }

    @Test
    void textAndKeyCapturesAreExclusiveAndEscapeStaysInMenu() throws Exception {
        select();
        // Inline TEXT row sits at y = 107..132.
        click(60, 119, 0);
        key(17, 'W');
        key(18, 'e');
        key(14, (char) 8);
        key(0, (char) 0x4E2D);
        key(28, (char) 13);
        overlay.pollCbInput();
        assertEquals("W" + (char) 0x4E2D, module.text.asText());
        assertFalse(gui.isEditingText());
        click(60, 119, 0);
        key(14, (char) 8);
        key(1, (char) 0);
        overlay.pollCbInput();
        assertTrue(gui.isOpen());
        assertEquals("W", module.text.asText());
        click(60, 119, 1);
        assertEquals("", module.text.asText());
        // KEY row sits at y = 132..149.
        click(60, 140, 0);
        key(30, 'a');
        overlay.pollCbInput();
        assertEquals(30, module.key.asKey());
        click(60, 140, 0);
        key(1, (char) 0);
        overlay.pollCbInput();
        assertTrue(gui.isOpen());
        assertFalse(gui.isListeningSetting(module.key));
        assertEquals(30, module.key.asKey());
        click(60, 140, 1);
        assertEquals(19, module.key.asKey());
    }

    @Test
    void sliderDragClampsAndResetsAndColorsCommitOnlyOnApply() throws Exception {
        select();
        // COLOR row at y = 149..166.
        click(60, 157, 0);
        assertEquals(Popup.COLOR, gui.editor().popup());
        assertEquals(0xFFFFFFFF, module.color.asColor());
        draw();
        type("80FF5500");
        assertEquals(0x80FF5500, gui.editor().argb());
        assertEquals(0xFFFFFFFF, module.color.asColor());
        click(460, 320, 0);
        assertEquals(0x80FF5500, module.color.asColor());
        assertEquals(0x80FF5500, gui.preferences().color(0));
        draw();
        click(60, 157, 1);
        assertEquals(0xFFFFFFFF, module.color.asColor());
        // NUMBER row at y = 166..193, track y = 185, x = 23..125 inside the panel body.
        click(74, 185, 0);
        assertEquals(50, module.slider.asNumber());
        input.left = true;
        event(74, 185, 0, 1, 0);
        overlay.pollCbInput();
        draw();
        event(0, 185, -1, 0, 0);
        overlay.pollCbInput();
        assertEquals(0, module.slider.asNumber());
        input.left = false;
        event(150, 185, 0, 0, 0);
        overlay.pollCbInput();
        assertEquals(100, module.slider.asNumber());
        click(74, 185, 1);
        assertEquals(25, module.slider.asNumber());
        // BOOL row at y = 193..210, MODE row at y = 210..227.
        click(60, 201, 0);
        click(60, 218, 0);
        assertTrue(module.flag.asBool());
        assertEquals(1, module.mode.asMode());
        click(60, 201, 1);
        click(60, 218, 1);
        assertFalse(module.flag.asBool());
        assertEquals(0, module.mode.asMode());
    }

    @Test
    void panelsCollapseDragAndResetByHeader() throws Exception {
        root.modules().register(new Module("movement", Category.MOVEMENT));
        select();
        draw();
        // Combat: chevron hit is (px+2..px+20, py+2..py+20) -> click (22, 54).
        click(20, 55, 0);
        draw();
        assertFalse(gui.isCategoryOpen(Category.COMBAT));
        assertNull(gui.selectedModuleId());
        // Collapsed panel renders no body, so the old row position no longer toggles anything.
        click(60, 78, 0);
        assertFalse(module.isEnabled());
        // Right-click the Movement module to select it without toggling.
        draw();
        assertTrue(gui.isCategoryOpen(Category.MOVEMENT));
        click(160, 78, 1);
        assertEquals("movement", gui.selectedModuleId());
        assertFalse(root.modules().get("movement").isEnabled());
        // Drag the Combat header from (80, 55) to (420, 400); grab offset is (68, 11).
        drag(80, 55, 420, 400);
        draw();
        assertEquals(352f, gui.panelX(Category.COMBAT), 1.5f);
        assertEquals(389f, gui.panelY(Category.COMBAT), 1.5f);
        float movedX = gui.panelX(Category.COMBAT);
        float movedY = gui.panelY(Category.COMBAT);
        // Reopen Combat at its new location via the moved chevron.
        click(Math.round(movedX + 10f), Math.round(movedY + 11f), 0);
        draw();
        assertTrue(gui.isCategoryOpen(Category.COMBAT));
        // Its module row moved with the panel: body x = panelX + 5, first row top = panelY + 26.
        click(Math.round(movedX + 30f), Math.round(movedY + 35f), 0);
        assertTrue(module.isEnabled());
        assertEquals("one", gui.selectedModuleId());
        // Reset chip (toolbar x + 314..328, y + 4..22) restores all defaults.
        click(333, 19, 0);
        draw();
        assertEquals(12f, gui.panelX(Category.COMBAT), 0.01f);
        assertEquals(44f, gui.panelY(Category.COMBAT), 0.01f);
        click(60, 78, 0);
        assertFalse(module.isEnabled());
        // Right-clicking a header collapses it without starting a drag.
        click(80, 55, 1);
        draw();
        assertFalse(gui.isCategoryOpen(Category.COMBAT));
        assertNull(gui.selectedModuleId());
    }

    @Test
    void overlappingPanelsDeliverClicksToTopmostPanel() throws Exception {
        Module movement = new Module("movement", Category.MOVEMENT);
        root.modules().register(movement);
        gui.setPanelPosition(Category.MOVEMENT, 12f, 44f);
        draw();
        // Both panels now occupy the same rectangle; Movement renders last so it wins.
        click(60, 78, 0);
        assertTrue(movement.isEnabled());
        assertFalse(module.isEnabled());
        assertEquals("movement", gui.selectedModuleId());
    }

    @Test
    void draggingPanelBringsItToFront() throws Exception {
        Module movement = new Module("movement", Category.MOVEMENT);
        root.modules().register(movement);
        gui.setPanelPosition(Category.MOVEMENT, 12f, 44f);
        draw();
        click(60, 78, 0);
        assertTrue(movement.isEnabled());
        assertFalse(module.isEnabled());
        movement.setEnabled(false);
        gui.selectModule(null);
        // Partial overlap: Combat spans x = 12..136, Movement x = 60..184 (Movement on top).
        gui.setPanelPosition(Category.MOVEMENT, 60f, 44f);
        draw();
        // Grab Combat's exposed header strip (x 32..60) at (45, 55) and nudge it; the press raises it.
        drag(45, 55, 55, 60);
        draw();
        assertTrue(gui.panelX(Category.COMBAT) > 12f);
        int[] order = gui.panelOrder();
        assertEquals(Category.COMBAT.ordinal(), order[order.length - 1]);
        // (100, 82) lies inside the first module row of both panels; Combat now wins the click.
        click(100, 82, 0);
        assertTrue(module.isEnabled());
        assertFalse(movement.isEnabled());
    }

    @Test
    void searchAutoExpandsCollapsedPanels() throws Exception {
        gui.setCategoryOpen(Category.COMBAT, false);
        gui.setSearch("one");
        draw();
        assertFalse(gui.isCategoryOpen(Category.COMBAT));
        click(60, 78, 0);
        assertTrue(module.isEnabled());
        assertEquals("one", gui.selectedModuleId());
    }

    @Test
    void searchFiltersFloatingPanelsAndEscapeStaysOpen() throws Exception {
        root.modules().register(new Module("movement", Category.MOVEMENT));
        click(80, 19, 0); // search field hit (toolbar x 60..146)
        key(18, 'e');
        key(31, 's');
        key(25, 'p');
        overlay.pollCbInput();
        draw();
        assertEquals("esp", gui.search());
        // Escape leaves search capture first without closing the menu.
        key(1, (char) 0);
        overlay.pollCbInput();
        assertTrue(gui.isOpen());
        // Combat has no match, so its panel is omitted and the old module position is inert.
        click(60, 78, 0);
        assertFalse(module.isEnabled());
        // The filter is still active; a second Escape now closes the menu.
        key(1, (char) 0);
        overlay.pollCbInput();
        assertFalse(gui.isOpen());
    }

    @Test
    void overflowListsScrollIndependentlyAndLastRowsAreClickable() throws Exception {
        for (int i = 1; i < 30; i++) root.modules().register(new Module("m" + i, Category.COMBAT));
        module.addRows();
        draw();
        for (int i = 0; i < 25; i++) event(60, 200, -1, 0, -120);
        overlay.pollCbInput();
        draw();
        assertEquals(192, gui.scrollColumn(Category.COMBAT));
        // The footer reserves 14 more pixels. Last row (m29) is at y = 429..448.
        click(60, 440, 1);
        assertEquals("m29", gui.selectedModuleId());
        // Expanded settings scroll with the same panel; jump to the last TEXT row of "one".
        gui.selectModule(module.id());
        gui.scrollColumnBy(Category.COMBAT, -10000, 10000);
        gui.scrollColumnBy(Category.COMBAT, 368, 10000);
        draw();
        // extra19 sits at content y = 632..657, so with scroll 368 it is at y = 334..359.
        click(60, 345, 0);
        assertTrue(gui.isEditingText(module.setting("extra19")));
        key(1, (char) 0);
        overlay.pollCbInput();
    }

    @Test
    void profileDropdownScrollsAndDismissesWithoutClickingThrough() throws Exception {
        for (int i = 10; i < 30; i++) root.profiles().save(new Profile("p" + i, root.modules().saveState()));
        click(180, 19, 0);
        draw();
        assertTrue(gui.isProfileMenuOpen());
        // 8 of 21 entries are visible; wheel over the list scrolls the dropdown only.
        for (int i = 0; i < 25; i++) event(180, 100, -1, 0, -120);
        overlay.pollCbInput();
        draw();
        assertEquals(13, gui.scrollProfiles());
        assertEquals(0, gui.scrollColumn(Category.COMBAT));
        // Scrolled to the end shows p21..p29; the last row is at y = 182..200.
        click(180, 191, 0);
        assertEquals("p29", root.activeProfile());
        assertFalse(gui.isProfileMenuOpen());
    }

    @Test
    void draggedPanelLayoutPersistsInConfigAndReloads() throws Exception {
        drag(80, 55, 300, 150);
        draw();
        assertTrue(gui.panelX(Category.COMBAT) > 200f);
        float expectedX = gui.panelX(Category.COMBAT);
        float expectedY = gui.panelY(Category.COMBAT);
        Method setOpen = OverlayRenderer.class.getDeclaredMethod("setOpen", boolean.class);
        setOpen.setAccessible(true);
        setOpen.invoke(overlay, false);
        Path config = home.resolve(MenuKeyConfig.FILE_NAME);
        assertTrue(Files.isRegularFile(config));
        Map<String, Object> rootJson = Json.asObject(Json.parse(
                new String(Files.readAllBytes(config), StandardCharsets.UTF_8)));
        Map<String, Object> layout = Json.asObject(rootJson.get("clickGuiLayout"));
        assertNotNull(layout.get(Category.COMBAT.id()));
        ClickGuiState reloaded = new ClickGuiState();
        reloaded.loadLayout(layout);
        assertEquals(expectedX, reloaded.panelX(Category.COMBAT), 0.01f);
        assertEquals(expectedY, reloaded.panelY(Category.COMBAT), 0.01f);
    }

    private void type(String value) {
        for (char c : value.toCharArray()) key(0, c);
        overlay.pollCbInput();
    }

    @Test
    void colorDragsRecentSelectionAndOutsideDismissalNeverClickThrough() throws Exception {
        select();
        click(60, 157, 0);
        draw();
        drag(315, 169, 508, 157);
        drag(320, 231, 400, 231);
        drag(320, 248, 410, 248);
        int picked = gui.editor().argb();
        assertEquals(128, picked >>> 24, 2);
        assertNotEquals(0, picked & 0xFFFFFF);
        key(28, (char) 13);
        overlay.pollCbInput();
        assertEquals(picked, module.color.asColor());
        draw();
        click(60, 157, 1);
        click(60, 157, 0);
        draw();
        click(373, 287, 0);
        assertEquals(picked, gui.editor().argb());
        click(60, 79, 0);
        assertFalse(gui.editor().active());
        assertFalse(module.isEnabled());
        assertEquals(0xFFFFFFFF, module.color.asColor());
    }

    @Test
    void typedSliderRejectsMalformedValuesSnapsAndDoubleClickResets() throws Exception {
        select();
        click(106, 173, 0);
        assertEquals(Popup.NUMBER, gui.editor().popup());
        type("..");
        key(28, (char) 13);
        overlay.pollCbInput();
        assertTrue(gui.editor().invalid());
        assertEquals(25, module.slider.asNumber());
        type("83.7");
        key(28, (char) 13);
        overlay.pollCbInput();
        assertEquals(84, module.slider.asNumber());
        draw();
        click(36, 185, 0);
        assertNotEquals(25, module.slider.asNumber());
        click(36, 185, 0);
        assertEquals(25, module.slider.asNumber());
        click(106, 173, 0);
        type("45");
        key(1, (char) 0);
        overlay.pollCbInput();
        assertEquals(25, module.slider.asNumber());
        assertTrue(gui.isOpen());
    }

    @Test
    void autofocusNavigationFavoritesFiltersAndPanelReset() throws Exception {
        Module two = new Module("two", Category.MOVEMENT);
        root.modules().register(two);
        type("o");
        assertEquals("o", gui.search());
        key(200, (char) 0);
        overlay.pollCbInput();
        assertSame(two, gui.focused());
        key(208, (char) 0);
        key(28, (char) 13);
        overlay.pollCbInput();
        assertEquals(module.id(), gui.selectedModuleId());
        assertFalse(module.isEnabled());
        assertTrue(gui.preferences().recent(module.id()));
        draw();
        input.heldKey = 42;
        click(60, 78, 0);
        input.heldKey = 0;
        assertTrue(gui.preferences().favorite(module.id()));
        assertFalse(module.isEnabled());
        click(420, 19, 0);
        draw();
        click(400, 211, 0);
        assertEquals(ClickGuiState.Filter.FAVORITES, gui.filter());
        draw();
        click(80, 19, 1);
        assertEquals(ClickGuiState.Filter.ALL, gui.filter());
        assertEquals("", gui.search());
        draw();
        click(78, 55, 0);
        click(78, 55, 0);
        assertFalse(gui.isCategoryOpen(Category.COMBAT));
        draw();
        drag(80, 55, 260, 160);
        draw();
        input.heldKey = 42;
        click(260, 160, 1);
        input.heldKey = 0;
        assertEquals(12, gui.panelX(Category.COMBAT));
        assertFalse(gui.isCategoryOpen(Category.COMBAT));
    }

    @Test
    void sideButtonChordConflictClearAndHeldButtonRelease() throws Exception {
        Module two = new Module("two", Category.MOVEMENT);
        root.modules().register(two);
        select();
        click(70, 97, 0);
        input.heldKey = 29;
        input.side = 3;
        event(70, 97, 3, 1, 0);
        overlay.pollCbInput();
        assertEquals(ClickGuiKeys.CTRL | 1003, module.keybind());
        assertEquals("Ctrl+M4", ClickGuiKeys.display(module.keybind()));
        two.setKeybind(module.keybind());
        draw();
        click(120, 97, 0);
        assertEquals(-1, module.keybind());
        assertEquals(ClickGuiKeys.CTRL | 1003, two.keybind());
        key(1, (char) 0);
        overlay.pollCbInput();
        Method poll = OverlayRenderer.class.getDeclaredMethod("pollInput");
        poll.setAccessible(true);
        poll.invoke(overlay);
        assertFalse(two.isEnabled());
        input.side = 0;
        poll.invoke(overlay);
        input.side = 3;
        poll.invoke(overlay);
        assertTrue(two.isEnabled());
        poll.invoke(overlay);
        assertTrue(two.isEnabled());
    }

    @Test
    void keyboardChordCapturesQueuedModifiersAndReleasesCleanly() throws Exception {
        select();
        click(70, 97, 0);
        input.keyboard.add(new int[]{29, 0, 1});
        key(37, 'k');
        input.keyboard.add(new int[]{29, 0, 0});
        overlay.pollCbInput();
        assertEquals("Ctrl+K", ClickGuiKeys.display(module.keybind()));
        click(60, 140, 0);
        event(60, 140, 4, 1, 0);
        overlay.pollCbInput();
        assertEquals("M5", ClickGuiKeys.display(module.key.asKey()));
    }

    @Test
    void themePopupSlidersAndRestoreLeaveAudioOff() throws Exception {
        assertFalse(gui.preferences().sound());
        click(360, 18, 0);
        draw();
        assertEquals(Popup.THEME, gui.editor().popup());
        click(400, 150, 0);
        assertNotEquals(0xFF67E8F9, gui.preferences().accent());
        drag(450, 172, 405, 172);
        assertTrue(gui.preferences().opacity() < 75);
        drag(405, 195, 501, 195);
        assertEquals(3, gui.preferences().blur());
        drag(405, 241, 480, 241);
        assertEquals(78, gui.preferences().volume(), 2);
        click(400, 290, 0);
        assertEquals(0xFF67E8F9, gui.preferences().accent());
        assertEquals(0, gui.preferences().blur());
        assertEquals(95, gui.preferences().opacity());
        assertFalse(gui.preferences().sound());
        click(400, 320, 0);
        assertFalse(gui.editor().active());
    }

    @Test
    void optionalAudioIsSilentAtZeroAndKeepsSeparateFeedbackTones() throws Exception {
        click(360, 18, 0);
        draw();
        drag(430, 241, 399, 241);
        assertEquals(0, gui.preferences().volume());
        click(400, 220, 0);
        assertTrue(gui.preferences().sound());
        click(400, 220, 0);
        assertFalse(gui.preferences().sound());
        byte[] silent = ClickGuiSound.samples(ClickGuiSound.Cue.TOGGLE, 0);
        assertArrayEquals(new byte[silent.length], silent);
        byte[] quiet = ClickGuiSound.samples(ClickGuiSound.Cue.TOGGLE, 25);
        byte[] loud = ClickGuiSound.samples(ClickGuiSound.Cue.TOGGLE, 100);
        assertTrue(peak(loud) > 3 * peak(quiet));
        assertFalse(java.util.Arrays.equals(loud, ClickGuiSound.samples(ClickGuiSound.Cue.EXPAND, 100)));
        assertFalse(java.util.Arrays.equals(loud, ClickGuiSound.samples(ClickGuiSound.Cue.SELECT, 100)));
    }

    private int peak(byte[] pcm) {
        int max = 0;
        for (int i = 0; i < pcm.length; i += 2) {
            int sample = pcm[i + 1] << 8 | pcm[i] & 255;
            max = Math.max(max, Math.abs(sample));
        }
        return max;
    }

    @Test
    void compactPageForwardAndBackAt427By240UseDrawTransform() throws Exception {
        Module other = new Module("other", Category.WORLD);
        root.modules().register(other);
        input.width = 854;
        input.height = 480;
        draw();
        compactClick(40, 43);
        draw();
        assertEquals(1, gui.page());
        compactClick(60, 90);
        assertTrue(other.isEnabled());
        assertFalse(module.isEnabled());
        compactClick(40, 43);
        draw();
        assertEquals(0, gui.page());
        compactClick(60, 90);
        assertTrue(module.isEnabled());
    }

    private void compactClick(int x, int y) {
        float scale = dev.aac.game.ui.ClickGuiView.canvasScale(427, 240);
        int sx = Math.round(dev.aac.game.ui.ClickGuiView.canvasOriginX(427, 240) + scale * x);
        int sy = Math.round(dev.aac.game.ui.ClickGuiView.canvasOriginY(427, 240) + scale * y);
        input.mouse.add(new int[]{sx * 2, (239 - sy) * 2, 0, 1, 0});
        input.mouse.add(new int[]{sx * 2, (239 - sy) * 2, 0, 0, 0});
        overlay.pollCbInput();
    }

    @Test
    void collapsedPanelScrollAndPreferencesSurviveAnActualClose() throws Exception {
        for (int i = 0; i < 32; i++) root.modules().register(new Module("extra" + i, Category.COMBAT));
        draw();
        event(60, 180, -1, 0, -120);
        overlay.pollCbInput();
        assertEquals(16, gui.scrollColumn(Category.COMBAT));
        click(22, 55, 0);
        gui.preferences().setBlur(2);
        draw();
        key(1, (char) 0);
        overlay.pollCbInput();
        Path file = home.resolve(MenuKeyConfig.FILE_NAME);
        Map<String, Object> config = Json.asObject(Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
        ClickGuiState loaded = new ClickGuiState();
        loaded.loadLayout(Json.asObject(config.get("clickGuiLayout")));
        assertEquals(2, loaded.preferences().blur());
        assertFalse(loaded.isCategoryOpen(Category.COMBAT));
        assertEquals(16, loaded.scrollColumn(Category.COMBAT));
    }

    @Test
    void releasingModifierBeforeBaseDoesNotFireTheBareBinding() throws Exception {
        Module chord = new Module("chord", Category.HUD);
        root.modules().register(chord);
        module.setKeybind(37);
        chord.setKeybind(ClickGuiKeys.CTRL | 37);
        key(1, (char) 0);
        overlay.pollCbInput();
        Method poll = OverlayRenderer.class.getDeclaredMethod("pollInput");
        poll.setAccessible(true);
        input.heldKeys.add(29);
        input.heldKey = 37;
        poll.invoke(overlay);
        assertTrue(chord.isEnabled());
        assertFalse(module.isEnabled());
        input.heldKeys.clear();
        poll.invoke(overlay);
        assertFalse(module.isEnabled());
        input.heldKey = 0;
        poll.invoke(overlay);
        input.heldKeys.add(42);
        input.heldKey = 37;
        poll.invoke(overlay);
        assertTrue(module.isEnabled());
    }
}
