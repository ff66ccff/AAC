package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

class WtapSilentBridgeTest {
    enum Action {
        START_SNEAKING, STOP_SNEAKING, STOP_SLEEPING,
        START_SPRINTING, STOP_SPRINTING, RIDING_JUMP, OPEN_INVENTORY
    }

    static final class Packet {
        Action action;
        Packet(Action action) { this.action = action; }
    }

    static final class Player {
        boolean serverSprintState = true;
    }

    private static Field stateField() throws Exception {
        Field f = Player.class.getDeclaredField("serverSprintState");
        f.setAccessible(true);
        return f;
    }

    private static WtapSilentPacket armed(Player player) throws Exception {
        WtapSilentPacket silent = new WtapSilentPacket();
        silent.bind(Packet.class);
        assertTrue(silent.arm(player, stateField()));
        return silent;
    }

    @Test
    void vanillaBridgeInterceptsStartSprintPacket() throws Exception {
        VanillaBridge bridge = new VanillaBridge();
        Player player = new Player();
        set(bridge, "wtapSilent", armed(player));
        Packet packet = new Packet(Action.START_SPRINTING);
        bridge.onPacketSend(packet);
        assertEquals(Action.STOP_SPRINTING, packet.action);
    }

    @Test
    void cbBridgeInterceptsStartSprintPacket() throws Exception {
        CbBridge bridge = new CbBridge();
        Player player = new Player();
        set(bridge, "wtapSilent", armed(player));
        Packet packet = new Packet(Action.START_SPRINTING);
        bridge.onPacketSend(packet);
        assertEquals(Action.STOP_SPRINTING, packet.action);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
