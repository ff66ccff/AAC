package dev.aac.core.state;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileStoreTest {

    @TempDir
    Path dir;

    private Profile sample(String name) {
        Map<String, Object> enabled = new LinkedHashMap<String, Object>();
        enabled.put("aim", Boolean.TRUE);
        Map<String, Object> state = new LinkedHashMap<String, Object>();
        state.put("enabled", enabled);
        state.put("keybinds", new LinkedHashMap<String, Object>());
        state.put("settings", new LinkedHashMap<String, Object>());
        return new Profile(name, state);
    }

    @Test
    void saveListLoadDelete() throws IOException {
        ProfileStore store = new ProfileStore(dir.resolve("profiles"));
        assertTrue(store.list().isEmpty());
        store.save(sample("zeta"));
        store.save(sample("alpha"));
        assertEquals(Arrays.asList("alpha", "zeta"), store.list());
        Profile loaded = store.load("alpha");
        assertEquals("alpha", loaded.name());
        assertEquals(Boolean.TRUE, Json.asObject(loaded.state().get("enabled")).get("aim"));
        assertTrue(store.delete("alpha"));
        assertFalse(store.delete("alpha"));
        assertEquals(Collections.singletonList("zeta"), store.list());
        assertThrows(IllegalArgumentException.class, () -> store.load("alpha"));
    }

    @Test
    void saveOverwritesExistingProfile() throws IOException {
        ProfileStore store = new ProfileStore(dir);
        store.save(sample("p"));
        Profile updated = sample("p").copy("p");
        Map<String, Object> state = updated.state();
        state.put("extra", Long.valueOf(5L));
        store.save(new Profile("p", state));
        assertEquals(Collections.singletonList("p"), store.list());
        assertEquals(Long.valueOf(5L), store.load("p").state().get("extra"));
    }

    @Test
    void sanitizeNameKeepsSafeCharacters() {
        assertEquals("default", ProfileStore.sanitizeName(null));
        assertEquals("default", ProfileStore.sanitizeName(""));
        assertEquals("default", ProfileStore.sanitizeName("  "));
        assertEquals("default", ProfileStore.sanitizeName("///"));
        assertEquals("My_Profile-1", ProfileStore.sanitizeName("My_Profile-1"));
        assertEquals("ab cd", ProfileStore.sanitizeName("ab cd:"));
        assertEquals("abcd", ProfileStore.sanitizeName("ab/cd"));
        assertEquals("abcdefghijklmnopqrstuvwxyz012345", ProfileStore.sanitizeName(
                "abcdefghijklmnopqrstuvwxyz0123456789"));
    }

    @Test
    void exportImportRoundTrip() throws IOException {
        ProfileStore store = new ProfileStore(dir);
        String code = store.export(sample("pvp"));
        String decoded = new String(Base64.getDecoder().decode(code), StandardCharsets.UTF_8);
        assertTrue(decoded.contains("\"name\":\"pvp\""));
        assertTrue(decoded.contains("\"moduleState\""));
        Profile back = store.importFrom(code);
        assertEquals("pvp", back.name());
        assertEquals(Boolean.TRUE, Json.asObject(back.state().get("enabled")).get("aim"));
        assertTrue(code.length() > 0);
    }

    @Test
    void importRejectsGarbage() {
        ProfileStore store = new ProfileStore(dir);
        assertThrows(IllegalArgumentException.class, () -> store.importFrom(null));
        assertThrows(IllegalArgumentException.class, () -> store.importFrom("!!!not base64!!!"));
        assertThrows(IllegalArgumentException.class, () -> store.importFrom(
                Base64.getEncoder().encodeToString("not json".getBytes(StandardCharsets.UTF_8))));
        assertThrows(IllegalArgumentException.class, () -> store.importFrom(
                Base64.getEncoder().encodeToString("{\"moduleState\":{}}".getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    void loadOrDefaultReturnsEmptyProfileWhenMissing() throws IOException {
        ProfileStore store = new ProfileStore(dir);
        Profile missing = store.loadOrDefault("nope");
        assertEquals("nope", missing.name());
        assertTrue(missing.state().isEmpty());
        store.save(sample("real"));
        assertEquals("real", store.loadOrDefault("real").name());
        assertEquals(Boolean.TRUE, Json.asObject(store.loadOrDefault("real").state().get("enabled")).get("aim"));
    }

    @Test
    void profileCopyIsDeep() {
        Profile p = sample("one");
        Profile q = p.copy("two");
        assertEquals("two", q.name());
        assertEquals("one", p.name());
        Map<String, Object> state = q.state();
        state.put("mutated", Boolean.TRUE);
        assertFalse(q.state().containsKey("mutated"));
        Map<String, Object> inner = Json.asObject(q.state().get("enabled"));
        inner.put("aim", Boolean.FALSE);
        assertEquals(Boolean.TRUE, Json.asObject(p.state().get("enabled")).get("aim"));
    }

    @Test
    void profileConstructorCopiesInputMap() {
        Map<String, Object> state = new LinkedHashMap<String, Object>();
        state.put("k", "v");
        Profile p = new Profile("n", state);
        state.put("k", "changed");
        assertEquals("v", p.state().get("k"));
        assertTrue(Files.isDirectory(dir));
    }
}
