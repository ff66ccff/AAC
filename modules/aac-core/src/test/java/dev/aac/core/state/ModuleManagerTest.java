package dev.aac.core.state;

import dev.aac.core.game.GameApi;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleManagerTest {

    static final class FakeGame implements GameApi {
        boolean inGame = true;
        boolean inWorld = true;
        int chatCount;
        String notice;
        int notifications;
        boolean failNotification;

        public boolean inGame() { return inGame; }
        public boolean inWorld() { return inWorld; }
        public double playerX() { return 0; }
        public double playerY() { return 64; }
        public double playerZ() { return 0; }
        public float yaw() { return 0; }
        public float pitch() { return 0; }
        public void setYaw(float yaw) { }
        public void setPitch(float pitch) { }
        public float playerHealth() { return 20; }
        public int playerHurtTime() { return 0; }
        public boolean isSprinting() { return false; }
        public void setSprinting(boolean sprinting) { }
        public boolean attackKeyDown() { return false; }
        public boolean useKeyDown() { return false; }
        public boolean forwardKeyDown() { return false; }
        public boolean jumpKeyDown() { return false; }
        public void leftClick() { }
        public void rightClick() { }
        public int fps() { return 60; }
        public long tickCount() { return 0; }
        public void chat(String text) { chatCount++; }
        public void notify(String text) {
            notice = text;
            notifications++;
            if (failNotification) throw new IllegalStateException();
        }
    }

    static class FakeModule extends AacModule {
        final String id;
        final Category category;
        final List<String> calls = new ArrayList<String>();
        int enables;
        int disables;
        boolean explodeOnTick;
        boolean explodeOnAttack;
        Setting enabledFlag;
        Setting reach;
        Setting mode;

        FakeModule(String id, Category category) {
            this.id = id;
            this.category = category;
            enabledFlag = add(Setting.bool("flag", false));
            reach = add(Setting.number("reach", 3.0, 3.0, 6.0, 0.5));
            mode = add(Setting.mode("mode", 0, "a", "b"));
        }

        public Category category() { return category; }
        public String id() { return id; }

        protected void onEnable() { enables++; }
        protected void onDisable() { disables++; }

        public void onTick(GameApi game) {
            calls.add("tick");
            if (explodeOnTick) {
                throw new IllegalStateException("boom tick " + id);
            }
        }
        public void onAttack(GameApi game) {
            calls.add("attack");
            if (explodeOnAttack) {
                throw new RuntimeException("boom attack");
            }
        }
        public void onDamage(GameApi game) { calls.add("damage"); }
        public void onWorldJoin(GameApi game) { calls.add("join"); }
        public void onWorldLeave(GameApi game) { calls.add("leave"); }
    }

    @Test
    void registrationOrderLookupAndDuplicate() {
        ModuleManager mgr = new ModuleManager();
        FakeModule a = new FakeModule("aim", Category.COMBAT);
        FakeModule b = new FakeModule("sprint", Category.MOVEMENT);
        FakeModule c = new FakeModule("esp", Category.RENDER);
        mgr.register(a);
        mgr.register(b);
        mgr.register(c);
        assertEquals(Arrays.asList(a, b, c), mgr.all());
        assertThrows(UnsupportedOperationException.class, () -> mgr.all().add(a));
        assertThrows(IllegalArgumentException.class, () -> mgr.register(new FakeModule("aim", Category.HUD)));
        assertEquals(a, mgr.get("aim"));
        assertNull(mgr.get("missing"));
        assertEquals(Arrays.asList(a), mgr.byCategory(Category.COMBAT));
        assertTrue(mgr.byCategory(Category.WORLD).isEmpty());
        mgr.unregister("sprint");
        assertEquals(Arrays.asList(a, c), mgr.all());
        assertNull(mgr.get("sprint"));
        a.setEnabled(true);
        mgr.register(b);
        a.setEnabled(false);
        a.setEnabled(true);
        assertEquals(Arrays.asList(a), mgr.enabled());
        assertEquals(2, a.enables);
        assertEquals(1, a.disables);
        a.toggle();
        assertFalse(a.isEnabled());
        assertEquals(2, a.disables);
        a.toggle();
        assertTrue(a.isEnabled());
        assertEquals("module.aim.name", a.nameKey());
        assertEquals("module.aim.desc", a.descKey());
        assertEquals("reach", a.setting("reach").id());
        assertNull(a.setting("nope"));
        assertEquals(3, a.settings().size());
        assertEquals(3, a.settingsById().size());
        assertNotNull(a.settingsById().get("flag"));
    }

    @Test
    void tickOnlyWhenEnabledAndInGameAndWorld() {
        ModuleManager mgr = new ModuleManager();
        FakeModule a = new FakeModule("aim", Category.COMBAT);
        FakeModule b = new FakeModule("sprint", Category.MOVEMENT);
        mgr.register(a);
        mgr.register(b);
        FakeGame game = new FakeGame();
        a.setEnabled(true);
        mgr.tick(null);
        assertEquals(-1L, mgr.lastTickNanos());
        mgr.tick(game);
        assertEquals(Collections.singletonList("tick"), a.calls);
        assertTrue(b.calls.isEmpty());
        assertTrue(mgr.lastTickNanos() > 0);
        long before = mgr.lastTickNanos();
        game.inWorld = false;
        mgr.tick(game);
        assertEquals(1, a.calls.size());
        assertTrue(mgr.lastTickNanos() >= before);
        game.inWorld = true;
        game.inGame = false;
        mgr.tick(game);
        assertEquals(1, a.calls.size());
    }

    @Test
    void exceptionsAreIsolatedAndCounted() {
        ModuleManager mgr = new ModuleManager();
        FakeModule bad = new FakeModule("bad", Category.COMBAT);
        FakeModule good = new FakeModule("good", Category.COMBAT);
        mgr.register(bad);
        mgr.register(good);
        bad.setEnabled(true);
        good.setEnabled(true);
        bad.explodeOnTick = true;
        bad.explodeOnAttack = true;
        FakeGame game = new FakeGame();
        mgr.tick(game);
        mgr.tick(game);
        assertEquals(2, mgr.errors().get("bad").intValue());
        assertNull(mgr.errors().get("good"));
        assertEquals(Arrays.asList("tick", "tick"), good.calls);
        mgr.dispatchAttack(game);
        assertEquals(3, mgr.errors().get("bad").intValue());
        assertEquals(Arrays.asList("tick", "tick", "attack"), good.calls);
        mgr.dispatchDamage(game);
        mgr.dispatchWorldJoin(game);
        mgr.dispatchWorldLeave(game);
        assertEquals(Arrays.asList("tick", "tick", "attack", "damage", "join", "leave"), good.calls);
        assertEquals(1, Collections.frequency(bad.calls, "damage"));
    }

    @Test
    void consecutiveFailuresTripOnceSuccessAndReenableResetTheStreak() {
        ModuleManager mgr = new ModuleManager();
        FakeGame game = new FakeGame();
        FakeModule bad = new FakeModule("bad", Category.HUD);
        FakeModule good = new FakeModule("good", Category.HUD);
        mgr.register(bad);
        mgr.register(good);
        bad.setEnabled(true);
        good.setEnabled(true);
        bad.explodeOnTick = true;
        mgr.tick(game);
        mgr.tick(game);
        bad.explodeOnTick = false;
        mgr.tick(game);
        bad.explodeOnTick = true;
        mgr.tick(game);
        mgr.tick(game);
        assertTrue(bad.isEnabled());
        mgr.dispatchAttack(game);
        mgr.tick(game);
        mgr.tick(game);
        assertFalse(bad.isEnabled());
        assertEquals(7, Collections.frequency(good.calls, "tick"));
        assertEquals(5, mgr.errors().get("bad").intValue());
        assertEquals(1, game.notifications);
        assertTrue(game.notice.contains("bad") && game.notice.contains("TICK"));
        bad.setEnabled(true);
        mgr.tick(game);
        assertTrue(bad.isEnabled());
    }

    @Test
    void eventAndHudStreaksSurviveHealthyTicksAndFaultyCleanup() {
        ModuleManager mgr = new ModuleManager();
        FakeGame game = new FakeGame();
        game.failNotification = true;
        FakeModule event = new FakeModule("broken", Category.HUD) {
            @Override protected void onDisable() { throw new IllegalStateException(); }
        };
        FakeModule hud = new FakeModule("widget", Category.HUD);
        FakeModule good = new FakeModule("next", Category.HUD);
        for (FakeModule module : Arrays.asList(event, hud, good)) {
            mgr.register(module);
            module.setEnabled(true);
        }
        event.explodeOnAttack = true;
        for (int i = 0; i < 4; i++) {
            mgr.dispatchAttack(game);
            mgr.tick(game);
            mgr.updateHud("widget", game, () -> { });
            assertFalse(mgr.drawHud("widget", game, () -> { throw new NoSuchMethodError(); }));
            assertTrue(mgr.drawHud("next", game, () -> good.calls.add("draw")));
        }
        assertFalse(event.isEnabled());
        assertFalse(hud.isEnabled());
        assertEquals(3, mgr.errors().get("widget").intValue());
        assertEquals(2, game.notifications);
        assertEquals(4, Collections.frequency(good.calls, "attack"));
        assertEquals(4, Collections.frequency(good.calls, "draw"));
        hud.setEnabled(true);
        assertTrue(mgr.drawHud("widget", game, () -> { }));
    }

    @Test
    void bridgeAndModuleListFaultsDisableOnlyTheirOwner() {
        ModuleManager mgr = new ModuleManager();
        FakeGame game = new FakeGame();
        FakeModule broken = new FakeModule("broken", Category.HUD);
        FakeModule invalid = new FakeModule("invalid", null);
        FakeModule good = new FakeModule("working", Category.HUD);
        for (FakeModule module : Arrays.asList(broken, invalid, good)) {
            mgr.register(module);
            module.setEnabled(true);
        }
        for (int i = 0; i < 3; i++) {
            assertFalse(mgr.bridgeTick("broken", game, () -> { throw new IllegalStateException(); }));
            assertNull(mgr.hudCategory(invalid, game));
            assertTrue(mgr.bridgeTick("working", game, () -> good.calls.add("bridge")));
            mgr.tick(game);
        }
        assertEquals(Collections.singletonList(good), mgr.enabled());
        assertEquals(3, Collections.frequency(good.calls, "bridge"));
        assertEquals(2, game.notifications);
    }

    @Test
    void lifecycleFailuresLeaveModulesOffAndPanicStillReachesTheLastModule() {
        ModuleManager mgr = new ModuleManager();
        FakeModule first = new FakeModule("first", Category.HUD) {
            @Override protected void onEnable() { throw new IllegalStateException(); }
        };
        FakeModule second = new FakeModule("second", Category.HUD) {
            @Override protected void onDisable() { throw new AssertionError(); }
        };
        FakeModule third = new FakeModule("third", Category.HUD);
        for (FakeModule module : Arrays.asList(first, second, third)) {
            mgr.register(module);
            module.setEnabled(true);
        }
        assertFalse(first.isEnabled());
        assertEquals(1, first.disables);
        assertEquals(Arrays.asList("second", "third"), mgr.panic());
        assertTrue(mgr.enabled().isEmpty());
        assertEquals(1, mgr.errors().get("second").intValue());
    }

    @Test
    void saveAndLoadStateRoundTrip() {
        ModuleManager mgr = new ModuleManager();
        FakeModule a = new FakeModule("aim", Category.COMBAT);
        FakeModule b = new FakeModule("sprint", Category.MOVEMENT);
        mgr.register(a);
        mgr.register(b);
        a.setEnabled(true);
        a.setKeybind(82);
        a.setting("reach").setNumber(4.5);
        a.setting("mode").setMode(1);
        a.setting("flag").setBool(true);
        Map<String, Object> saved = mgr.saveState();
        String json = Json.stringify(saved);
        assertFalse(json.contains("sprint"), "default module should not appear in state");
        assertTrue(json.contains("aim"));
        Map<String, Object> state = Json.asObject(Json.parse(json));

        ModuleManager other = new ModuleManager();
        FakeModule a2 = new FakeModule("aim", Category.COMBAT);
        FakeModule b2 = new FakeModule("sprint", Category.MOVEMENT);
        b2.setEnabled(true);
        b2.setKeybind(55);
        b2.setting("reach").setNumber(6.0);
        other.register(a2);
        other.register(b2);
        other.loadState(state);
        assertTrue(a2.isEnabled());
        assertFalse(b2.isEnabled());
        assertEquals(82, a2.keybind());
        assertEquals(-1, b2.keybind());
        assertEquals(4.5, a2.setting("reach").asNumber());
        assertEquals(1, a2.setting("mode").asMode());
        assertTrue(a2.setting("flag").asBool());
        assertEquals(3.0, b2.setting("reach").asNumber());
        other.loadState(null);
        assertTrue(a2.isEnabled());
        Map<String, Object> withUnknown = new LinkedHashMap<String, Object>(state);
        Map<String, Object> en = new LinkedHashMap<String, Object>();
        en.put("ghost", Boolean.TRUE);
        withUnknown.put("enabled", en);
        withUnknown.put("settings", "garbage");
        other.loadState(withUnknown);
        assertFalse(a2.isEnabled());
        assertEquals(3.0, a2.setting("reach").asNumber());
    }

    @Test
    void panicDisablesAllEnabledModulesAndReturnsIds() {
        ModuleManager mgr = new ModuleManager();
        FakeModule a = new FakeModule("aim", Category.COMBAT);
        FakeModule b = new FakeModule("sprint", Category.MOVEMENT);
        FakeModule c = new FakeModule("esp", Category.RENDER);
        mgr.register(a);
        mgr.register(b);
        mgr.register(c);
        a.setEnabled(true);
        c.setEnabled(true);
        List<String> ids = mgr.panic();
        assertEquals(Arrays.asList("aim", "esp"), ids);
        assertTrue(mgr.enabled().isEmpty());
        assertFalse(a.isEnabled());
        assertFalse(c.isEnabled());
        assertTrue(mgr.panic().isEmpty());
    }

    @Test
    void resetSettingsRestoresDefaults() {
        FakeModule a = new FakeModule("aim", Category.COMBAT);
        a.setting("reach").setNumber(5.0);
        a.setting("flag").setBool(true);
        a.resetSettings();
        assertEquals(3.0, a.setting("reach").asNumber());
        assertFalse(a.setting("flag").asBool());
    }
}
