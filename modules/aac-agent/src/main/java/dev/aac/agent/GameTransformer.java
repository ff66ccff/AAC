package dev.aac.agent;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Instrumentation transformer. Two trigger paths:
 * <ol>
 *   <li>Hot injection: {@link #retransformLoaded(Instrumentation)} re-defines the already
 *       loaded client classes from the current plan, so bytes go through {@code transform}.</li>
 *   <li>Cold start ({@code -javaagent}): classes are transformed as they are loaded.</li>
 * </ol>
 *
 * <p>For CheatBreaker the target method name is not known before the class is loaded, so
 * {@link CbResolver} is asked once the Minecraft class bytes are seen.</p>
 */
public final class GameTransformer implements ClassFileTransformer {
    private final Instrumentation inst;
    private final Map<String, List<HookSpec>> specsByOwner = new ConcurrentHashMap<>();
    private volatile boolean active;

    public GameTransformer(Instrumentation inst) {
        this.inst = inst;
    }

    public void setSpecs(Map<String, List<HookSpec>> specs) {
        specsByOwner.clear();
        specsByOwner.putAll(specs);
        active = !specs.isEmpty();
    }

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (!active || className == null) return null;
        try {
            List<HookSpec> specs = specsByOwner.get(className);
            if (specs == null || specs.isEmpty()) return null;
            if (BytecodePatcher.isPatched(classfileBuffer)) return null;
            byte[] out = BytecodePatcher.patch(classfileBuffer, specs);
            if (out != null) {
                AgentLog.info("patched " + className + " (" + specs.size() + " hook spec(s), loader="
                        + (loader == null ? "bootstrap" : loader.getClass().getName()) + ")");
            }
            return out;
        } catch (Throwable t) {
            AgentLog.error("transform failed for " + className, t);
            return null;
        }
    }

    /** Resolves live class objects for the planned owners that are already loaded. */
    public List<Class<?>> loadedTargets() {
        List<Class<?>> out = new ArrayList<>();
        Set<String> names = specsByOwner.keySet();
        for (Class<?> c : inst.getAllLoadedClasses()) {
            if (c.isArray() || c.isPrimitive() || c.isInterface()) continue;
            String internal = c.getName().replace('.', '/');
            if (names.contains(internal)) {
                try {
                    if (inst.isModifiableClass(c)) out.add(c);
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    /** Re-defines every planned owner that is already loaded. */
    public void retransformLoaded(Instrumentation inst) {
        List<Class<?>> targets = loadedTargets();
        if (targets.isEmpty()) {
            AgentLog.warn("no planned hook targets are loaded yet; waiting for class load");
            return;
        }
        try {
            inst.retransformClasses(targets.toArray(new Class<?>[0]));
            AgentLog.info("retransformed " + targets.size() + " class(es)");
        } catch (Throwable t) {
            AgentLog.error("retransform failed for " + targets, t);
        }
    }

    public List<String> plannedOwners() {
        return Collections.unmodifiableList(new ArrayList<>(specsByOwner.keySet()));
    }
}
