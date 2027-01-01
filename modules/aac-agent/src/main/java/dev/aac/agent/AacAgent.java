package dev.aac.agent;

import dev.aac.api.Environment;
import dev.aac.api.Namespace;

import java.lang.instrument.Instrumentation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent entry point. Works both as {@code -javaagent} (cold start, transform on load) and
 * through {@code VirtualMachine.loadAgent} (hot injection into a running client).
 */
public final class AacAgent {
    private static volatile boolean installed;
    private static volatile Instrumentation instrumentation;
    private static volatile GameTransformer transformer;
    private static volatile boolean lunarHost;
    private static volatile Map<String, List<HookSpec>> nativeSpecs;

    private AacAgent() {}

    public static void premain(String args, Instrumentation inst) {
        install(inst, args, "premain");
        // Lunar's Genesis loader builds its own class path from java.class.path and bakes the
        // classes it loads into a persistent cache; keeping the agent jar out of that path
        // makes the patched classes (which only reference JDK types) self-contained and stops
        // Lunar from caching stale copies of AAC itself.
        if (!lunarHost && !"false".equals(System.getProperty("aac.extendClassPath", "true"))) {
            extendClassPathProperty();
        }
    }

    /** True when the process was started by Lunar's Genesis launcher. */
    static boolean detectLunarHost() {
        if (System.getProperty("lunar.dataDir") != null) return true;
        try {
            return ClassLoader.getSystemResource("com/moonsworth/lunar/genesis/Genesis.class") != null;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void agentmain(String args, Instrumentation inst) {
        install(inst, args, "hot-inject");
        // Lunar's Genesis loader bakes every class it can see from its class path; since the
        // injected hooks are self-contained and the bridge loads through bootstrap, there is
        // no reason to expose the agent jar to that loader.
        if (!lunarHost) {
            exposeToGameLoaders(inst);
        }
    }

    /** Self location as a jar file, or null when running from an exploded directory. */
    static java.io.File agentJar() {
        try {
            java.net.URL url = AacAgent.class.getProtectionDomain().getCodeSource().getLocation();
            if (url == null) return null;
            java.io.File file = new java.io.File(url.toURI());
            return file.isFile() && file.getName().endsWith(".jar") ? file : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Cold start on hosts that build their own class path from {@code java.class.path} after
     * premain (Lunar's Genesis does exactly that): add the agent jar so the host's class
     * loader can find the hook classes.
     */
    static void extendClassPathProperty() {
        java.io.File jar = agentJar();
        if (jar == null) return;
        String cp = System.getProperty("java.class.path", "");
        if (cp.contains(jar.getAbsolutePath())) return;
        System.setProperty("java.class.path", cp.isEmpty() ? jar.getAbsolutePath() : cp + java.io.File.pathSeparator + jar.getAbsolutePath());
        AgentLog.note("extended java.class.path with agent jar");
    }

    /**
     * Hot injection: custom game loaders (Lunar's GenesisClassLoader / IchorClassLoader) index
     * their class path once at startup, so the agent jar is registered on every loader that
     * has already defined game classes. Both are {@link java.net.URLClassLoader}s whose
     * {@code addURL} updates their index.
     */
    static void exposeToGameLoaders(Instrumentation inst) {
        java.io.File jar = agentJar();
        if (jar == null) return;
        try {
            java.net.URL url = jar.toURI().toURL();
            java.util.IdentityHashMap<ClassLoader, Boolean> seen = new java.util.IdentityHashMap<>();
            for (Class<?> c : inst.getAllLoadedClasses()) {
                ClassLoader loader = c.getClassLoader();
                if (loader == null || loader == ClassLoader.getSystemClassLoader() || seen.containsKey(loader)) continue;
                if (!(loader instanceof java.net.URLClassLoader)) continue;
                String n = loader.getClass().getName();
                boolean gameLoader = n.startsWith("com.moonsworth.lunar.") || n.startsWith("net.minecraft.launchwrapper.")
                        || c.getName().startsWith("net.minecraft.") || c.getName().startsWith("com.cheatbreaker.");
                if (!gameLoader) continue;
                seen.put(loader, Boolean.TRUE);
                try {
                    java.lang.reflect.Method add = loader.getClass().getMethod("addURL", java.net.URL.class);
                    add.invoke(loader, url);
                    AgentLog.info("registered agent jar on loader " + n);
                } catch (Throwable t) {
                    AgentLog.warn("could not register agent jar on loader " + n + ": " + t);
                }
            }
        } catch (Throwable t) {
            AgentLog.warn("exposeToGameLoaders failed: " + t);
        }
    }

    public static Instrumentation instrumentation() {
        return instrumentation;
    }

    public static GameTransformer transformer() {
        return transformer;
    }

    /** Called by the native injector before {@link #nativeAttach}: records the agent JAR path. */
    public static void nativeSetJar(String path) {
        dev.aac.api.Resources.setFallbackJar(path);
    }

    /**
     * Native JVMTI entry point used when the Attach API is disabled. The native helper loads
     * this jar on the bootstrap search path, calls this method, and then routes
     * ClassFileLoadHook bytes through {@link #nativeTransform(String, byte[])}.
     */
    public static synchronized boolean nativeAttach(String[] loadedClassNames) {
        if (installed) {
            AgentLog.warn("native attach skipped: AAC agent is already installed");
            return false;
        }
        installed = true;
        nativeSpecs = buildSpecs();
        lunarHost = detectLunarHost();
        List<String> loaded = loadedClassNames == null
                ? new ArrayList<String>()
                : Arrays.asList(loadedClassNames);
        Environment env = HookPlan.detectEnvironment(loaded);
        if (lunarHost) env = Environment.LUNAR;
        AgentLog.start("native-inject");
        try {
            AgentLog.info("detected environment: " + env + " (java " + System.getProperty("java.version") + ")");
            if (nativeSpecs.isEmpty()) AgentLog.warn("no hook plan");
            AgentLog.info("plan: " + describe(nativeSpecs));
            dev.aac.game.GameBootstrap.attachToAgent();
            AgentLog.info("AAC agent installed (native-inject), JVMTI ClassFileLoadHook bridge ready");
            return true;
        } catch (Throwable t) {
            AgentLog.error("native agent install failed", t);
            return false;
        }
    }

    /** Returns the class owners that the native side should retransform immediately. */
    public static String[] nativeTargets() {
        Map<String, List<HookSpec>> specs = nativeSpecs;
        if (specs == null || specs.isEmpty()) return new String[0];
        return specs.keySet().toArray(new String[0]);
    }

    /**
     * Loads every class the bytecode patcher needs before ClassFileLoadHook fires. Calling
     * Java code from inside a JVMTI retransform hook must not trigger class loading, otherwise
     * the VM raises ClassCircularityError; the native helper invokes this once after
     * {@link #nativeAttach(String[])} and before enabling/triggering retransformation.
     */
    public static synchronized void nativeWarmup() {
        try {
            AgentLog.info("native warmup");
            org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
            cw.visit(org.objectweb.asm.Opcodes.V1_8, org.objectweb.asm.Opcodes.ACC_PUBLIC,
                    "aac/Warmup", null, "java/lang/Object", null);
            addWarmupMethod(cw, "tick", "()V");
            addWarmupMethod(cw, "render", "()V");
            addWarmupMethod(cw, "chat", "(Ljava/lang/String;)V");
            addWarmupMethod(cw, "packet", "(Ljava/lang/Object;)V");
            addWarmupMethod(cw, "receive", "(Ljava/lang/Object;)V");
            addWarmupMethod(cw, "block", "(Ljava/lang/Object;)Z");
            addWarmupMethod(cw, "entity", "(Ljava/lang/Object;)V");
            cw.visitEnd();
            byte[] bytes = cw.toByteArray();
            List<HookSpec> specs = new ArrayList<HookSpec>();
            specs.add(HookSpec.env("aac/Warmup", "tick", "()V", Hooks.CLIENT_TICK, 0));
            specs.add(HookSpec.ret("aac/Warmup", "render", "()V", Hooks.CLIENT_RENDER, 0));
            specs.add(HookSpec.chatSend("aac/Warmup", "chat"));
            specs.add(HookSpec.packetCancel("aac/Warmup", "packet", "(Ljava/lang/Object;)V"));
            specs.add(HookSpec.chatReceive("aac/Warmup", "receive", "(Ljava/lang/Object;)V"));
            specs.add(HookSpec.renderBlockCancel("aac/Warmup", "block", "(Ljava/lang/Object;)Z"));
            specs.add(HookSpec.env("aac/Warmup", "entity", "(Ljava/lang/Object;)V", Hooks.RENDER_ENTITY, 0));
            byte[] out = BytecodePatcher.patch(bytes, specs);
            AgentLog.info("native warmup done: " + (out == null ? "no-change" : out.length + " bytes"));
        } catch (Throwable t) {
            AgentLog.error("native warmup failed", t);
        }
    }

    private static void addWarmupMethod(org.objectweb.asm.ClassWriter cw, String name, String desc) {
        org.objectweb.asm.MethodVisitor mv = cw.visitMethod(
                org.objectweb.asm.Opcodes.ACC_PUBLIC, name, desc, null, null);
        mv.visitCode();
        if (desc.endsWith(")Z")) {
            mv.visitInsn(org.objectweb.asm.Opcodes.ICONST_1);
            mv.visitInsn(org.objectweb.asm.Opcodes.IRETURN);
        } else {
            mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        }
        mv.visitMaxs(1, 3);
        mv.visitEnd();
    }

    /** Applies the existing AAC patcher to bytes supplied by JVMTI ClassFileLoadHook. */
    public static byte[] nativeTransform(String owner, byte[] bytes) {
        Map<String, List<HookSpec>> specs = nativeSpecs;
        if (owner == null || bytes == null || specs == null) return null;
        List<HookSpec> mine = specs.get(owner);
        if (mine == null || mine.isEmpty()) return null;
        try {
            byte[] out = BytecodePatcher.patch(bytes, mine);
            if (out != null) AgentLog.info("patched " + owner + " (native JVMTI, " + mine.size() + " hook spec(s))");
            return out;
        } catch (Throwable t) {
            AgentLog.error("native transform failed for " + owner, t);
            return null;
        }
    }

    static synchronized void install(Instrumentation inst, String args, String mode) {
        if (installed) return;
        installed = true;
        instrumentation = inst;
        lunarHost = detectLunarHost();
        AgentLog.start(mode);
        try {
            // Append the agent jar to the bootstrap class loader so that Hooks / GameRuntime
            // are the SAME classes no matter which loader defines the Minecraft classes
            // (LaunchClassLoader, Lunar's Genesis loader, the system loader, ...).
            appendToBootstrap(inst);
            List<String> loaded = new ArrayList<>();
            for (Class<?> c : inst.getAllLoadedClasses()) loaded.add(c.getName());
            Environment env = HookPlan.detectEnvironment(loaded);
            if (lunarHost) env = Environment.LUNAR;
            AgentLog.info("detected environment: " + env + (lunarHost ? " (lunar host)" : "")
                    + " (java " + System.getProperty("java.version") + ")");

            Map<String, List<HookSpec>> specs = buildSpecs();
            if (specs.isEmpty()) AgentLog.warn("no hook plan");

            GameTransformer t = new GameTransformer(inst);
            t.setSpecs(specs);
            transformer = t;
            inst.addTransformer(t, true);
            AgentLog.info("plan: " + describe(specs));
            // Publish the runtime first: patched methods call System.getProperties().get("aac.runtime")
            // and dispatch to it as a BiConsumer, so the property must never be missing.
            dev.aac.game.GameBootstrap.attachToAgent();
            t.retransformLoaded(inst);
            AgentLog.info("AAC agent installed (" + mode + "), retransformable=" + inst.isRetransformClassesSupported());
        } catch (Throwable t) {
            AgentLog.error("agent install failed", t);
        }
    }

    private static void appendToBootstrap(Instrumentation inst) {
        try {
            java.net.URL url = AacAgent.class.getProtectionDomain().getCodeSource().getLocation();
            if (url == null) return;
            java.io.File file = new java.io.File(url.toURI());
            if (file.isFile() && file.getName().endsWith(".jar")) {
                inst.appendToBootstrapClassLoaderSearch(new java.util.jar.JarFile(file));
                AgentLog.info("appended agent jar to bootstrap search: " + file.getName());
            }
        } catch (Throwable t) {
            AgentLog.warn("bootstrap append skipped: " + t);
        }
    }

    /** Logs a one-line runtime summary every few seconds so integration runs are observable. */
    private static void startStatsThread() {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    while (true) {
                        Thread.sleep(5000L);
                        dev.aac.game.GameRuntime rt = dev.aac.game.GameRuntime.get();
                        AgentLog.info("stats: " + rt.summary());
                    }
                } catch (InterruptedException ignored) {
                }
            }
        }, "Common-Cleaner");
        t.setDaemon(true);
        t.start();
    }

    /**
     * All 1.8.9 tick variants we know how to find. The list is intentionally namespace
     * complete: vanilla/OptiFine keep obfuscated class names ({@code ave}) while Forge
     * deobfuscates class names to {@code net.minecraft.client.Minecraft} and renames members
     * to SRG ({@code func_71407_l}); Lunar uses the official names ({@code runTick}). The
     * patcher only touches a class whose method actually matches, so listing every variant
     * costs nothing and removes the need to guess the environment before the game loads.
     */
    public static Map<String, List<HookSpec>> buildSpecs() {
        Map<String, List<HookSpec>> specs = new LinkedHashMap<>();
        // Vanilla / OptiFine: net.minecraft.client.Minecraft -> ave, runTick -> s
        add(specs, HookPlan.vanilla1889(Namespace.OBF));
        // Forge: class name stays net/minecraft/client/Minecraft, methods become func_*
        add(specs, HookPlan.vanilla1889(Namespace.SRG));
        // Outgoing chat: obfuscated vanilla/OptiFine and SRG-named Forge.
        addChat(specs, HookPlan.chat1889(Namespace.OBF));
        addChat(specs, HookPlan.chat1889(Namespace.SRG));
        // Lunar: official names (runTick) and GuiScreen#handleInput
        add(specs, HookPlan.lunar1889());
        // HUD overlay: GuiIngame#renderGameOverlay(float) and GuiScreen#drawScreen(int,int,float)
        add(specs, HookPlan.overlay1889(Namespace.OBF));
        add(specs, HookPlan.overlay1889(Namespace.SRG));
        add(specs, HookPlan.overlay1889(Namespace.NAMED));
        add(specs, HookPlan.guiScreenDraw1889(Namespace.OBF));
        add(specs, HookPlan.guiScreenDraw1889(Namespace.SRG));
        add(specs, HookPlan.guiScreenDraw1889(Namespace.NAMED));
        // World render entry points; each mapping namespace has its own runtime owner, name and descriptor.
        add(specs, HookPlan.worldRender1889(Namespace.OBF));
        add(specs, HookPlan.worldRender1889(Namespace.SRG));
        add(specs, HookPlan.worldRender1889(Namespace.NAMED));
        add(specs, HookPlan.xraySides1889(Namespace.OBF));
        add(specs, HookPlan.xraySides1889(Namespace.SRG));
        add(specs, HookPlan.xraySides1889(Namespace.NAMED));
        add(specs, HookPlan.network1889(Namespace.OBF));
        add(specs, HookPlan.network1889(Namespace.SRG));
        add(specs, HookPlan.network1889(Namespace.NAMED));
        // CheatBreaker: fully obfuscated names resolved from the shipped patch jar.
        add(specs, HookPlan.cheatbreaker1889());
        addChat(specs, HookPlan.cheatbreakerChat1889());
        return specs;
    }

    private static void add(Map<String, List<HookSpec>> specs, List<HookPlan.Target> targets) {
        for (HookPlan.Target target : targets) {
            List<HookSpec> list = specs.get(target.owner);
            if (list == null) {
                list = new ArrayList<>();
                specs.put(target.owner, list);
            }
            boolean duplicate = false;
            for (HookSpec h : list) {
                if (h.methodName.equals(target.method) && h.descriptor.equals(target.descriptor)
                        && h.hookName.equals(target.hook)) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) continue;
            if (Hooks.RENDER_BLOCK_CANCEL.equals(target.hook)) {
                list.add(HookSpec.renderBlockCancel(target.owner, target.method, target.descriptor));
            } else if (HookSpec.EXPOSE_SIDE.equals(target.hook)) {
                list.add(HookSpec.exposeSide(target.owner, target.method, target.descriptor));
            } else if (Hooks.PACKET_CANCEL.equals(target.hook)) {
                list.add(HookSpec.packetCancel(target.owner, target.method, target.descriptor));
            } else if (Hooks.CHAT_RECEIVE.equals(target.hook)) {
                list.add(HookSpec.chatReceive(target.owner, target.method, target.descriptor));
            } else if (Hooks.FOCUS_CANCEL.equals(target.hook)) {
                list.add(HookSpec.cancelFocus(target.owner, target.method, Hooks.FOCUS_KEY));
            } else {
                list.add(new HookSpec(target.owner, target.method, target.descriptor, target.point,
                        target.hook, "(Ljava/lang/Object;)V", new int[]{target.argumentSlot}, false));
            }
        }
    }

    private static void addChat(Map<String, List<HookSpec>> specs, List<HookPlan.Target> targets) {
        for (HookPlan.Target target : targets) {
            List<HookSpec> list = specs.get(target.owner);
            if (list == null) {
                list = new ArrayList<>();
                specs.put(target.owner, list);
            }
            list.add(HookSpec.chatSend(target.owner, target.method));
        }
    }

    private static String describe(Map<String, List<HookSpec>> specs) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<HookSpec>> e : specs.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getKey()).append(" [");
            for (int i = 0; i < e.getValue().size(); i++) {
                if (i > 0) sb.append("+");
                sb.append(e.getValue().get(i).methodName).append(e.getValue().get(i).descriptor);
            }
            sb.append("]");
        }
        return sb.toString();
    }
}
