package dev.aac.agent;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AgentCoreTest {

    @Test
    void chatSendSpecHasExpectedEntryContract() {
        HookSpec spec = HookSpec.chatSend("test/ChatFixture", "sendChatMessage");

        assertEquals("test/ChatFixture", spec.owner);
        assertEquals("sendChatMessage", spec.methodName);
        assertEquals("(Ljava/lang/String;)V", spec.descriptor);
        assertEquals(HookSpec.Point.ENTRY, spec.point);
        assertEquals("chatSend", spec.hookName);
        assertEquals("(Ljava/lang/String;)Z", spec.hookDescriptor);
        assertArrayEquals(new int[]{1}, spec.objectArgs);
        assertTrue(spec.returnsBoolean);
        assertTrue(spec.chatSend);
    }

    @Test
    void detectsEnvironmentsFromLoadedClasses() {
        List<String> lunar = Arrays.asList("net.minecraft.client.Minecraft", "com.moonsworth.lunar.client.Something");
        assertEquals(dev.aac.api.Environment.LUNAR, HookPlan.detectEnvironment(lunar));
        List<String> forge = Arrays.asList("net.minecraft.client.Minecraft", "net.minecraftforge.fml.common.Loader", "cpw.mods.fml.common.Mod");
        assertEquals(dev.aac.api.Environment.FORGE, HookPlan.detectEnvironment(forge));
        List<String> vanilla = Arrays.asList("net.minecraft.client.Minecraft", "ave");
        assertEquals(dev.aac.api.Environment.VANILLA, HookPlan.detectEnvironment(vanilla));
        List<String> optifine = Arrays.asList("net.minecraft.client.Minecraft", "optifine.OptiFineClassTransformer", "Config");
        assertEquals(dev.aac.api.Environment.OPTIFINE, HookPlan.detectEnvironment(optifine));
        List<String> cb = Arrays.asList("Start", "net.minecraft.client.main.Main", "IlIIIlIlIllIllIllIIllIlIl");
        assertEquals(dev.aac.api.Environment.CHEATBREAKER, HookPlan.detectEnvironment(cb));
        // Vanilla also has net.minecraft.client.main.Main, but no Start class.
        List<String> vanillaMain = Arrays.asList("net.minecraft.client.main.Main", "ave");
        assertEquals(dev.aac.api.Environment.VANILLA, HookPlan.detectEnvironment(vanillaMain));
    }

    @Test
    void overlayPlanCoversAllNamespaces() {
        List<HookPlan.Target> obf = HookPlan.overlay1889(dev.aac.api.Namespace.OBF);
        assertEquals(1, obf.size());
        assertEquals("avo", obf.get(0).owner);
        assertEquals("a", obf.get(0).method);
        assertEquals("(F)V", obf.get(0).descriptor);
        assertEquals(Hooks.GUI_RENDER, obf.get(0).hook);

        List<HookPlan.Target> srg = HookPlan.overlay1889(dev.aac.api.Namespace.SRG);
        assertEquals("net/minecraft/client/gui/GuiIngame", srg.get(0).owner);
        assertEquals("func_175180_a", srg.get(0).method);

        List<HookPlan.Target> named = HookPlan.overlay1889(dev.aac.api.Namespace.NAMED);
        assertEquals("net/minecraft/client/gui/GuiIngame", named.get(0).owner);
        assertEquals("renderGameOverlay", named.get(0).method);

        assertEquals(1, AacAgent.buildSpecs().get("avo").size());
    }

    @Test
    void cheatbreakerPlanTargetsObfTickAndGameLoop() {
        List<HookPlan.Target> t = HookPlan.cheatbreaker1889();
        assertEquals(2, t.size());
        assertEquals("IlIIIlIlIllIllIllIIllIlIl", t.get(0).owner);
        assertEquals("IlIIlIllIlIIIlIlIlllllIlI", t.get(0).method);
        assertEquals("()V", t.get(0).descriptor);
        assertEquals(Hooks.CLIENT_TICK, t.get(0).hook);
        assertEquals("IlIIlIIIllIIIlIllIIllIIlI", t.get(1).method);
        assertEquals(Hooks.CLIENT_RENDER, t.get(1).hook);
        assertTrue(AacAgent.buildSpecs().containsKey(HookPlan.CB_MC_CLASS));
    }

    @Test
    void vanillaPlanUsesObfNamesAndForgeUsesSrg() {
        List<HookPlan.Target> obf = HookPlan.vanilla1889(dev.aac.api.Namespace.OBF);
        assertEquals(1, obf.size());
        assertEquals("ave", obf.get(0).owner);
        assertEquals("s", obf.get(0).method);
        assertEquals("()V", obf.get(0).descriptor);
        assertEquals(Hooks.CLIENT_TICK, obf.get(0).hook);

        List<HookPlan.Target> srg = HookPlan.vanilla1889(dev.aac.api.Namespace.SRG);
        // Forge 1.8.9 deobfuscates class names (net.minecraft.client.Minecraft) but renames members to SRG.
        assertEquals("net/minecraft/client/Minecraft", srg.get(0).owner);
        assertEquals("func_71407_l", srg.get(0).method);
    }

    @Test
    void chatPlanTargetsObfuscatedVanillaAndSrgForge() {
        List<HookPlan.Target> obf = HookPlan.chat1889(dev.aac.api.Namespace.OBF);
        assertEquals(1, obf.size());
        assertEquals("bew", obf.get(0).owner);
        assertEquals("e", obf.get(0).method);
        assertEquals("(Ljava/lang/String;)V", obf.get(0).descriptor);
        List<HookPlan.Target> srg = HookPlan.chat1889(dev.aac.api.Namespace.SRG);
        assertEquals("net/minecraft/client/entity/EntityPlayerSP", srg.get(0).owner);
        assertEquals("func_71165_d", srg.get(0).method);
        assertTrue(AacAgent.buildSpecs().get("bew").stream().anyMatch(s -> s.chatSend));
    }

    @Test
    void chatEntryCanCancelOrContinueAndRuntimeFailuresAreIgnored() throws Exception {
        byte[] patched = BytecodePatcher.patch(minimalSendChatClass(),
                Collections.singletonList(HookSpec.chatSend("test/ChatFixture", "sendChatMessage")));
        assertNotNull(patched);
        assertTrue(BytecodePatcher.isPatched(patched));
        String byteText = new String(patched, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(byteText.contains("dev/aac/"));

        Object previous = System.getProperties().get(Hooks.CHAT_KEY);
        try {
            Class<?> c = defineChatFixture(patched);
            Object instance = c.getDeclaredConstructor().newInstance();
            java.lang.reflect.Method send = c.getMethod("sendChatMessage", String.class);
            System.getProperties().put(Hooks.CHAT_KEY, (java.util.function.Function<String, Boolean>) m -> true);
            send.invoke(instance, ".toggle sprint");
            assertEquals(0, c.getField("calls").getInt(null));

            System.getProperties().put(Hooks.CHAT_KEY, (java.util.function.Function<String, Boolean>) m -> false);
            send.invoke(instance, "hello");
            assertEquals(1, c.getField("calls").getInt(null));

            System.getProperties().remove(Hooks.CHAT_KEY);
            send.invoke(instance, "plain");
            assertEquals(2, c.getField("calls").getInt(null));

            System.getProperties().put(Hooks.CHAT_KEY, (java.util.function.Function<String, Boolean>) m -> {
                throw new IllegalStateException("runtime unavailable");
            });
            send.invoke(instance, "fallback");
            assertEquals(3, c.getField("calls").getInt(null));
        } finally {
            if (previous == null) System.getProperties().remove(Hooks.CHAT_KEY);
            else System.getProperties().put(Hooks.CHAT_KEY, previous);
        }
    }

    @Test
    void chatHookDoesNotMatchNumericOverload() {
        byte[] numeric = minimalNumericChatClass();
        assertNull(BytecodePatcher.patch(numeric,
                Collections.singletonList(HookSpec.chatSend("test/NumericChat", "sendChatMessage"))));
    }

    @Test
    void directChatHookEntryUsesSameRuntimeDecision() {
        Object previous = System.getProperties().get(Hooks.CHAT_KEY);
        try {
            assertFalse(Hooks.chatSend(".toggle"));
            System.getProperties().put(Hooks.CHAT_KEY, (java.util.function.Function<String, Boolean>) m -> ".".equals(m));
            assertTrue(Hooks.chatSend("."));
            assertFalse(Hooks.chatSend("normal"));
        } finally {
            if (previous == null) System.getProperties().remove(Hooks.CHAT_KEY);
            else System.getProperties().put(Hooks.CHAT_KEY, previous);
        }
    }

    @Test
    void directChatHookFailsOpenForInvalidRuntimeValues() {
        Object previous = System.getProperties().get(Hooks.CHAT_KEY);
        try {
            System.getProperties().put(Hooks.CHAT_KEY, "not a function");
            assertFalse(Hooks.chatSend("message"));

            System.getProperties().put(Hooks.CHAT_KEY, (java.util.function.Function<String, Boolean>) m -> {
                throw new IllegalStateException("runtime unavailable");
            });
            assertFalse(Hooks.chatSend("message"));
        } finally {
            if (previous == null) System.getProperties().remove(Hooks.CHAT_KEY);
            else System.getProperties().put(Hooks.CHAT_KEY, previous);
        }
    }

    @Test
    void worldRenderPlanMapsBlockAndEntityHooksAcrossNamespaces() {
        List<HookPlan.Target> obf = HookPlan.worldRender1889(dev.aac.api.Namespace.OBF);
        assertWorldTargets(obf);
        assertEquals("bgd", obf.get(0).owner);
        assertEquals("a", obf.get(0).method);
        assertEquals("(Lalz;Lcj;Ladq;Lbfd;)Z", obf.get(0).descriptor);
        assertEquals("biu", obf.get(2).owner);
        assertEquals("a", obf.get(2).method);
        assertEquals("(Lpk;DDDFFZ)Z", obf.get(2).descriptor);

        List<HookPlan.Target> srg = HookPlan.worldRender1889(dev.aac.api.Namespace.SRG);
        assertWorldTargets(srg);
        assertEquals("net/minecraft/client/renderer/BlockRendererDispatcher", srg.get(0).owner);
        assertEquals("func_175018_a", srg.get(0).method);
        assertEquals("(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z", srg.get(0).descriptor);
        assertEquals("net/minecraft/client/renderer/entity/RenderManager", srg.get(2).owner);
        assertEquals("func_147939_a", srg.get(2).method);

        List<HookPlan.Target> named = HookPlan.worldRender1889(dev.aac.api.Namespace.NAMED);
        assertWorldTargets(named);
        assertEquals("renderBlock", named.get(0).method);
        assertEquals(srg.get(0).descriptor, named.get(0).descriptor);
        assertEquals("doRenderEntity", named.get(2).method);
        assertEquals("(Lnet/minecraft/entity/Entity;DDDFFZ)Z", named.get(2).descriptor);

        java.util.Map<String, List<HookSpec>> specs = AacAgent.buildSpecs();
        for (List<HookPlan.Target> plan : Arrays.asList(obf, srg, named)) {
            HookPlan.Target block = plan.get(0);
            List<String> names = new ArrayList<>();
            for (HookSpec spec : specs.get(block.owner)) {
                if (block.method.equals(spec.methodName) && block.descriptor.equals(spec.descriptor)) {
                    names.add(spec.hookName);
                }
            }
            assertEquals(Arrays.asList("renderBlock", "renderBlockPos"), names, block.key());
        }
        assertTrue(specs.get("biu").stream().anyMatch(s -> Hooks.RENDER_ENTITY.equals(s.hookName)));
    }

    private static void assertWorldTargets(List<HookPlan.Target> targets) {
        assertEquals(3, targets.size());
        HookPlan.Target state = targets.get(0);
        HookPlan.Target pos = targets.get(1);
        HookPlan.Target entity = targets.get(2);
        assertEquals(state.owner, pos.owner);
        assertEquals(state.method, pos.method);
        assertEquals(state.descriptor, pos.descriptor);
        for (HookPlan.Target target : targets) assertEquals(HookSpec.Point.ENTRY, target.point);
        assertEquals(Hooks.RENDER_BLOCK, state.hook);
        assertEquals(1, state.argumentSlot);
        assertEquals(Hooks.RENDER_BLOCK_POS, pos.hook);
        assertEquals(2, pos.argumentSlot);
        assertEquals(Hooks.RENDER_ENTITY, entity.hook);
        assertEquals(1, entity.argumentSlot);
    }

    @Test
    void patchedBlockEntryDispatchesStateThenPosition() throws Exception {
        List<HookSpec> specs = new ArrayList<>();
        // Adapt the planned hooks to the fixture without loading Minecraft classes.
        for (HookSpec spec : AacAgent.buildSpecs().get("bgd")) {
            specs.add(new HookSpec("test/Fake", "renderBlock", "(Ljava/lang/Object;Ljava/lang/Object;)V",
                    spec.point, spec.hookName, spec.hookDescriptor, spec.objectArgs, spec.returnsBoolean));
        }
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), specs);
        assertNotNull(patched);
        Class<?> fixture = new ClassLoader(null) {
            Class<?> define() {
                return defineClass("test.Fake", patched, 0, patched.length);
            }
        }.define();
        Object instance = fixture.getDeclaredConstructor().newInstance();
        Object state = new Object();
        Object pos = new Object();
        List<String> calls = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        try {
            Hooks.attach((java.util.function.BiConsumer<String, Object>) (name, arg) -> {
                calls.add(name);
                args.add(arg);
            });
            fixture.getMethod("renderBlock", Object.class, Object.class).invoke(instance, state, pos);
            assertEquals(Arrays.asList("renderBlock", "renderBlockPos"), calls);
            assertSame(state, args.get(0));
            assertSame(pos, args.get(1));
        } finally {
            if (previous == null) Hooks.detach();
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    @Test
    void directRenderBlockPosDispatchesThePosition() {
        List<Object> received = new ArrayList<>();
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        try {
            Hooks.attach((java.util.function.BiConsumer<String, Object>) (name, arg) -> {
                received.add(name);
                received.add(arg);
            });
            Object pos = new Object();
            Hooks.renderBlockPos(pos);
            assertEquals(Arrays.asList("renderBlockPos", pos), received);
        } finally {
            if (previous == null) Hooks.detach();
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    @Test
    void patchedWorldEntryDispatchesTheRenderHookName() throws Exception {
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), Collections.singletonList(
                new HookSpec("test/Fake", "tick", "(Ljava/lang/Object;)V", HookSpec.Point.ENTRY,
                        Hooks.RENDER_BLOCK, "(Ljava/lang/Object;)V", new int[]{1}, false)));
        assertNotNull(patched);
        final List<String> calls = new ArrayList<String>();
        final Object[] received = new Object[1];
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        System.getProperties().put(Hooks.RUNTIME_KEY, (java.util.function.BiConsumer<Object, Object>)
                (name, arg) -> { calls.add(name + ":" + arg.getClass().getSimpleName()); received[0] = arg; });
        try {
            ClassLoader loader = new ClassLoader(null) {
                @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
                    if ("test.Fake".equals(name)) return defineClass(name, patched, 0, patched.length);
                    throw new ClassNotFoundException(name);
                }
            };
            Class<?> fakeClass = Class.forName("test.Fake", true, loader);
            Object fake = fakeClass.getDeclaredConstructor().newInstance();
            Object payload = new Object();
            fakeClass.getMethod("tick", Object.class).invoke(fake, payload);
            assertEquals(Collections.singletonList("renderBlock:Object"), calls);
            assertSame(payload, received[0]);
        } finally {
            if (previous == null) System.getProperties().remove(Hooks.RUNTIME_KEY);
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    @Test
    void lunarPlanTargetsOfficialNames() {
        List<HookPlan.Target> t = HookPlan.lunar1889();
        assertFalse(t.isEmpty());
        assertEquals("net/minecraft/client/Minecraft", t.get(0).owner);
        assertEquals("runTick", t.get(0).method);
        assertTrue(t.get(0).descriptor.equals("()V"));
    }

    @Test
    void cbResolverPicksHighestScoringVoidMethod() {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"a", "(I)V", "100"});
        rows.add(new String[]{"b", "()V", "3"});
        rows.add(new String[]{"c", "()V", "9"});
        CbResolver.Candidate c = CbResolver.best(rows);
        assertNotNull(c);
        assertEquals("c", c.name);
        assertNull(CbResolver.best(Collections.<String[]>emptyList()));
    }

    @Test
    void bytecodePatcherInjectsHookAtTickHead() {
        byte[] fake = minimalRunTickClass();
        assertFalse(BytecodePatcher.isPatched(fake));
        List<HookSpec> specs = Collections.singletonList(
                new HookSpec("test/Fake", "tick", "()V", HookSpec.Point.ENTRY, "clientTick", "(Ljava/lang/Object;)V", new int[]{0}, false));
        byte[] patched = BytecodePatcher.patch(fake, specs);
        assertNotNull(patched);
        assertTrue(BytecodePatcher.isPatched(patched));
        assertNull(BytecodePatcher.patch(fake, Collections.singletonList(
                new HookSpec("test/Fake", "other", "()V", HookSpec.Point.ENTRY, "clientTick", "(Ljava/lang/Object;)V", new int[]{0}, false))));
        // Second patch run is a no-op because the class is already patched.
        byte[] second = BytecodePatcher.patch(fake, specs);
        assertNotNull(second);
        assertEquals(countHookRefs(patched), countHookRefs(second));
    }

    @Test
    void patchedClassDispatchesToRuntimeWithoutReferencingAgentClasses() throws Exception {
        byte[] fake = minimalRunTickClass();
        byte[] patched = BytecodePatcher.patch(fake, Collections.singletonList(
                new HookSpec("test/Fake", "tick", "()V", HookSpec.Point.ENTRY, "clientTick", "(Ljava/lang/Object;)V", new int[]{0}, false)));
        assertNotNull(patched);
        // The patched bytes must not mention any AAC class: the host class loader may hide them.
        String text = new String(patched, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(text.contains("dev/aac/agent/Hooks"));
        assertFalse(text.contains("dev/aac/game/GameRuntime"));

        final java.util.List<String> calls = new ArrayList<String>();
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        System.getProperties().put(Hooks.RUNTIME_KEY, (java.util.function.BiConsumer<Object, Object>) (name, arg) -> {
            calls.add(name + ":" + (arg == null ? "null" : arg.getClass().getSimpleName()));
        });
        try {
            // Also verify the patched method kept the class schema (no added methods/fields):
            // retransformClasses only accepts method body edits, so the class must not declare
            // any helper method.
            boolean hasHelper = false;
            for (java.lang.reflect.Method m : Class.forName("test.Fake", false, new ClassLoader(null) {
                @Override
                protected Class<?> findClass(String name) throws ClassNotFoundException {
                    if ("test.Fake".equals(name)) return defineClass(name, patched, 0, patched.length);
                    throw new ClassNotFoundException(name);
                }
            }).getDeclaredMethods()) {
                if (m.getName().contains("dispatch") || m.getName().contains("aac")) hasHelper = true;
            }
            assertFalse(hasHelper);
        } catch (ClassNotFoundException impossible) {
            throw new AssertionError(impossible);
        }
        try {
            ClassLoader loader = new ClassLoader(null) {
                @Override
                protected Class<?> findClass(String name) throws ClassNotFoundException {
                    if ("test.Fake".equals(name)) {
                        Class<?> c = defineClass(name, patched, 0, patched.length);
                        resolveClass(c);
                        return c;
                    }
                    throw new ClassNotFoundException(name);
                }
            };
            Class<?> c = Class.forName("test.Fake", true, loader);
            Object instance = c.getDeclaredConstructor().newInstance();
            c.getMethod("tick").invoke(instance);
            c.getMethod("tick").invoke(instance);
            assertEquals(2, calls.size());
            assertEquals("clientTick:Fake", calls.get(0));
        } finally {
            if (previous == null) System.getProperties().remove(Hooks.RUNTIME_KEY);
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    private static int countHookRefs(byte[] bytes) {
        String s = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
        int n = 0, i = 0;
        String needle = BytecodePatcher.RUNTIME_KEY;
        while ((i = s.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }

    /** Builds test.Fake with tick overloads and a two-argument renderBlock method. */
    private static byte[] minimalRunTickClass() {
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(org.objectweb.asm.Opcodes.V1_8, org.objectweb.asm.Opcodes.ACC_PUBLIC, "test/Fake", null, "java/lang/Object", null);
        org.objectweb.asm.MethodVisitor ctor = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        ctor.visitMaxs(1, 1);
        ctor.visitEnd();
        org.objectweb.asm.MethodVisitor mv = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "tick", "()V", null, null);
        mv.visitCode();
        mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        mv.visitMaxs(0, 1);
        mv.visitEnd();
        org.objectweb.asm.MethodVisitor withObject = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC,
                "tick", "(Ljava/lang/Object;)V", null, null);
        withObject.visitCode();
        withObject.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        withObject.visitMaxs(0, 2);
        withObject.visitEnd();
        org.objectweb.asm.MethodVisitor block = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC,
                "renderBlock", "(Ljava/lang/Object;Ljava/lang/Object;)V", null, null);
        block.visitCode();
        block.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        block.visitMaxs(0, 3);
        block.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static byte[] minimalSendChatClass() {
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(org.objectweb.asm.Opcodes.V1_8, org.objectweb.asm.Opcodes.ACC_PUBLIC, "test/ChatFixture", null, "java/lang/Object", null);
        cw.visitField(org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_STATIC, "calls", "I", null, null).visitEnd();
        org.objectweb.asm.MethodVisitor ctor = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        ctor.visitMaxs(1, 1);
        ctor.visitEnd();
        org.objectweb.asm.MethodVisitor mv = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "sendChatMessage", "(Ljava/lang/String;)V", null, null);
        mv.visitCode();
        mv.visitFieldInsn(org.objectweb.asm.Opcodes.GETSTATIC, "test/ChatFixture", "calls", "I");
        mv.visitInsn(org.objectweb.asm.Opcodes.ICONST_1);
        mv.visitInsn(org.objectweb.asm.Opcodes.IADD);
        mv.visitFieldInsn(org.objectweb.asm.Opcodes.PUTSTATIC, "test/ChatFixture", "calls", "I");
        mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        mv.visitMaxs(2, 2);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static byte[] minimalNumericChatClass() {
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(org.objectweb.asm.Opcodes.V1_8, org.objectweb.asm.Opcodes.ACC_PUBLIC, "test/NumericChat", null, "java/lang/Object", null);
        org.objectweb.asm.MethodVisitor mv = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "sendChatMessage", "(I)V", null, null);
        mv.visitCode();
        mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        mv.visitMaxs(0, 2);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static Class<?> defineChatFixture(byte[] bytes) throws Exception {
        ClassLoader loader = new ClassLoader(null) {
            @Override
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                if ("test.ChatFixture".equals(name)) return defineClass(name, bytes, 0, bytes.length);
                throw new ClassNotFoundException(name);
            }
        };
        return Class.forName("test.ChatFixture", true, loader);
    }
}
