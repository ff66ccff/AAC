package dev.aac.game;

import java.lang.reflect.Method;

/** Compatibility GL attribute stack. Includes separate RGB/alpha factors and the depth write mask. */
final class GlAttributes {
    static final int COLOR = 0x00000001 | 0x00004000;
    static final int SHAPE = 0x00000002 | 0x00000004 | 0x00000008;
    static final int DRAW = COLOR | SHAPE | 0x00000100 | 0x00002000;
    static final int SCREEN = DRAW | 0x00000800 | 0x00001000 | 0x00040000;

    private final Method push, pop;

    GlAttributes(Class<?> gl) throws NoSuchMethodException {
        push = gl.getMethod("glPushAttrib", int.class);
        pop = gl.getMethod("glPopAttrib");
    }

    void push(int mask) throws ReflectiveOperationException {
        push.invoke(null, mask);
    }

    void pop() {
        try {
            pop.invoke(null);
        } catch (ReflectiveOperationException ignored) {
        }
    }
}
