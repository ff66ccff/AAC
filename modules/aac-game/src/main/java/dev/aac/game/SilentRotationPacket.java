package dev.aac.game;

import java.lang.reflect.Constructor;

/** Builds a C05PacketPlayerLook to send a server-only aim rotation. */
final class SilentRotationPacket {
    private Constructor<?> lookCtor;
    private boolean bound;

    void bind(Class<?> baseClass, Class<?> lookClass) {
        if (bound) return;
        bound = true;
        if (baseClass == null || lookClass == null) return;
        if (!baseClass.isAssignableFrom(lookClass)) return;
        for (Constructor<?> ctor : lookClass.getDeclaredConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 3 && params[0] == float.class && params[1] == float.class
                    && params[2] == boolean.class) {
                try {
                    ctor.setAccessible(true);
                    lookCtor = ctor;
                } catch (Throwable ignored) {
                }
                return;
            }
        }
    }

    boolean ready() {
        return lookCtor != null;
    }

    Object look(float yaw, float pitch, boolean onGround) {
        if (lookCtor == null) return null;
        try {
            return lookCtor.newInstance(yaw, pitch, Boolean.valueOf(onGround));
        } catch (Throwable ignored) {
            return null;
        }
    }
}
