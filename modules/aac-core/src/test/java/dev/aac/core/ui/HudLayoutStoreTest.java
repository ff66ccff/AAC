package dev.aac.core.ui;

import dev.aac.core.ui.HudStyle.Key;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HudLayoutStoreTest {
    @TempDir Path dir;

    @Test
    void legacyPositionsAndStyleOnlyWidgetsSurviveExchangeAndUndo() throws Exception {
        HudLayoutStore store = new HudLayoutStore(dir);
        HudEditorState state = new HudEditorState();
        assertEquals(HudLayoutStore.Load.DEFAULTS, store.load(state));
        Files.write(dir.resolve("hud.json"), "{\"clock\":{\"x\":7,\"y\":-9}}".getBytes(StandardCharsets.UTF_8));
        assertEquals(HudLayoutStore.Load.LOADED, store.load(state));
        assertArrayEquals(new int[]{7, -9}, state.position("clock"));
        HudStyle style = HudStyle.DEFAULT;
        for (Key key : Key.values()) style = style.with(key, key.max);
        state.style("scoreboard", style);
        store.save(state);
        store.exportLayout(state);
        Map<String, Object> saved = state.toMap();
        state.reset();
        HudEditor editor = new HudEditor(state);
        assertTrue(editor.replace(store.importLayout()));
        assertEquals(saved, state.toMap());
        assertTrue(editor.history(false));
        assertTrue(state.isEmpty());
        assertEquals(HudLayoutStore.Load.LOADED, store.load(state));
        assertEquals(saved, state.toMap());
        assertNull(state.position("scoreboard"));
        assertTrue(state.style("scoreboard").locked());
    }

    @Test
    void badPrimaryNeverReplacesGoodBackup() throws Exception {
        HudLayoutStore store = new HudLayoutStore(dir);
        HudEditorState state = new HudEditorState();
        state.place("clock", 9, 7, 30, 12, 500, 300);
        store.save(state);
        state.reset();
        store.save(state);
        Files.write(dir.resolve("hud.json"), new byte[] {'{'});
        assertEquals(HudLayoutStore.Load.RECOVERED, store.load(state));
        assertArrayEquals(new int[]{9, 7}, state.position("clock"));
        state.reset();
        store.save(state);
        Files.delete(dir.resolve("hud.json"));
        assertEquals(HudLayoutStore.Load.RECOVERED, store.load(state));
        assertArrayEquals(new int[]{9, 7}, state.position("clock"));
        Files.write(dir.resolve("hud.json.bak"), new byte[] {'[', ']'});
        assertEquals(HudLayoutStore.Load.DAMAGED, store.load(state));
        assertTrue(state.isEmpty());
    }

    @Test
    void invalidImportCannotClearOrPartiallyOverwriteLayout() throws Exception {
        HudLayoutStore store = new HudLayoutStore(dir);
        HudEditorState state = new HudEditorState();
        state.style("friends", HudStyle.DEFAULT.with(Key.RGB, 123));
        store.save(state);
        byte[] previous = Files.readAllBytes(dir.resolve("hud.json"));
        Path exchange = dir.resolve("hud-layout.json");
        assertThrows(IOException.class, store::importLayout);
        for (String value : new String[]{"null", "[]", "{}", "{\"x\":1}", "{\"x\":1.1,\"y\":0}",
                "{\"x\":1e999,\"y\":2}", "{\"style\":{\"FONT\":500}}", "{\"style\":{\"UNKNOWN\":1}}"}) {
            String bad = "{\"armor\":{\"x\":1,\"y\":2},\"clock\":" + value + "}";
            Files.write(exchange, bad.getBytes(StandardCharsets.UTF_8));
            assertThrows(IOException.class, store::importLayout);
        }
        Files.write(exchange, new byte[65537]);
        assertThrows(IOException.class, store::importLayout);
        assertArrayEquals(previous, Files.readAllBytes(dir.resolve("hud.json")));
        assertEquals(123, state.style("friends").get(Key.RGB, 0));
    }
}
