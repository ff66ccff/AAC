package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.XrayModule;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Client thread only. Chunk builders read the live filter, but never schedule reloads. */
final class XrayRefresh {
    private static final String CLIENT = "net/minecraft/client/Minecraft";
    private static final String GLOBAL = "net/minecraft/client/renderer/RenderGlobal";

    private Object world;
    private String applied = "";
    private int retry;
    private Class<?> bound;
    private Field worldField, globalField;
    private Method reload;

    void tick(Object client) {
        try {
            Object raw = RootState.get().modules().get("xray");
            XrayModule module = raw instanceof XrayModule ? (XrayModule) raw : null;
            String wanted = module == null ? "" : module.meshFilter();
            if (wanted.isEmpty() && world == null) return;
            dev.aac.core.game.GameApi game = RootState.get().game();
            if (client == null || game == null || !game.inWorld()) {
                reset(null);
                return;
            }
            if (client.getClass() != bound) bind(client.getClass(), NameResolver.forClass(client.getClass()));
            if (worldField == null || globalField == null) return;
            update(worldField.get(client), globalField.get(client), wanted);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // An unsupported mapping must not interrupt client ticks.
        }
    }

    void bind(Class<?> type, NameResolver names) throws ReflectiveOperationException {
        reset(null);
        bound = type;
        worldField = globalField = null;
        if (!names.hasMembers()) return;
        Field w = type.getDeclaredField(names.fieldName(CLIENT, "theWorld"));
        Field g = type.getDeclaredField(names.fieldName(CLIENT, "renderGlobal"));
        w.setAccessible(true);
        g.setAccessible(true);
        reload = g.getType().getMethod(names.methodName(GLOBAL, "loadRenderers", "()V"));
        reload.setAccessible(true);
        worldField = w;
        globalField = g;
    }

    private void reset(Object nextWorld) {
        world = nextWorld;
        applied = "";
        retry = 0;
    }

    void update(Object current, Object renderer, String wanted) {
        if (current != world) reset(current);
        if (world == null || renderer == null || reload == null || wanted.equals(applied)) return;
        if (retry > 0) {
            retry--;
            return;
        }
        try {
            // The filter applies globally, including chunks outside the marker range.
            reload.invoke(renderer);
            if (wanted.isEmpty()) reset(null);
            else applied = wanted;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            // A partial rebuild may have changed meshes even if the call failed.
            applied = null;
            retry = 20;
        }
    }
}
