package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.XrayModule;

import java.lang.reflect.Method;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** The two callbacks share a filter: omit a block, or expose its retained neighbor's face. */
final class XrayVisibility implements Function<Object, Boolean>, BiPredicate<Object, Object> {
    private final Method stateAt;

    XrayVisibility(Object client) {
        Method read = null;
        if (client != null) {
            try {
                NameResolver names = NameResolver.forClass(client.getClass());
                ClassLoader loader = client.getClass().getClassLoader();
                String access = "net/minecraft/world/IBlockAccess";
                String position = "net/minecraft/util/BlockPos";
                Class<?> accessType = Class.forName(names.className(access).replace('/', '.'), false, loader);
                Class<?> posType = Class.forName(names.className(position).replace('/', '.'), false, loader);
                read = accessType.getMethod(names.methodName(access, "getBlockState",
                        "(Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;"), posType);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Block filtering remains available without neighbor lookup.
            }
        }
        stateAt = read;
    }

    XrayVisibility(Method stateAt) {
        this.stateAt = stateAt;
    }

    @Override
    public Boolean apply(Object state) {
        return CoreBridge.shouldCancelBlockRender(state);
    }

    @Override
    public boolean test(Object access, Object adjacent) {
        if (stateAt == null || access == null || adjacent == null) return false;
        try {
            Object module = RootState.get().modules().get("xray");
            if (!(module instanceof XrayModule) || !((XrayModule) module).filtering()) return false;
            return CoreBridge.shouldCancelBlockRender(stateAt.invoke(access, adjacent));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }
}
