package dev.aac.game;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/**
 * Constructs the two 1.8.9 packets used by NoSlow NCP/INTERACT modes:
 * C07PacketPlayerDigging(RELEASE_USE_ITEM) and C08PacketPlayerBlockPlacement.
 * All classes are supplied by the bridge from its namespace mapping, while constructors,
 * action enums and getters are discovered structurally to work for vanilla, Forge, Lunar
 * and both CheatBreaker builds.
 */
final class NoSlowPacketTool {
    private Class<?> c07Class;
    private Class<?> c08Class;
    private Constructor<?> c07Ctor;
    private Constructor<?> c08Ctor;
    private Constructor<?> blockPosCtor;
    private Object releaseAction;
    private Object facingDown;
    private Method c08Direction;
    private Method c08Stack;
    private boolean bound;

    void bind(Class<?> c07, Class<?> c08, Class<?> stackClass) {
        if (bound) return;
        bound = true;
        if (c07 == null || c08 == null) return;
        c07Class = c07;
        c08Class = c08;
        Class<?> blockPosClass = null;
        for (Constructor<?> ctor : c07.getDeclaredConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length != 3) continue;
            if (!params[0].isEnum() || !params[2].isEnum()) continue;
            Class<?> bp = params[1];
            Constructor<?> bpCtor = findIntCtor(bp);
            if (bpCtor == null) continue;
            Object release = enumConstant(params[0], "RELEASE_USE_ITEM", 5);
            Object down = enumConstant(params[2], "DOWN", 0);
            if (release == null || down == null) continue;
            try {
                ctor.setAccessible(true);
                bpCtor.setAccessible(true);
            } catch (Throwable ignored) {
                continue;
            }
            c07Ctor = ctor;
            blockPosCtor = bpCtor;
            blockPosClass = bp;
            releaseAction = release;
            facingDown = down;
            break;
        }
        if (blockPosClass == null || blockPosCtor == null) return;
        for (Constructor<?> ctor : c08.getDeclaredConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length != 6) continue;
            if (params[0] != blockPosClass || params[1] != int.class) continue;
            if (!params[2].isAssignableFrom(stackClass) && !stackClass.isAssignableFrom(params[2])) continue;
            if (params[3] != float.class || params[4] != float.class || params[5] != float.class) continue;
            try {
                ctor.setAccessible(true);
            } catch (Throwable ignored) {
                continue;
            }
            c08Ctor = ctor;
            break;
        }
        for (Method method : c08.getDeclaredMethods()) {
            Class<?>[] params = method.getParameterTypes();
            if (params.length != 0) continue;
            if (method.getReturnType() == int.class && c08Direction == null) {
                c08Direction = method;
            } else if (method.getReturnType() == stackClass || method.getReturnType().isAssignableFrom(stackClass)) {
                if (c08Stack == null) c08Stack = method;
            }
        }
    }

    private static Constructor<?> findIntCtor(Class<?> type) {
        for (Constructor<?> ctor : type.getDeclaredConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 3 && params[0] == int.class && params[1] == int.class
                    && params[2] == int.class) {
                return ctor;
            }
        }
        return null;
    }

    private static Object enumConstant(Class<?> enumType, String name, int ordinal) {
        Object[] constants;
        try {
            constants = enumType.getEnumConstants();
        } catch (Throwable ignored) {
            return null;
        }
        if (constants == null || constants.length == 0) return null;
        for (Object constant : constants) {
            if (constant instanceof Enum && name.equals(((Enum<?>) constant).name())) {
                return constant;
            }
        }
        return ordinal >= 0 && ordinal < constants.length ? constants[ordinal] : null;
    }

    boolean ready() {
        return c07Ctor != null && c08Ctor != null && blockPosCtor != null
                && releaseAction != null && facingDown != null;
    }

    private Object blockPos(int x, int y, int z) {
        if (blockPosCtor == null) return null;
        try {
            return blockPosCtor.newInstance(x, y, z);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** C07PacketPlayerDigging(RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN). */
    Object releaseUse() {
        if (c07Ctor == null || releaseAction == null || facingDown == null) return null;
        try {
            return c07Ctor.newInstance(releaseAction, blockPos(0, 0, 0), facingDown);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Empty use-item C08 reset packet with direction 255 and null stack. */
    Object emptyUse() {
        if (c08Ctor == null) return null;
        try {
            return c08Ctor.newInstance(blockPos(-1, -1, -1), 255, null, 0.0f, 0.0f, 0.0f);
        } catch (Throwable ignored) {
            return null;
        }
    }

    Object place(Object position, int direction, Object stack) {
        if (c08Ctor == null || position == null) return null;
        try {
            return c08Ctor.newInstance(position, direction, stack, 0.0f, 0.0f, 0.0f);
        } catch (Throwable ignored) {
            return null;
        }
    }

    boolean isUseItemPlacement(Object packet) {
        if (packet == null || c08Class == null || !c08Class.isInstance(packet)) return false;
        return direction(packet) == 255;
    }

    int direction(Object packet) {
        if (c08Direction == null || packet == null) return -1;
        try {
            Object value = c08Direction.invoke(packet);
            return value instanceof Number ? ((Number) value).intValue() : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    Object stack(Object packet) {
        if (c08Stack == null || packet == null) return null;
        try {
            return c08Stack.invoke(packet);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
