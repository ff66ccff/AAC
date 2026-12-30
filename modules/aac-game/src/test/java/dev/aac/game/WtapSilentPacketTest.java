package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

class WtapSilentPacketTest {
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

    @Test
    void rewritesStartToStopThenRearmsServerStateLikeRavenXd() throws Exception {
        Field state = Player.class.getDeclaredField("serverSprintState");
        state.setAccessible(true);
        Player player = new Player();
        WtapSilentPacket silent = new WtapSilentPacket();
        silent.bind(Packet.class);
        assertTrue(silent.ready());
        assertTrue(silent.arm(player, state));
        assertFalse(state.getBoolean(player));
        assertEquals(1, silent.phaseForTests());

        Packet start = new Packet(Action.START_SPRINTING);
        assertTrue(silent.rewriteStartToStop(start));
        assertEquals(Action.STOP_SPRINTING, start.action);
        assertEquals(2, silent.phaseForTests());

        // Next tick clears the reported server state, allowing vanilla to send START naturally.
        silent.tickResume(player, state);
        assertFalse(state.getBoolean(player));
        assertEquals(3, silent.phaseForTests());
        Packet stop = new Packet(Action.STOP_SPRINTING);
        assertFalse(silent.rewriteStartToStop(stop));
        assertEquals(Action.STOP_SPRINTING, stop.action);

        silent.tickResume(player, state);
        assertEquals(0, silent.phaseForTests());
        Packet laterStart = new Packet(Action.START_SPRINTING);
        assertFalse(silent.rewriteStartToStop(laterStart));
        assertEquals(Action.START_SPRINTING, laterStart.action);
    }

    @Test
    void idleAndWrongActionAreNotRewritten() throws Exception {
        Field state = Player.class.getDeclaredField("serverSprintState");
        Player player = new Player();
        WtapSilentPacket silent = new WtapSilentPacket();
        silent.bind(Packet.class);
        Packet start = new Packet(Action.START_SPRINTING);
        assertFalse(silent.rewriteStartToStop(start));
        assertTrue(silent.arm(player, state));
        Packet sneak = new Packet(Action.START_SNEAKING);
        assertFalse(silent.rewriteStartToStop(sneak));
        assertEquals(Action.START_SNEAKING, sneak.action);
    }
}
