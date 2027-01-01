package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.core.modules.ArmorStatusModule;
import dev.aac.core.modules.BacktrackModule;
import dev.aac.core.modules.PotionStatusModule;
import dev.aac.core.modules.TimerModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class StabilityTest extends BridgeTestFixture {
    static class Client {
        Object world = new Object();
        Object player = new Object();
        Client timer = this;
        float speed = 1.6f;
        Client settings = this;
        Client forward = this;
        boolean pressed = true;
    }

    @Test
    void panicReleasesHeldForwardAndTimerImmediatelyOnBothBridges() throws Exception {
        RootState root = RootState.get();
        TimerModule timer = new TimerModule();
        root.modules().register(timer);
        for (GameApi bridge : new GameApi[] {new VanillaBridge(), new CbBridge()}) {
            Client client = new Client();
            Class<?> type = bridge.getClass();
            field(type, "minecraft").set(bridge, client);
            field(type, "fTimer").set(bridge, field(Client.class, "timer"));
            field(type, "fTimerSpeed").set(bridge, field(Client.class, "speed"));
            field(type, "antiAfkMoveHeld").setBoolean(bridge, true);
            if (bridge instanceof VanillaBridge) {
                field(type, "fKeyPressed").set(bridge, field(Client.class, "pressed"));
                field(type, "kbForward").set(bridge, client);
            } else {
                field(type, "fSettings").set(bridge, field(Client.class, "settings"));
                field(type, "fForwardKey").set(bridge, field(Client.class, "forward"));
                field(type, "fPressed").set(bridge, field(Client.class, "pressed"));
            }
            timer.setEnabled(true);
            root.setGameApi(bridge);
            root.disableAllModules();
            assertFalse(timer.isEnabled() || client.pressed);
            assertFalse(field(type, "antiAfkMoveHeld").getBoolean(bridge));
            assertEquals(1.0f, client.speed);
        }
    }

    @Test
    void failingArmorSnapshotDoesNotStarvePotionsOrDisableTheOverlay() throws Exception {
        AtomicInteger potions = new AtomicInteger();
        HudSource source = (HudSource) Proxy.newProxyInstance(HudSource.class.getClassLoader(),
                new Class<?>[] {HudSource.class}, (proxy, method, args) -> {
                    if ("fillArmor".equals(method.getName())) throw new IllegalStateException();
                    if ("fillPotions".equals(method.getName())) potions.incrementAndGet();
                    if ("hasTarget".equals(method.getName())) return false;
                    return null;
                });
        ArmorStatusModule armor = new ArmorStatusModule();
        PotionStatusModule potion = new PotionStatusModule();
        RootState.get().modules().register(armor);
        RootState.get().modules().register(potion);
        armor.setEnabled(true);
        potion.setEnabled(true);
        OverlayRenderer renderer = new OverlayRenderer(null, Client.class, null, null, source);
        Method update = OverlayRenderer.class.getDeclaredMethod("updateHudModels");
        update.setAccessible(true);
        for (int i = 0; i < 5; i++) update.invoke(renderer);
        assertFalse(armor.isEnabled());
        assertEquals(3, RootState.get().modules().errors().get("armor_status").intValue());
        assertTrue(potion.isEnabled());
        assertEquals(5, potions.get());
        assertFalse(field(OverlayRenderer.class, "failed").getBoolean(renderer));
    }

    @Test
    void backtrackDropsHistoryOnWorldReplacementDisconnectAndReconnect() throws Exception {
        RootState root = RootState.get();
        BacktrackModule history = new BacktrackModule();
        root.modules().register(history);
        history.setEnabled(true);
        history.setting("mode").setMode("STATIC");
        history.setting("delay").setNumber(500);
        Client client = new Client();
        CbBridge bridge = new CbBridge();
        field(CbBridge.class, "minecraft").set(bridge, client);
        field(CbBridge.class, "fWorld").set(bridge, field(Client.class, "world"));
        field(CbBridge.class, "fPlayer").set(bridge, field(Client.class, "player"));
        root.setGameApi(bridge);
        root.tick();
        for (int i = 0; i < 65; i++) history.record(i * 1_000_000L, i, 0, 0);
        assertEquals(64, history.delayedPosition(500_000_000L)[0]);
        assertEquals(1, history.delayedPosition(501_000_000L)[0]);
        client.world = new Object();
        root.tick();
        assertNull(history.delayedPosition(600_000_000L));
        history.record(1L, 77, 0, 0);
        client.world = null;
        root.tick();
        assertNull(history.delayedPosition(2L));
        client.world = new Object();
        root.tick();
        history.record(3L, 99, 0, 0);
        assertEquals(99, history.delayedPosition(4L)[0]);
    }
}
