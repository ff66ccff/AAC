package dev.aac.game;

import java.lang.reflect.Field;

/**
 * Silent W-Tap packet redirection. On a silent reset the client sprint state stays true; the
 * bridge temporarily clears EntityPlayerSP.serverSprintState so the vanilla update produces a
 * START_SPRINTING action packet. That packet is intercepted on NetworkManager.sendPacket and
 * rewritten to STOP_SPRINTING; the next client update then naturally emits START_SPRINTING
 * again. The server sees the usual stop/start pair while the local player never visibly stops
 * sprinting.
 */
final class WtapSilentPacket {
    private Class<?> packetClass;
    private Field actionField;
    private Object startAction;
    private Object stopAction;
    private boolean bound;
    private int phase;

    void bind(Class<?> c0bPacketClass) {
        if (bound) return;
        bound = true;
        if (c0bPacketClass == null) return;
        packetClass = c0bPacketClass;
        Field fallbackField = null;
        for (Field field : c0bPacketClass.getDeclaredFields()) {
            Class<?> type = field.getType();
            if (!type.isEnum()) continue;
            Object[] constants;
            try {
                constants = type.getEnumConstants();
            } catch (Throwable ignored) {
                continue;
            }
            if (constants == null || constants.length < 5) continue;
            Object start = byName(constants, "START_SPRINTING");
            Object stop = byName(constants, "STOP_SPRINTING");
            if (start == null && constants.length >= 5) start = constants[3];
            if (stop == null && constants.length >= 5) stop = constants[4];
            if (start == null || stop == null || start == stop) continue;
            if (byName(constants, "START_SPRINTING") != null) {
                try {
                    field.setAccessible(true);
                    actionField = field;
                    startAction = start;
                    stopAction = stop;
                    return;
                } catch (Throwable ignored) {
                }
            } else if (fallbackField == null) {
                fallbackField = field;
                startAction = start;
                stopAction = stop;
            }
        }
        if (fallbackField != null) {
            try {
                fallbackField.setAccessible(true);
                actionField = fallbackField;
            } catch (Throwable ignored) {
                actionField = null;
                startAction = null;
                stopAction = null;
            }
        }
    }

    private static Object byName(Object[] constants, String name) {
        for (Object constant : constants) {
            if (constant instanceof Enum && name.equals(((Enum<?>) constant).name())) {
                return constant;
            }
        }
        return null;
    }

    boolean ready() {
        return packetClass != null && actionField != null && startAction != null && stopAction != null;
    }

    /**
     * Arms a silent reset by clearing the client's reported server sprint state and returns
     * whether arming succeeded.
     */
    boolean arm(Object player, Field serverSprintState) {
        if (!ready() || player == null || serverSprintState == null) return false;
        try {
            serverSprintState.setBoolean(player, false);
            phase = 1;
            return true;
        } catch (Throwable ignored) {
            phase = 0;
            return false;
        }
    }

    /**
     * Rewrites an outgoing START_SPRINTING packet to STOP_SPRINTING while a silent reset is
     * waiting for the client's next update. Returns true when the packet was rewritten.
     */
    boolean rewriteStartToStop(Object packet) {
        if (phase != 1 || !ready() || packet == null || !packetClass.isInstance(packet)) return false;
        try {
            Object action = actionField.get(packet);
            if (action != startAction) return false;
            actionField.set(packet, stopAction);
            phase = 2;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Per-tick transition called at the start of the client tick before player updates. After a
     * rewritten STOP packet the client still believes it is sprinting on the server; clearing
     * serverSprintState again makes vanilla emit START_SPRINTING on this tick. The following
     * tick returns to idle.
     */
    void tickResume(Object player, Field serverSprintState) {
        if (phase == 2) {
            if (player != null && serverSprintState != null) {
                try {
                    serverSprintState.setBoolean(player, false);
                    phase = 3;
                } catch (Throwable ignored) {
                    phase = 0;
                }
            } else {
                phase = 0;
            }
        } else if (phase == 3) {
            phase = 0;
        }
    }

    void reset() {
        phase = 0;
    }

    int phaseForTests() {
        return phase;
    }
}
