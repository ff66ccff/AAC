package dev.aac.agent;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AgentCoreTest {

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

    /** Builds a tiny class {@code test.Fake { public void tick() {} }} without ASM's ClassWriter. */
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
        cw.visitEnd();
        return cw.toByteArray();
    }
}
