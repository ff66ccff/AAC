package dev.aac.game;

import dev.aac.core.game.GameApi;
import dev.aac.core.modules.*;
import dev.aac.core.modules.hud.ArmorStatusModel;
import dev.aac.core.modules.hud.HudLayout.Box;
import dev.aac.core.modules.hud.PotionStatusModel;
import dev.aac.core.state.ModuleManager;
import dev.aac.core.ui.HudEditor;
import dev.aac.core.ui.HudEditorState;
import dev.aac.core.ui.HudLayoutStore;
import dev.aac.core.ui.HudStyle;
import dev.aac.core.ui.HudStyle.Key;
import dev.aac.core.ui.HudWidgetRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HudWidgetsTest {
    private final ModuleManager modules = new ModuleManager();
    private final HudEditorView view = new HudEditorView();
    private final HudWidgets widgets = new HudWidgets();
    private final Recording host = new Recording();
    private final HudEditorState state = view.state;
    private final HudEditor editor = view.editor;

    private static class Label {
        String text;
        float x, y, size;
        int color;
        boolean shadow;
    }

    private static final class Recording implements HudCanvas.Host {
        final List<Label> labels = new ArrayList<>();
        final List<Float> radii = new ArrayList<>();
        final List<Integer> fills = new ArrayList<>();
        int discs, lines;

        @Override public void rect(float x, float y, float w, float h, int color) { fills.add(color); }
        @Override public void roundRect(float x, float y, float w, float h, float r, int color) {
            radii.add(r);
            fills.add(color);
        }
        @Override public void line(float x, float y, float x2, float y2, int color, float thickness) { lines++; }
        @Override public void disc(float x, float y, float r, boolean filled, int color) { discs++; }
        @Override public float hudWidth(String s, float size) { return s.codePointCount(0, s.length()) * size * 0.55f; }
        @Override public void hudText(String s, float x, float y, float size, int color, boolean shadow) {
            Label l = new Label();
            l.text = s;
            l.x = x;
            l.y = y;
            l.size = size;
            l.color = color;
            l.shadow = shadow;
            labels.add(l);
        }
        Label find(String s) {
            return labels.stream().filter(l -> l.text.equals(s)).findFirst().orElseThrow(AssertionError::new);
        }
    }

    private HudCanvas draw(boolean editing, int width, int height) {
        HudCanvas canvas = new HudCanvas(host, state, editing ? editor : null, width, height);
        widgets.draw(canvas, modules, null, null, () -> assertFalse(editing));
        return canvas;
    }

    @Test
    void disabledWidgetsHaveMeasuredDistinctEditorPreviewsAndStayDisabled() {
        Modules.register(modules);
        for (String id : HudWidgetRegistry.ids()) assertFalse(draw(false, 800, 450).drawn(id));
        draw(true, 800, 450);
        assertEquals(new HashSet<>(HudWidgetRegistry.ids()), editor.items().keySet());
        assertEquals(14, editor.items().size());
        assertTrue(modules.enabled().isEmpty());
        for (HudEditor.Item a : editor.items().values()) {
            Box box = a.box;
            assertTrue(box.x >= 0 && box.y >= 0 && box.right() <= 800 && box.bottom() <= 450, box.toString());
            for (HudEditor.Item other : editor.items().values()) {
                if (other == a) continue;
                Box b = other.box;
                assertTrue(b.x >= box.right() || box.x >= b.right() || b.y >= box.bottom() || box.y >= b.bottom(),
                        box + " overlaps " + b);
            }
        }
        assertEquals(2, host.discs);
        assertTrue(host.lines > 10);
        assertNotNull(host.find("Scoreboard"));
        assertNotNull(host.find("LMB 0"));
        for (Label label : host.labels) {
            assertTrue(label.x >= 0 && label.y >= 0 && label.x + host.hudWidth(label.text, label.size) <= 800
                    && label.y + label.size <= 450, label.text);
        }
    }

    @Test
    void sharedStyleOverridesAffectMeasuredTextAndAllLayersWithoutChangingTheModule() {
        ScoreboardModule board = new ScoreboardModule();
        board.setEnabled(true);
        modules.register(board);
        widgets.scoreboard.setLines(Arrays.asList("Title", "A"));
        board.setting("offset_x").setNumber(8);
        board.setting("offset_y").setNumber(5);
        state.place("scoreboard", 30, 40, 100, 40, 800, 450);
        state.style("scoreboard", HudStyle.DEFAULT.with(Key.FONT, 12).with(Key.SCALE, 150)
                .with(Key.SHADOW, 0).with(Key.RADIUS, 4).with(Key.ALIGN, 2)
                .with(Key.RGB, 0x123456).with(Key.OPACITY, 50));
        draw(true, 800, 450);
        Box box = editor.items().get("scoreboard").box;
        assertEquals(38, box.x);
        assertEquals(45, box.y);
        assertEquals(150, box.width);
        assertEquals(6f, host.radii.get(0));
        assertEquals(0x58121620, host.fills.get(0));
        Label label = host.find("A");
        assertEquals(18, label.size);
        assertEquals(0x80123456, label.color);
        assertFalse(label.shadow);
        assertEquals(box.right() - 9, label.x + host.hudWidth(label.text, label.size), 0.01);
        assertTrue(board.showShadow());
        assertEquals(9, board.fontSize());
        state.style("scoreboard", state.style("scoreboard").with(Key.HIDDEN, 1));
        assertFalse(draw(false, 800, 450).drawn("scoreboard"));
        assertTrue(draw(true, 800, 450).drawn("scoreboard"));
        draw(true, 110, 64);
        assertEquals(0, editor.items().get("scoreboard").box.x);
        assertArrayEquals(new int[]{30, 40}, state.position("scoreboard"));
    }

    @Test
    void potionLimitDurabilityColorsListCountAndKeySettingsReachDrawCalls() {
        PotionStatusModule pot = new PotionStatusModule();
        ArmorStatusModule armor = new ArmorStatusModule();
        TextGuiModule list = new TextGuiModule();
        KeystrokesModule keys = new KeystrokesModule();
        for (dev.aac.core.state.AacModule module : Arrays.asList(pot, armor, list, keys)) {
            modules.register(module);
            module.setEnabled(true);
        }
        list.setting("show_count").setBool(true);
        keys.setShowInHud(false);
        keys.setting("mode").setMode("CPS");
        keys.setting("show_space").setBool(false);
        keys.setting("outline").setBool(false);
        keys.setting("background").setBool(false);
        pot.setting("color_mode").setMode("POTION");
        pot.setting("max_effects").setNumber(1);
        pot.setting("show_duration").setBool(false);
        widgets.potions.set(new PotionStatusModel.Effect("Speed", 0, 200, false, 0xFF556677));
        widgets.potions.set(new PotionStatusModel.Effect("Strength", 0, 200, false));
        widgets.armor.set(new ArmorStatusModel.Piece(ArmorStatusModel.Slot.HELMET, "Helmet", 25, 100));
        draw(false, 640, 360);
        assertEquals(0xFF556677, host.find("Speed I").color);
        assertTrue(host.labels.stream().noneMatch(l -> l.text.startsWith("Strength") || l.text.equals("SPACE")));
        assertTrue(host.labels.stream().anyMatch(l -> l.text.endsWith("(3)")));
        assertTrue(host.labels.stream().anyMatch(l -> l.text.contains("25%")
                && l.color == widgets.armor.colorArgb(ArmorStatusModel.Slot.HELMET)));
        assertEquals(2, host.labels.stream().filter(l -> l.text.equals("0")).count());
        draw(true, 640, 360);
        assertEquals(52, editor.items().get("keystrokes").box.height);
    }

    @Test
    void targetAndRadarUseProtectedNamesAndRespectConfiguredColors() {
        RadarModule radar = new RadarModule();
        TargetIndicatorModule target = new TargetIndicatorModule();
        NameProtectModule privacy = new NameProtectModule();
        privacy.setRealName("Player");
        privacy.setting("alias").setText("Guest");
        radar.setting("show_names").setBool(true);
        radar.setting("show_tracers").setBool(true);
        target.setting("color_mode").setMode("HEALTH");
        for (dev.aac.core.state.AacModule module : Arrays.asList(radar, target, privacy)) {
            modules.register(module);
            module.setEnabled(true);
        }
        HudSource source = (HudSource) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HudSource.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "hasTarget": return true;
                        case "targetName": return "Player";
                        case "targetHealth": return 2.0;
                        case "cameraYaw": return 0f;
                        case "espTargets": return Collections.singletonList(new EspTarget(1, 0, 4, 1, 2, "Player", 2, true, 4));
                        default: return 0.0;
                    }
                });
        widgets.draw(new HudCanvas(host, state, editor, 640, 360), modules, null, source, () -> fail());
        assertTrue(host.labels.stream().anyMatch(l -> l.text.startsWith("Guest 2.0hp") && l.color == 0xFFEB5757));
        assertNotNull(host.find("Guest"));
        assertTrue(host.labels.stream().noneMatch(l -> l.text.contains("Player")));
        assertEquals(1, host.lines);
    }

    @Test
    void gameAttackFeedsDistanceTintAndExpiresWithoutAnotherAttack() {
        ReachDisplayModule reach = new ReachDisplayModule();
        modules.register(reach);
        reach.setEnabled(true);
        reach.setting("color_mode").setMode("DISTANCE");
        reach.setting("show_seconds").setBool(false);
        GameApi game = (GameApi) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{GameApi.class},
                (proxy, method, args) -> method.getName().equals("targetIsLiving") ? Boolean.TRUE : Double.valueOf(10.24));
        modules.dispatchAttack(game);
        draw(false, 640, 360);
        assertEquals(0xFF5555, host.find("Reach 3.20").color & 0xFFFFFF);
        reach.onAttack(3.2, 1000000000L);
        assertEquals("Reach 3.20", reach.line(2000000000L));
        assertEquals(0.5, reach.opacity(2000000000L));
        assertEquals("Reach --", reach.line(3000000001L));
        assertEquals(1, reach.opacity(3000000001L));
        assertEquals(reach.color(), reach.currentColor());
    }

    @Test
    void previewsDoNotDisplaceLiveControlsAndClosingMidDragSavesOnce(@TempDir Path dir) {
        Modules.register(modules);
        modules.get("compass").setEnabled(true);
        view.load(new HudLayoutStore(dir));
        draw(false, 800, 450);
        Label live = host.labels.get(0);
        host.labels.clear();
        HudCanvas canvas = draw(true, 800, 450);
        Label preview = host.find(live.text);
        assertEquals(live.x, preview.x);
        assertEquals(live.y, preview.y);
        Box b = editor.items().get("compass").box;
        view.draw(canvas, 0, 0, 41);
        view.mouse(b.x + 6, b.y + 6, true, false, false, false, 0, false, false);
        view.mouse(306, 206, true, false, true, false, 0, false, true);
        assertFalse(Files.exists(dir.resolve("hud.json")));
        view.close();
        HudEditorState saved = new HudEditorState();
        new HudLayoutStore(dir).load(saved);
        assertArrayEquals(new int[]{300, 200}, saved.position("compass"));
        assertTrue(editor.history(false));
        assertTrue(state.isEmpty());
        assertFalse(editor.history(false));
    }

    @Test
    void alphaBackgroundAndAnchorInheritLiveModuleSettingsUntilOverridden() {
        ClockModule clock = new ClockModule();
        modules.register(clock);
        clock.setEnabled(true);
        clock.setting("anchor").setMode("BOTTOM_CENTER");
        clock.setting("font_size").setNumber(20);
        clock.setting("background").setBool(false);
        clock.setting("shadow").setBool(false);
        clock.setting("color").setColor(0xAA123456);
        draw(true, 480, 270);
        Box b = editor.items().get("clock").box;
        assertEquals(270, b.bottom());
        assertEquals((480 - b.width) / 2, b.x);
        assertEquals(18, host.labels.get(0).size);
        assertFalse(host.labels.get(0).shadow);
        assertEquals(0xAA123456, host.labels.get(0).color);
        assertEquals(0xAA123456, host.fills.get(0));
        editor.select("clock");
        editor.change(Key.SHADOW, 1);
        editor.change(Key.FONT, 15);
        clock.setting("font_size").setNumber(8);
        clock.setting("color").setColor(0xBB112233);
        host.labels.clear();
        draw(false, 480, 270);
        assertEquals(13.5f, host.labels.get(0).size);
        assertTrue(host.labels.get(0).shadow);
        assertEquals(0xBB112233, host.labels.get(0).color);
    }

    @Test
    void smallScreenLimitsLongListsAndNeverSplitsSupplementaryCharacters() {
        String value = "ABC\uD83D\uDE00DEFGHI";
        assertEquals("ABC...", HudCanvas.fit(host, value, 10, 33));
        assertEquals("ABC\uD83D\uDE00...", HudCanvas.fit(host, value, 10, 39));
        FriendsModule friends = new FriendsModule();
        modules.register(friends);
        friends.setEnabled(true);
        for (int i = 0; i < 12; i++) friends.addFriend("Friend-" + i);
        draw(false, 200, 200);
        assertEquals(8, host.labels.size());
        host.labels.clear();
        draw(false, 90, 42);
        assertEquals(3, host.labels.size());
        assertEquals("+6", host.labels.get(2).text);
    }

    @Test
    void intervalSecondsAndDuelModesAreVisibleInTheActualDisplayPath() {
        ClockModule clock = new ClockModule();
        clock.setting("mode").setMode("INTERVAL");
        clock.setting("interval").setNumber(15);
        assertEquals("00:00:45", clock.preview(59000));
        clock.setting("interval").setNumber(300);
        assertEquals("00:05", clock.preview(354000));
        DuelInfoModule duel = new DuelInfoModule();
        modules.register(duel);
        duel.setEnabled(true);
        assertFalse(draw(false, 480, 270).drawn("duel_info"));
        duel.setting("mode").setMode("STATIC");
        assertTrue(draw(false, 480, 270).drawn("duel_info"));
        assertNotNull(host.find("No duel"));
        duel.setting("mode").setMode("LEGIT");
        duel.begin("Left", "Right");
        assertTrue(draw(false, 480, 270).drawn("duel_info"));
        assertNotNull(host.find("Duel: Left vs Right"));
    }

    @Test
    void inspectorAndShortcutsSaveUndoImportAndRejectMalformedInput(@TempDir Path dir) throws IOException {
        view.load(new HudLayoutStore(dir));
        HudCanvas canvas = draw(true, 640, 360);
        view.draw(canvas, 0, 0, 41);
        Box box = editor.items().get("clock").box;
        view.mouse(box.x + 6, box.y + 6, false, true, false, false, 0, false, false);
        host.labels.clear();
        view.draw(canvas, 0, 0, 41);
        Label font = host.labels.stream().filter(l -> l.text.startsWith(dev.aac.core.i18n.I18n.get().tr("setting.font_size")))
                .findFirst().orElseThrow(AssertionError::new);
        view.mouse((int) font.x + 2, (int) font.y + 2, true, false, false, false, 0, false, false);
        assertEquals(11, state.style("clock").get(Key.FONT, -1));
        // Wheel events over non-style buttons cannot reset or export the layout.
        for (Label button : host.labels) {
            if (button.text.equals("Reset all") || button.text.equals("Export")) {
                view.mouse((int) button.x + 1, (int) button.y + 2, false, false, false, false, 120, false, false);
            }
        }
        assertFalse(Files.exists(dir.resolve("hud-layout.json")));
        assertEquals(11, state.style("clock").get(Key.FONT, -1));
        view.key(35, false, false);
        assertTrue(state.style("clock").hidden());
        view.key(18, true, false);
        view.key(211, true, true);
        assertTrue(state.isEmpty());
        view.key(23, true, false);
        assertTrue(state.style("clock").hidden());
        Files.write(dir.resolve("hud-layout.json"), new byte[] {'['});
        view.key(23, true, false);
        assertTrue(state.style("clock").hidden());
        view.key(44, true, false);
        assertTrue(state.isEmpty());
        view.key(21, true, false);
        HudEditorState saved = new HudEditorState();
        assertEquals(HudLayoutStore.Load.LOADED, new HudLayoutStore(dir).load(saved));
        assertEquals(state.toMap(), saved.toMap());
    }
}
