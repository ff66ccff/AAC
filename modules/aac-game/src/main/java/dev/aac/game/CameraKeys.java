package dev.aac.game;

import dev.aac.core.game.GameApi;
import dev.aac.core.modules.FreeCamModule;
import dev.aac.core.modules.FreeLookModule;
import dev.aac.core.modules.RearviewModule;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;

import java.lang.reflect.Field;
import java.util.function.IntPredicate;

/** Camera keys use physical edges. A key pressed in a screen stays blocked until release. */
final class CameraKeys {
    private final String[] ids = {"freecam", "rearview", "freelook"};
    private final int[] lastCode = {-1, -1, -1};
    private final boolean[] held = new boolean[3];

    void poll(ModuleManager modules, GameApi game, int menuKey, boolean allowed, IntPredicate pressed) {
        boolean claimed = false;
        for (int i = 0; i < ids.length; i++) {
            AacModule module = modules.get(ids[i]);
            int code = module == null ? -1 : module.keybind();
            boolean valid = code > 1 && code < 256 && code != menuKey;
            boolean down = valid && pressed.test(code);
            boolean changed = lastCode[i] != -1 && lastCode[i] != code;
            boolean edge = down != held[i];
            lastCode[i] = code;
            held[i] = down;
            if (module == null || !module.isEnabled()) continue;
            if (!allowed || !valid || claimed || changed) {
                cancel(module);
                continue;
            }
            if (edge) {
                if (module instanceof FreeCamModule) ((FreeCamModule) module).onKey(down);
                if (module instanceof RearviewModule) ((RearviewModule) module).onKey(down);
                if (module instanceof FreeLookModule && game != null) ((FreeLookModule) module).onKey(down, game);
            }
            claimed = (module instanceof FreeCamModule && ((FreeCamModule) module).isActive())
                    || (module instanceof RearviewModule && ((RearviewModule) module).isActive());
        }
    }

    private static void cancel(AacModule module) {
        if (module instanceof FreeCamModule) {
            FreeCamModule camera = (FreeCamModule) module;
            if (camera.isActive()) camera.reset();
        } else if (module instanceof RearviewModule) {
            ((RearviewModule) module).cancelView();
        } else if (module instanceof FreeLookModule) {
            ((FreeLookModule) module).restoreLook();
        }
    }

    /** Clear the final movement sample after the host has polled raw input for the detached camera. */
    static final class Movement {
        private Class<?> bound;
        private Field forward, strafe, jump, sneak;

        void isolate(Object client, Object input) {
            if (input == null || client == null) return;
            AacModule module = dev.aac.core.RootState.get().modules().get("freecam");
            if (!(module instanceof FreeCamModule) || !module.isEnabled() || !((FreeCamModule) module).isActive()) return;
            try {
                if (bound != input.getClass()) bind(input.getClass(), NameResolver.forClass(client.getClass()));
                clear(input);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Keep the bridge's key release fallback when the movement fields are unmapped.
            }
        }

        void bind(Class<?> type, NameResolver names) throws ReflectiveOperationException {
            bound = type;
            forward = null;
            if (!names.hasMembers()) return;
            String owner = "net/minecraft/util/MovementInput";
            Field f = type.getField(names.fieldName(owner, "moveForward"));
            Field s = type.getField(names.fieldName(owner, "moveStrafe"));
            Field j = type.getField(names.fieldName(owner, "jump"));
            Field n = type.getField(names.fieldName(owner, "sneak"));
            if (f.getType() != float.class || s.getType() != float.class
                    || j.getType() != boolean.class || n.getType() != boolean.class) return;
            forward = f;
            strafe = s;
            jump = j;
            sneak = n;
        }

        void clear(Object input) throws IllegalAccessException {
            if (forward == null) return;
            forward.setFloat(input, 0);
            strafe.setFloat(input, 0);
            jump.setBoolean(input, false);
            sneak.setBoolean(input, false);
        }
    }
}
