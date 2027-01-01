package dev.aac.core;

import dev.aac.core.modules.PanicModule;
import dev.aac.core.state.Json;
import dev.aac.core.state.Profile;
import dev.aac.core.state.ProfileStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class ProfileWorkflowTest {
    @TempDir Path dir;
    private final PanicModule module = new PanicModule();

    @Test
    void switchExportImportAndReloadPreserveIndependentSnapshots() throws Exception {
        ProfileStore store = new ProfileStore(dir);
        RootState state = new RootState();
        state.register(module);
        state.initializeProfiles(store);
        module.setKeybind(37);
        module.setEnabled(true);
        module.setting("notify").setBool(true);
        assertTrue(state.createProfile("second"));
        module.setKeybind(38);
        module.setEnabled(false);
        module.setting("notify").setBool(false);
        assertTrue(state.switchProfile("default"));
        assertTrue(module.isEnabled());
        assertTrue(module.setting("notify").asBool());
        assertEquals(37, module.keybind());
        String exported = store.export(store.load("second"));
        Profile imported = new ProfileStore(dir).importFrom(exported);
        store.create(imported.copy("imported"));
        assertThrows(IllegalArgumentException.class, () -> store.create(imported));
        assertTrue(state.handleChatMessage(".profile imported"));
        assertEquals("imported", state.activeProfile());
        assertFalse(module.isEnabled());
        assertFalse(module.setting("notify").asBool());
        assertEquals(38, module.keybind());
        assertEquals(store.load("second").state(), store.load("imported").state());
    }

    @Test
    void corruptTargetAndFailedSourceSaveNeverClearLiveModules() throws Exception {
        ProfileStore store = new ProfileStore(dir);
        RootState state = new RootState();
        state.register(module);
        state.initializeProfiles(store);
        module.setEnabled(true);
        module.setKeybind(36);
        assertTrue(state.saveActiveProfile());
        assertFalse(state.switchProfile("missing"));
        for (String bad : new String[] {"{", "[]", "{}", "{\"moduleState\":false}",
                "{\"moduleState\":{\"enabled\":{\"panic\":1}}}",
                "{\"moduleState\":{\"keybinds\":{\"panic\":2.5}}}",
                "{\"moduleState\":{\"settings\":{\"panic\":[]}}}"}) {
            Files.write(dir.resolve("bad.json"), bad.getBytes(StandardCharsets.UTF_8));
            assertFalse(state.switchProfile("bad"));
            assertEquals("default", state.activeProfile());
            assertTrue(module.isEnabled());
            assertEquals(36, module.keybind());
            assertEquals(bad, text("bad.json"));
        }
        store.save(new Profile("valid", null));
        Files.deleteIfExists(dir.resolve("default.json.bak"));
        Files.write(dir.resolve("default.json"), new byte[] {'{'});
        assertFalse(state.switchProfile("valid"));
        assertTrue(module.isEnabled());
        assertEquals("default", state.activeProfile());
        assertEquals("{", text("default.json"));
    }

    @Test
    void migrateLegacyAndPresetOnSaveOrExportAndRefuseFutureSchemaEvenWithBackup() throws Exception {
        ProfileStore store = new ProfileStore(dir);
        Path file = dir.resolve("old.json");
        for (String version : new String[] {"", "\"version\":1,", "\"schemaVersion\":0,"}) {
            String old = "{" + version + "\"description\":\"preset\",\"moduleState\":{\"enabled\":{\"panic\":true}}}";
            Files.write(file, old.getBytes(StandardCharsets.UTF_8));
            Profile loaded = store.load("old");
            assertEquals(old, text("old.json"));
            String encoded = store.export(loaded);
            assertEquals(1L, schema(new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8)));
            store.save(loaded);
            assertEquals(1L, schema(text("old.json")));
            assertEquals("preset", Json.asObject(Json.parse(text("old.json"))).get("description"));
            assertEquals(loaded.state(), store.load("old").state());
        }
        String newer = "{\"schemaVersion\":2,\"name\":\"old\",\"moduleState\":{}}";
        Files.write(file, newer.getBytes(StandardCharsets.UTF_8));
        assertThrows(IOException.class, () -> store.load("old"));
        assertThrows(IOException.class, () -> store.save(new Profile("old", null)));
        assertEquals(newer, text("old.json"));
        assertThrows(IllegalArgumentException.class, () -> store.importFrom(code(newer)));
        assertThrows(IllegalArgumentException.class, () -> store.importFrom(code("{\"name\":\"old\"}")));
        assertThrows(IllegalArgumentException.class, () -> store.importFrom(code("{\"name\":\"../x\",\"moduleState\":{}}")));
        assertThrows(IllegalArgumentException.class, () -> store.importFrom("!" + store.export(new Profile("p", null))));
    }

    @Test
    void shippedPresetsLoadAndRoundTripThroughTheSameCodec() throws Exception {
        Path repo = Paths.get("").toAbsolutePath();
        while (repo != null && !Files.isDirectory(repo.resolve("config/profiles"))) repo = repo.getParent();
        assertNotNull(repo);
        ProfileStore store = new ProfileStore(dir);
        for (String name : new String[] {"balanced", "legit", "skywars", "bedwars", "rage"}) {
            String file = name + ".json";
            Files.copy(repo.resolve("config/profiles").resolve(file), dir.resolve(file));
            Profile preset = store.load(name);
            assertEquals(name, preset.name());
            Profile imported = store.importFrom(store.export(preset));
            assertEquals(preset.state(), imported.state());
            store.save(imported);
            assertEquals(1L, schema(text(file)));
            assertEquals(preset.state(), store.load(name).state());
        }
    }

    @Test
    void startupCanLeaveAnUnreadableDefaultWithoutOverwritingIt() throws Exception {
        ProfileStore store = new ProfileStore(dir);
        String invalid = "{\"schemaVersion\":9,\"moduleState\":{}}";
        Files.write(dir.resolve("default.json"), invalid.getBytes(StandardCharsets.UTF_8));
        store.save(new Profile("working", Collections.singletonMap("enabled", Collections.singletonMap("panic", true))));
        RootState state = new RootState();
        state.register(module);
        state.initializeProfiles(store);
        assertFalse(state.saveActiveProfile());
        assertTrue(state.switchProfile("working"));
        assertTrue(module.isEnabled());
        assertEquals(invalid, text("default.json"));
        assertTrue(state.saveActiveProfile());
        RootState recovery = new RootState();
        recovery.initializeProfiles(store);
        assertTrue(recovery.createProfile("safe"));
        assertEquals(invalid, text("default.json"));
    }

    @Test
    void missingPrimaryIsStillListedAndRecoveredAtStartup() throws Exception {
        ProfileStore store = new ProfileStore(dir);
        store.save(new Profile("default", Collections.singletonMap("enabled", Collections.singletonMap("panic", true))));
        store.save(new Profile("default", null));
        Files.delete(dir.resolve("default.json"));
        assertEquals(Collections.singletonList("default"), store.list());
        RootState state = new RootState();
        state.register(module);
        state.initializeProfiles(store);
        assertTrue(module.isEnabled());
        assertTrue(Files.isRegularFile(dir.resolve("default.json")));
    }

    @Test
    void damagedProfileRecoversLastValidSnapshotAndDeleteRemovesBackup() throws Exception {
        ProfileStore store = new ProfileStore(dir);
        store.save(new Profile("p", Collections.singletonMap("keybinds", Collections.singletonMap("panic", 45))));
        store.save(new Profile("p", null));
        Files.write(dir.resolve("p.json"), "{\"moduleState\":[]}".getBytes(StandardCharsets.UTF_8));
        RootState state = new RootState();
        state.register(module);
        state.initializeProfiles(store);
        assertTrue(state.switchProfile("p"));
        assertEquals(45, module.keybind());
        assertEquals(text("p.json.bak"), text("p.json"));
        assertTrue(store.delete("p"));
        assertThrows(IllegalArgumentException.class, () -> store.load("p"));
        assertFalse(Files.exists(dir.resolve("p.json.bak")));
    }

    private Object schema(String json) {
        return Json.asObject(Json.parse(json)).get("schemaVersion");
    }

    private String code(String json) {
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private String text(String name) throws IOException {
        return new String(Files.readAllBytes(dir.resolve(name)), StandardCharsets.UTF_8);
    }
}
