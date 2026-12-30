package dev.aac.agent;

import dev.aac.api.Namespace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class AgentCoreTest {
    private static final String BLOCK_DESC = "(Ljava/lang/Object;Ljava/lang/Object;)Z";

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
        assertEquals(Hooks.CHAT_KEY, spec.cancelFunctionKey);
    }

    @Test
    void chatReceiveSpecHasExpectedEntryContract() {
        HookSpec spec = HookSpec.chatReceive("test/ChatFixture", "handleChat", "(Ljava/lang/Object;)V");

        assertEquals(HookSpec.Point.ENTRY, spec.point);
        assertEquals(Hooks.CHAT_RECEIVE, spec.hookName);
        assertEquals("(Ljava/lang/Object;)Z", spec.hookDescriptor);
        assertArrayEquals(new int[]{1}, spec.objectArgs);
        assertTrue(spec.returnsBoolean);
        assertFalse(spec.chatSend);
        assertEquals(Hooks.CHAT_RECEIVE_KEY, spec.cancelFunctionKey);
        assertNull(spec.notificationKey);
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
        List<String> cbNew = Arrays.asList("net.minecraft.client.main.Main", "IllllIIIIIlIllllIIIlIlIll");
        assertEquals(dev.aac.api.Environment.CHEATBREAKER, HookPlan.detectEnvironment(cbNew));
        // Vanilla also has net.minecraft.client.main.Main, but no Start class.
        List<String> vanillaMain = Arrays.asList("net.minecraft.client.main.Main", "ave");
        assertEquals(dev.aac.api.Environment.VANILLA, HookPlan.detectEnvironment(vanillaMain));
    }

    @Test
    void environmentDetectionUsesClientPriorityAndHandlesEmptyInput() {
        assertEquals(dev.aac.api.Environment.LUNAR, HookPlan.detectEnvironment(Arrays.asList(
                "optifine.OptiFineClassTransformer", "net.minecraftforge.Loader",
                "com.cheatbreaker.Client", "com.moonsworth.lunar.Client")));
        assertEquals(dev.aac.api.Environment.CHEATBREAKER, HookPlan.detectEnvironment(Arrays.asList(
                "optifine.OptiFineClassTransformer", "net.minecraftforge.Loader", "Start")));
        assertEquals(dev.aac.api.Environment.FORGE, HookPlan.detectEnvironment(Arrays.asList(
                "optifine.OptiFineClassTransformer", "net.minecraftforge.Loader")));
        assertEquals(dev.aac.api.Environment.VANILLA, HookPlan.detectEnvironment(Collections.emptyList()));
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
        assertTrue(t.size() >= 4);
        // 2026.11.0
        assertEquals("IlIIIlIlIllIllIllIIllIlIl", t.get(0).owner);
        assertEquals("IlIIlIllIlIIIlIlIlllllIlI", t.get(0).method);
        assertEquals("()V", t.get(0).descriptor);
        assertEquals(Hooks.CLIENT_TICK, t.get(0).hook);
        assertEquals("IlIIIlIllIlIlIlIlIIIIIIll", t.get(1).method);
        assertEquals(Hooks.CLIENT_RENDER, t.get(1).hook);
        // 2026.12.3 (all names re-randomized)
        assertEquals("IllllIIIIIlIllllIIIlIlIll", t.get(2).owner);
        assertEquals("IlIlIlIlIIllIllIlIlllIIll", t.get(2).method);
        assertEquals(Hooks.CLIENT_TICK, t.get(2).hook);
        assertEquals("IllllIllIIlIIlIIlllIIIIIl", t.get(3).method);
        assertEquals(Hooks.CLIENT_RENDER, t.get(3).hook);
        assertTrue(AacAgent.buildSpecs().containsKey(HookPlan.CB_MC_CLASS));
        assertTrue(AacAgent.buildSpecs().containsKey(HookPlan.CB_MC_CLASS_2026_12_3));
        assertTrue(t.stream().anyMatch(x -> Hooks.PACKET_SEND.equals(x.hook)));
        assertTrue(t.stream().anyMatch(x -> Hooks.PACKET_CANCEL.equals(x.hook)));
        assertTrue(t.stream().anyMatch(x -> Hooks.PACKET_RECEIVE.equals(x.hook)));
        assertTrue(t.stream().anyMatch(x -> Hooks.CHAT_RECEIVE.equals(x.hook)));
        assertTrue(t.stream().anyMatch(x -> Hooks.RENDER_BLOCK.equals(x.hook)));
        assertTrue(t.stream().anyMatch(x -> Hooks.MOUSE_OVER_RETURN.equals(x.hook)
                && "IlIIllIIIIlIlIllIlIIlIlll".equals(x.method)));
        assertTrue(t.stream().anyMatch(x -> Hooks.MOUSE_OVER_RETURN.equals(x.hook)
                && "IllllIllIIIlIlIIllllIIllI".equals(x.method)));
        assertTrue(t.stream().anyMatch(x -> Hooks.MOVE_INPUT_RETURN.equals(x.hook)
                && "IlIIllllIIIIIlIIIIllIIIll".equals(x.method)));
        assertTrue(t.stream().anyMatch(x -> Hooks.MOVE_INPUT_RETURN.equals(x.hook)
                && "IlIlllIlIllIIIIlIlllIIIII".equals(x.method)));
        assertTrue(t.stream().anyMatch(x -> Hooks.RENDER_BLOCK_CANCEL.equals(x.hook)));
        assertTrue(t.stream().anyMatch(x -> Hooks.RENDER_ENTITY.equals(x.hook)));
        assertTrue(t.stream().anyMatch(x -> Hooks.RENDER_ENTITY_RETURN.equals(x.hook)));
        assertTrue(t.stream().anyMatch(x -> Hooks.WORLD_RENDER.equals(x.hook)));
    }

    @Test
    void worldRenderPlanIncludesEntityRendererPassForAllNamespaces() {
        List<HookPlan.Target> named = HookPlan.worldRender1889(dev.aac.api.Namespace.NAMED);
        HookPlan.Target pass = null;
        for (HookPlan.Target t : named) {
            if (Hooks.WORLD_RENDER.equals(t.hook)) pass = t;
        }
        assertNotNull(pass);
        assertEquals("net/minecraft/client/renderer/EntityRenderer", pass.owner);
        assertEquals("renderWorldPass", pass.method);
        assertEquals("(IFJ)V", pass.descriptor);
        assertEquals(0, pass.argumentSlot);
        List<HookPlan.Target> obf = HookPlan.worldRender1889(dev.aac.api.Namespace.OBF);
        HookPlan.Target obfPass = null;
        for (HookPlan.Target t : obf) {
            if (Hooks.WORLD_RENDER.equals(t.hook)) obfPass = t;
        }
        assertNotNull(obfPass);
        assertEquals("bfk", obfPass.owner);
        assertEquals("a", obfPass.method);
        assertEquals("(IFJ)V", obfPass.descriptor);
    }

    @Test
    void vanillaPlanUsesObfNamesAndForgeUsesSrg() {
        List<HookPlan.Target> obf = HookPlan.vanilla1889(dev.aac.api.Namespace.OBF);
        assertEquals(4, obf.size());
        HookPlan.Target obfTick = null;
        HookPlan.Target obfFocus = null;
        HookPlan.Target obfMouse = null;
        HookPlan.Target obfMove = null;
        for (HookPlan.Target t : obf) {
            if (Hooks.CLIENT_TICK.equals(t.hook)) obfTick = t;
            if (Hooks.FOCUS_CANCEL.equals(t.hook)) obfFocus = t;
            if (Hooks.MOUSE_OVER_RETURN.equals(t.hook)) obfMouse = t;
            if (Hooks.MOVE_INPUT_RETURN.equals(t.hook)) obfMove = t;
        }
        assertNotNull(obfMove);
        assertEquals("bev", obfMove.owner);
        assertEquals("a", obfMove.method);
        assertEquals("()V", obfMove.descriptor);
        assertEquals(HookSpec.Point.BEFORE_RETURN, obfMove.point);
        assertNotNull(obfMouse);
        assertEquals("bfk", obfMouse.owner);
        assertEquals("a", obfMouse.method);
        assertEquals("(F)V", obfMouse.descriptor);
        assertEquals(HookSpec.Point.BEFORE_RETURN, obfMouse.point);
        assertNotNull(obfTick);
        assertEquals("ave", obfTick.owner);
        assertEquals("s", obfTick.method);
        assertEquals("()V", obfTick.descriptor);
        assertNotNull(obfFocus);
        assertEquals("ave", obfFocus.owner);
        assertEquals("n", obfFocus.method);
        assertEquals("()V", obfFocus.descriptor);

        List<HookPlan.Target> srg = HookPlan.vanilla1889(dev.aac.api.Namespace.SRG);
        // Forge 1.8.9 deobfuscates class names (net.minecraft.client.Minecraft) but renames members to SRG.
        HookPlan.Target srgTick = null;
        HookPlan.Target srgFocus = null;
        HookPlan.Target srgMouse = null;
        HookPlan.Target srgMove = null;
        for (HookPlan.Target t : srg) {
            if (Hooks.CLIENT_TICK.equals(t.hook)) srgTick = t;
            if (Hooks.FOCUS_CANCEL.equals(t.hook)) srgFocus = t;
            if (Hooks.MOUSE_OVER_RETURN.equals(t.hook)) srgMouse = t;
            if (Hooks.MOVE_INPUT_RETURN.equals(t.hook)) srgMove = t;
        }
        assertNotNull(srgMove);
        assertEquals("net/minecraft/util/MovementInputFromOptions", srgMove.owner);
        assertEquals("func_78898_a", srgMove.method);
        assertEquals("()V", srgMove.descriptor);
        assertNotNull(srgMouse);
        assertEquals("net/minecraft/client/renderer/EntityRenderer", srgMouse.owner);
        assertEquals("func_78473_a", srgMouse.method);
        assertEquals("(F)V", srgMouse.descriptor);
        assertNotNull(srgTick);
        assertEquals("net/minecraft/client/Minecraft", srgTick.owner);
        assertEquals("func_71407_l", srgTick.method);
        assertNotNull(srgFocus);
        assertEquals("net/minecraft/client/Minecraft", srgFocus.owner);
        assertEquals("func_71381_h", srgFocus.method);

        List<HookPlan.Target> lunar = HookPlan.lunar1889();
        HookPlan.Target lunarTick = null;
        HookPlan.Target lunarFocusTarget = null;
        boolean lunarFocus = false;
        boolean lunarMouse = false;
        boolean lunarMove = false;
        for (HookPlan.Target t : lunar) {
            if (Hooks.CLIENT_TICK.equals(t.hook)) lunarTick = t;
            if (Hooks.FOCUS_CANCEL.equals(t.hook)) {
                lunarFocus = true;
                lunarFocusTarget = t;
                assertEquals("net/minecraft/client/Minecraft", t.owner);
                assertEquals("setIngameFocus", t.method);
            }
            if (Hooks.MOUSE_OVER_RETURN.equals(t.hook)) {
                lunarMouse = true;
                assertEquals("net/minecraft/client/renderer/EntityRenderer", t.owner);
                assertEquals("getMouseOver", t.method);
                assertEquals("(F)V", t.descriptor);
            }
            if (Hooks.MOVE_INPUT_RETURN.equals(t.hook)) {
                lunarMove = true;
                assertEquals("net/minecraft/util/MovementInputFromOptions", t.owner);
                assertEquals("updatePlayerMoveState", t.method);
                assertEquals("()V", t.descriptor);
            }
        }
        assertTrue(lunarFocus);
        assertTrue(lunarMouse);
        assertTrue(lunarMove);
        assertNotNull(lunarTick);
        assertEquals("net/minecraft/client/Minecraft", lunarTick.owner);
        assertEquals("runTick", lunarTick.method);
        assertEquals("()V", lunarTick.descriptor);
        assertNotNull(lunarFocusTarget);
        assertEquals("()V", lunarFocusTarget.descriptor);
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
        java.util.Map<String, List<HookSpec>> specs = AacAgent.buildSpecs();
        assertTrue(specs.get("bew").stream().anyMatch(s -> s.chatSend));
        assertTrue(specs.get("net/minecraft/client/entity/EntityPlayerSP").stream().anyMatch(s -> s.chatSend));
    }

    @Test
    void cheatbreakerChatPlanTargetsObfuscatedChatSendEntry() {
        List<HookPlan.Target> targets = HookPlan.cheatbreakerChat1889();

        assertEquals(2, targets.size());
        HookPlan.Target target = targets.get(0);
        assertEquals("IlllIIIIlllIIIllllIIlIllI", target.owner);
        assertEquals("IllIIIIllIIlIIIllIIllIlll", target.method);
        assertEquals("(Ljava/lang/String;)V", target.descriptor);
        assertEquals(HookSpec.Point.ENTRY, target.point);
        assertEquals("chatSend", target.hook);
        HookPlan.Target current = targets.get(1);
        assertEquals("IllllIllllIlIllIIIIlIlIIl", current.owner);
        assertEquals("IllllIllIIIlIlIIllllIIllI", current.method);
        assertEquals("(Ljava/lang/String;)V", current.descriptor);
        assertEquals(HookSpec.Point.ENTRY, current.point);
        assertEquals("chatSend", current.hook);
    }

    @Test
    void buildSpecsIncludesCheatbreakerChatSendSpec() {
        List<HookSpec> specs = AacAgent.buildSpecs().get("IlllIIIIlllIIIllllIIlIllI");

        assertNotNull(specs);
        HookSpec spec = specs.stream()
                .filter(s -> "IllIIIIllIIlIIIllIIllIlll".equals(s.methodName))
                .findFirst()
                .orElse(null);
        assertNotNull(spec);
        assertTrue(spec.chatSend);
        assertArrayEquals(new int[]{1}, spec.objectArgs);
    }

    @Test
    void networkPlanRegistersExactPacketEntriesAcrossNamespaces() {
        String manager = "net/minecraft/network/NetworkManager";
        String handler = "net/minecraft/client/network/NetHandlerPlayClient";
        String packet = "(Lnet/minecraft/network/Packet;)V";
        String chat = "(Lnet/minecraft/network/play/server/S02PacketChat;)V";
        List<HookPlan.Target> obf = HookPlan.network1889(Namespace.OBF);
        List<HookPlan.Target> srg = HookPlan.network1889(Namespace.SRG);
        List<HookPlan.Target> named = HookPlan.network1889(Namespace.NAMED);
        assertTrue(HookPlan.network1889(Namespace.CB).isEmpty());
        assertPacketTarget(obf, "ek", "a", "(Lff;)V", "packetSend");
        assertPacketTarget(obf, "bcy", "a", "(Lfy;)V", "packetReceive");
        assertPacketTarget(srg, manager, "func_179290_a", packet, "packetSend");
        assertPacketTarget(srg, handler, "func_147251_a", chat, "packetReceive");
        assertPacketTarget(named, manager, "sendPacket", packet, "packetSend");
        assertPacketTarget(named, handler, "handleChat", chat, "packetReceive");
    }

    private static void assertPacketTarget(List<HookPlan.Target> plan, String owner, String method,
                                           String descriptor, String hook) {
        assertEquals(4, plan.size());
        assertTrue(plan.stream().anyMatch(t -> owner.equals(t.owner) && method.equals(t.method)
                && descriptor.equals(t.descriptor) && hook.equals(t.hook)
                && t.point == HookSpec.Point.ENTRY && t.argumentSlot == 1), hook);
        List<HookSpec> specs = AacAgent.buildSpecs().get(owner);
        assertNotNull(specs, owner);
        assertEquals(1, specs.stream().filter(s -> method.equals(s.methodName) && descriptor.equals(s.descriptor)
                && hook.equals(s.hookName) && s.point == HookSpec.Point.ENTRY && !s.returnsBoolean
                && s.cancelFunctionKey == null && ("aac." + hook).equals(s.notificationKey)
                && Arrays.equals(new int[]{1}, s.objectArgs)).count(), hook);
        if (Hooks.PACKET_SEND.equals(hook)) {
            assertEquals("packetSend", plan.get(0).hook);
            assertEquals("packetCancel", plan.get(1).hook);
            assertEquals(plan.get(0).key(), plan.get(1).key());
            assertEquals(1, plan.get(1).argumentSlot);
            List<String> order = new ArrayList<>();
            for (HookSpec s : specs) {
                if (!method.equals(s.methodName) || !descriptor.equals(s.descriptor)) continue;
                order.add(s.hookName);
                if (!Hooks.PACKET_CANCEL.equals(s.hookName)) continue;
                assertEquals(HookSpec.Point.ENTRY, s.point);
                assertArrayEquals(new int[]{1}, s.objectArgs);
                assertTrue(s.returnsBoolean);
                assertFalse(s.chatSend);
                assertEquals("(Ljava/lang/Object;)Z", s.hookDescriptor);
                assertEquals("aac.packetCancel", s.cancelFunctionKey);
                assertNull(s.notificationKey);
            }
            assertEquals(Arrays.asList("packetSend", "packetCancel"), order);
        } else {
            assertEquals("packetReceive", plan.get(2).hook);
            assertEquals("chatReceive", plan.get(3).hook);
            assertEquals(plan.get(2).key(), plan.get(3).key());
            List<String> order = new ArrayList<>();
            for (HookSpec s : specs) {
                if (!method.equals(s.methodName) || !descriptor.equals(s.descriptor)) continue;
                order.add(s.hookName);
                if (!Hooks.CHAT_RECEIVE.equals(s.hookName)) continue;
                assertEquals(HookSpec.Point.ENTRY, s.point);
                assertArrayEquals(new int[]{1}, s.objectArgs);
                assertTrue(s.returnsBoolean);
                assertFalse(s.chatSend);
                assertEquals("(Ljava/lang/Object;)Z", s.hookDescriptor);
                assertEquals(Hooks.CHAT_RECEIVE_KEY, s.cancelFunctionKey);
                assertNull(s.notificationKey);
            }
            assertEquals(Arrays.asList("packetReceive", "chatReceive"), order);
        }
    }

    @ParameterizedTest
    @CsvSource({"packetSend,aac.packetSend", "packetReceive,aac.packetReceive"})
    void packetEntryUsesItsOwnOptionalConsumer(String hook, String key) throws Exception {
        HookSpec spec = HookSpec.env("test/Fake", "render", "(Ljava/lang/Object;)V", hook, 1);
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), Collections.singletonList(spec));
        assertNotNull(patched);
        assertNull(BytecodePatcher.patch(patched, Collections.singletonList(spec)));
        String constants = new String(patched, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(constants.contains(key));
        assertFalse(constants.contains("dev/aac"));
        assertFalse(constants.contains("aac.runtime"));

        Class<?> fixture = defineFake(patched);
        Object instance = fixture.getDeclaredConstructor().newInstance();
        Method method = fixture.getMethod("render", Object.class);
        List<Object> events = new ArrayList<>();
        Runnable packet = () -> events.add("body");
        Object previous = System.getProperties().remove(key);
        try {
            method.invoke(instance, packet);
            System.getProperties().put(key, "wrong type");
            method.invoke(instance, packet);
            System.getProperties().put(key, (BiConsumer<String, Object>) (name, arg) -> {
                throw new IllegalStateException("listener unavailable");
            });
            method.invoke(instance, packet);
            assertEquals(Arrays.asList("body", "body", "body"), events);

            RuntimeException failure = new IllegalStateException("original method failed");
            Runnable failingPacket = () -> { throw failure; };
            InvocationTargetException thrown = assertThrows(InvocationTargetException.class,
                    () -> method.invoke(instance, failingPacket));
            assertSame(failure, thrown.getCause());

            events.clear();
            System.getProperties().put(key, (BiConsumer<String, Object>) (name, arg) -> {
                events.add(name);
                events.add(arg);
            });
            method.invoke(instance, packet);
            assertEquals(Arrays.asList(hook, packet, "body"), events);
            assertSame(packet, events.get(1));

            events.clear();
            if ("packetSend".equals(hook)) Hooks.packetSend(packet);
            else Hooks.packetReceive(packet);
            assertEquals(Arrays.asList(hook, packet), events);
        } finally {
            if (previous == null) System.getProperties().remove(key);
            else System.getProperties().put(key, previous);
        }
    }

    @Test
    void packetDecisionRunsAfterNotificationAndOnlyTrueSkipsVoidBody() throws Exception {
        String desc = "(Ljava/lang/Object;)V";
        HookSpec cancel = HookSpec.packetCancel("test/Fake", "render", desc);
        byte[] isolated = BytecodePatcher.patch(minimalRunTickClass(), Collections.singletonList(cancel));
        assertTrue(BytecodePatcher.isPatched(isolated));
        assertThrows(IllegalArgumentException.class, () -> HookSpec.packetCancel("test/Fake", "render", BLOCK_DESC));
        HookSpec notify = HookSpec.env("test/Fake", "render", desc, Hooks.PACKET_SEND, 1);
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), Arrays.asList(notify, cancel));
        String constants = new String(patched, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(constants.contains("aac.packetCancel"));
        assertFalse(constants.contains("dev/aac"));
        assertFalse(constants.contains("aac.runtime"));
        Class<?> fixture = defineFake(patched);
        Object instance = fixture.getDeclaredConstructor().newInstance();
        Method send = fixture.getMethod("render", Object.class);
        List<Object> events = new ArrayList<>();
        Runnable packet = () -> events.add("body");
        Object oldSend = System.getProperties().get(Hooks.PACKET_SEND_KEY);
        Object oldCancel = System.getProperties().get(Hooks.PACKET_CANCEL_KEY);
        try {
            setHookProperty(Hooks.PACKET_SEND_KEY, (BiConsumer<String, Object>) (name, arg) -> events.add(name));
            setHookProperty(Hooks.PACKET_CANCEL_KEY, (Function<Object, Boolean>) arg -> {
                events.add(arg);
                return arg == packet;
            });
            send.invoke(instance, packet);
            assertEquals(Arrays.asList("packetSend", packet), events);
            assertTrue(Hooks.packetCancel(packet));

            Object[] fallbacks = {null, "wrong type", (Function<Object, Boolean>) arg -> false,
                    (Function<Object, Boolean>) arg -> null, (Function<Object, String>) arg -> "true",
                    (Function<Object, Boolean>) arg -> { throw new AssertionError("decision failed"); }};
            for (Object value : fallbacks) {
                events.clear();
                setHookProperty(Hooks.PACKET_CANCEL_KEY, value);
                assertFalse(Hooks.packetCancel(packet));
                send.invoke(instance, packet);
                assertEquals(Arrays.asList("packetSend", "body"), events);
            }
            RuntimeException failure = new IllegalStateException("send failed");
            Runnable broken = () -> { throw failure; };
            assertSame(failure, assertThrows(InvocationTargetException.class,
                    () -> send.invoke(instance, broken)).getCause());
        } finally {
            setHookProperty(Hooks.PACKET_SEND_KEY, oldSend);
            setHookProperty(Hooks.PACKET_CANCEL_KEY, oldCancel);
        }
    }

    @Test
    void chatReceiveDecisionCancelsOnlyOnBooleanTrueAndFailsOpen() throws Exception {
        HookSpec cancel = HookSpec.chatReceive("test/Fake", "render", "(Ljava/lang/Object;)V");
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), Collections.singletonList(cancel));
        assertNotNull(patched);
        assertFalse(new String(patched, java.nio.charset.StandardCharsets.ISO_8859_1)
                .contains("aac.chatReceive"));

        Class<?> fixture = defineFake(patched);
        Object instance = fixture.getDeclaredConstructor().newInstance();
        Method render = fixture.getMethod("render", Object.class);
        List<String> bodyCalls = new ArrayList<>();
        Runnable packet = () -> bodyCalls.add("body");
        Object previous = System.getProperties().get(Hooks.CHAT_RECEIVE_KEY);
        try {
            System.getProperties().remove(Hooks.CHAT_RECEIVE_KEY);
            render.invoke(instance, packet);
            assertEquals(Arrays.asList("body"), bodyCalls);

            System.getProperties().put(Hooks.CHAT_RECEIVE_KEY,
                    (Function<Object, Boolean>) value -> Boolean.FALSE);
            render.invoke(instance, packet);
            assertEquals(Arrays.asList("body", "body"), bodyCalls);

            System.getProperties().put(Hooks.CHAT_RECEIVE_KEY,
                    (Function<Object, Boolean>) value -> null);
            render.invoke(instance, packet);
            assertEquals(Arrays.asList("body", "body", "body"), bodyCalls);

            System.getProperties().put(Hooks.CHAT_RECEIVE_KEY,
                    (Function<Object, Boolean>) value -> { throw new AssertionError("filter unavailable"); });
            render.invoke(instance, packet);
            assertEquals(Arrays.asList("body", "body", "body", "body"), bodyCalls);

            System.getProperties().put(Hooks.CHAT_RECEIVE_KEY,
                    (Function<Object, Boolean>) value -> Boolean.TRUE);
            render.invoke(instance, packet);
            assertEquals(Arrays.asList("body", "body", "body", "body"), bodyCalls);
        } finally {
            if (previous == null) System.getProperties().remove(Hooks.CHAT_RECEIVE_KEY);
            else System.getProperties().put(Hooks.CHAT_RECEIVE_KEY, previous);
        }
    }

    private static void setHookProperty(String key, Object value) {
        if (value == null) System.getProperties().remove(key);
        else System.getProperties().put(key, value);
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
        assertEquals("biu", obf.get(3).owner);
        assertEquals("a", obf.get(3).method);
        assertEquals("(Lpk;DDDFFZ)Z", obf.get(3).descriptor);

        List<HookPlan.Target> srg = HookPlan.worldRender1889(dev.aac.api.Namespace.SRG);
        assertWorldTargets(srg);
        assertEquals("net/minecraft/client/renderer/BlockRendererDispatcher", srg.get(0).owner);
        assertEquals("func_175018_a", srg.get(0).method);
        assertEquals("(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockPos;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/WorldRenderer;)Z", srg.get(0).descriptor);
        assertEquals("net/minecraft/client/renderer/entity/RenderManager", srg.get(3).owner);
        assertEquals("func_147939_a", srg.get(3).method);

        List<HookPlan.Target> named = HookPlan.worldRender1889(dev.aac.api.Namespace.NAMED);
        assertWorldTargets(named);
        assertEquals("renderBlock", named.get(0).method);
        assertEquals(srg.get(0).descriptor, named.get(0).descriptor);
        assertEquals("doRenderEntity", named.get(3).method);
        assertEquals("(Lnet/minecraft/entity/Entity;DDDFFZ)Z", named.get(3).descriptor);
        assertEquals(srg.get(3).owner, named.get(3).owner);
        assertEquals(srg.get(3).descriptor, named.get(3).descriptor);

        java.util.Map<String, List<HookSpec>> specs = AacAgent.buildSpecs();
        for (List<HookPlan.Target> plan : Arrays.asList(obf, srg, named)) {
            HookPlan.Target block = plan.get(0);
            List<String> names = new ArrayList<>();
            for (HookSpec spec : specs.get(block.owner)) {
                if (block.method.equals(spec.methodName) && block.descriptor.equals(spec.descriptor)) {
                    names.add(spec.hookName);
                    if ("renderBlockCancel".equals(spec.hookName)) {
                        assertEquals(HookSpec.Point.ENTRY, spec.point);
                        assertArrayEquals(new int[]{1}, spec.objectArgs);
                        assertEquals("(Ljava/lang/Object;)Z", spec.hookDescriptor);
                        assertTrue(spec.returnsBoolean);
                        assertFalse(spec.chatSend);
                        assertEquals("aac.blockCancel", spec.cancelFunctionKey);
                    } else {
                        assertNull(spec.cancelFunctionKey);
                    }
                }
            }
            assertEquals(Arrays.asList("renderBlock", "renderBlockPos", "renderBlockCancel"), names, block.key());

            HookPlan.Target entity = plan.get(3);
            names.clear();
            for (HookSpec spec : specs.get(entity.owner)) {
                if (entity.method.equals(spec.methodName) && entity.descriptor.equals(spec.descriptor)) {
                    names.add(spec.hookName);
                    assertEquals(Hooks.RENDER_ENTITY.equals(spec.hookName)
                            ? HookSpec.Point.ENTRY : HookSpec.Point.BEFORE_RETURN, spec.point);
                    assertArrayEquals(new int[]{1}, spec.objectArgs);
                    assertEquals("(Ljava/lang/Object;)V", spec.hookDescriptor);
                    assertNull(spec.cancelFunctionKey);
                }
            }
            assertEquals(Arrays.asList("renderEntity", "renderEntityReturn"), names, entity.key());
        }
    }

    private static void assertWorldTargets(List<HookPlan.Target> targets) {
        assertEquals(6, targets.size());
        HookPlan.Target state = targets.get(0);
        HookPlan.Target pos = targets.get(1);
        HookPlan.Target cancel = targets.get(2);
        HookPlan.Target entity = targets.get(3);
        HookPlan.Target entityReturn = targets.get(4);
        assertEquals(state.owner, pos.owner);
        assertEquals(state.method, pos.method);
        assertEquals(state.descriptor, pos.descriptor);
        assertEquals(HookSpec.Point.ENTRY, state.point);
        assertEquals(HookSpec.Point.ENTRY, pos.point);
        assertEquals(Hooks.RENDER_BLOCK, state.hook);
        assertEquals(1, state.argumentSlot);
        assertEquals(Hooks.RENDER_BLOCK_POS, pos.hook);
        assertEquals(2, pos.argumentSlot);
        assertEquals(state.key(), cancel.key());
        assertEquals(Hooks.RENDER_BLOCK_CANCEL, cancel.hook);
        assertEquals(1, cancel.argumentSlot);
        assertEquals(Hooks.RENDER_ENTITY, entity.hook);
        assertEquals(HookSpec.Point.ENTRY, entity.point);
        assertEquals(1, entity.argumentSlot);
        assertEquals(entity.owner, entityReturn.owner);
        assertEquals(entity.method, entityReturn.method);
        assertEquals(entity.descriptor, entityReturn.descriptor);
        assertEquals(Hooks.RENDER_ENTITY_RETURN, entityReturn.hook);
        assertEquals(HookSpec.Point.BEFORE_RETURN, entityReturn.point);
        assertEquals(1, entityReturn.argumentSlot);
    }

    private static Class<?> defineFake(byte[] patched) {
        return new ClassLoader(null) {
            Class<?> define() {
                return defineClass("test.Fake", patched, 0, patched.length);
            }
        }.define();
    }

    @Test
    void patchedEntityHooksSurroundTheOriginalBody() throws Exception {
        String desc = "(Ljava/lang/Object;)V";
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), Arrays.asList(
                HookSpec.env("test/Fake", "render", desc, Hooks.RENDER_ENTITY, 1),
                HookSpec.ret("test/Fake", "render", desc, Hooks.RENDER_ENTITY_RETURN, 1)));
        assertNotNull(patched);
        Class<?> fixture = defineFake(patched);
        Object instance = fixture.getDeclaredConstructor().newInstance();
        List<String> calls = new ArrayList<>();
        Runnable entity = () -> calls.add("body");
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        try {
            Hooks.attach((BiConsumer<String, Object>) (name, arg) -> {
                assertSame(entity, arg);
                calls.add(name);
            });
            fixture.getMethod("render", Object.class).invoke(instance, entity);
            assertEquals(Arrays.asList("renderEntity", "body", "renderEntityReturn"), calls);

            calls.clear();
            Hooks.renderEntity(entity);
            Hooks.renderEntityReturn(entity);
            assertEquals(Arrays.asList("renderEntity", "renderEntityReturn"), calls);
        } finally {
            if (previous == null) Hooks.detach();
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    @Test
    void beforeReturnHookRestoresStrippedArgumentLocalsInFullFrame() throws Exception {
        byte[] fixture = strippedReturnFrameClass();
        String desc = "(Ljava/lang/Object;)Z";
        byte[] patched = BytecodePatcher.patch(fixture, Collections.singletonList(
                HookSpec.ret("test/Stripped", "check", desc, Hooks.RENDER_ENTITY_RETURN, 1)));
        assertNotNull(patched);
        Class<?> cls = new ClassLoader(null) {
            Class<?> define() {
                return defineClass("test.Stripped", patched, 0, patched.length);
            }
        }.define();
        Object instance = cls.getDeclaredConstructor().newInstance();
        Method check = cls.getMethod("check", Object.class);
        Object argument = new Object();
        List<Object> seen = new ArrayList<Object>();
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        try {
            Hooks.attach((BiConsumer<String, Object>) (name, arg) -> {
                if (Hooks.RENDER_ENTITY_RETURN.equals(name)) seen.add(arg);
            });
            assertEquals(false, check.invoke(instance, argument));
            assertEquals(true, check.invoke(instance, (Object) null));
            assertEquals(2, seen.size());
            assertSame(argument, seen.get(0));
            assertSame(null, seen.get(1));
        } finally {
            if (previous == null) Hooks.detach();
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    /** Mimics ProGuard-style frames that strip argument locals at a return join point. */
    private static byte[] strippedReturnFrameClass() {
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/Stripped", null, "java/lang/Object", null);
        MethodVisitor ctor = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(Opcodes.RETURN);
        ctor.visitMaxs(1, 1);
        ctor.visitEnd();
        MethodVisitor check = cw.visitMethod(Opcodes.ACC_PUBLIC, "check", "(Ljava/lang/Object;)Z", null, null);
        check.visitCode();
        Label isNull = new Label();
        Label join = new Label();
        check.visitVarInsn(Opcodes.ALOAD, 1);
        check.visitJumpInsn(Opcodes.IFNULL, isNull);
        check.visitInsn(Opcodes.ICONST_0);
        check.visitJumpInsn(Opcodes.GOTO, join);
        check.visitLabel(isNull);
        check.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
        check.visitInsn(Opcodes.ICONST_1);
        check.visitLabel(join);
        check.visitFrame(Opcodes.F_FULL, 0, new Object[0], 1, new Object[]{Opcodes.INTEGER});
        check.visitInsn(Opcodes.IRETURN);
        check.visitMaxs(1, 2);
        check.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    @Test
    void pairedEntityHooksPreserveBothBooleanReturnPaths() throws Exception {
        // Reuse the fixture's two IRETURN sites to exercise a live result on the stack.
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), Arrays.asList(
                HookSpec.env("test/Fake", "renderBlock", BLOCK_DESC, Hooks.RENDER_ENTITY, 1),
                HookSpec.ret("test/Fake", "renderBlock", BLOCK_DESC, Hooks.RENDER_ENTITY_RETURN, 1)));
        assertNotNull(patched);
        Class<?> fixture = defineFake(patched);
        Object instance = fixture.getDeclaredConstructor().newInstance();
        Method render = fixture.getMethod("renderBlock", Object.class, Object.class);
        Object entity = new Object();
        List<String> calls = new ArrayList<>();
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        try {
            Hooks.attach((BiConsumer<String, Object>) (name, arg) -> {
                assertSame(entity, arg);
                calls.add(name);
            });
            assertEquals(true, render.invoke(instance, entity, new Object()));
            assertEquals(Arrays.asList("renderEntity", "renderEntityReturn"), calls);
            calls.clear();
            assertEquals(false, render.invoke(instance, entity, null));
            assertEquals(Arrays.asList("renderEntity", "renderEntityReturn"), calls);
        } finally {
            if (previous == null) Hooks.detach();
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    @Test
    void patchedBlockEntryDispatchesStateThenPositionBeforeCancellation() throws Exception {
        List<HookSpec> specs = new ArrayList<>();
        // Adapt the planned hooks to the fixture without loading Minecraft classes.
        for (HookSpec spec : AacAgent.buildSpecs().get("bgd")) {
            specs.add(spec.cancelFunctionKey != null
                    ? HookSpec.renderBlockCancel("test/Fake", "renderBlock", BLOCK_DESC)
                    : HookSpec.env("test/Fake", "renderBlock", BLOCK_DESC, spec.hookName, spec.objectArgs));
        }
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), specs);
        assertNotNull(patched);
        assertNull(BytecodePatcher.patch(patched, specs));
        Class<?> fixture = defineFake(patched);
        Object instance = fixture.getDeclaredConstructor().newInstance();
        Object state = new Object();
        Object pos = new Object();
        List<String> calls = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        Object previous = System.getProperties().get(Hooks.RUNTIME_KEY);
        Object previousCancel = System.getProperties().get(Hooks.BLOCK_CANCEL_KEY);
        try {
            Hooks.attach((java.util.function.BiConsumer<String, Object>) (name, arg) -> {
                calls.add(name);
                args.add(arg);
            });
            System.getProperties().put(Hooks.BLOCK_CANCEL_KEY, (Function<Object, Boolean>) arg -> {
                calls.add("cancel");
                args.add(arg);
                return arg == state;
            });
            Method render = fixture.getMethod("renderBlock", Object.class, Object.class);
            assertEquals(false, render.invoke(instance, state, pos));
            assertEquals(0, fixture.getField("calls").getInt(null));
            assertEquals(Arrays.asList("renderBlock", "renderBlockPos", "cancel"), calls);
            assertSame(state, args.get(0));
            assertSame(pos, args.get(1));
            assertSame(state, args.get(2));
            calls.clear();
            assertEquals(true, render.invoke(instance, new Object(), pos));
            assertEquals(1, fixture.getField("calls").getInt(null));
            assertEquals(Arrays.asList("renderBlock", "renderBlockPos", "cancel"), calls);
        } finally {
            setBlockCancelProperty(previousCancel);
            if (previous == null) Hooks.detach();
            else System.getProperties().put(Hooks.RUNTIME_KEY, previous);
        }
    }

    private static void setBlockCancelProperty(Object value) {
        if (value == null) System.getProperties().remove(Hooks.BLOCK_CANCEL_KEY);
        else System.getProperties().put(Hooks.BLOCK_CANCEL_KEY, value);
    }

    @Test
    void blockCancelPatchIsIsolatedAndIdempotent() {
        byte[] original = minimalRunTickClass();
        List<HookSpec> specs = Collections.singletonList(
                HookSpec.renderBlockCancel("test/Fake", "renderBlock", BLOCK_DESC));
        byte[] patched = BytecodePatcher.patch(original, specs);
        assertNotNull(patched);
        assertTrue(BytecodePatcher.isPatched(patched));
        assertNull(BytecodePatcher.patch(patched, specs));
        assertArrayEquals(patched, BytecodePatcher.patch(original, specs));
        String constants = new String(patched, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(constants.contains("dev/aac"));
        assertFalse(constants.contains("aac.runtime"));
        assertFalse(constants.contains("aac.chat"));
        assertFalse(constants.contains("aac.blockCancel"));
    }

    @Test
    void blockCancelOnlySkipsTheBodyForTrueAndOtherwisePreservesItsResult() throws Exception {
        byte[] patched = BytecodePatcher.patch(minimalRunTickClass(), Collections.singletonList(
                HookSpec.renderBlockCancel("test/Fake", "renderBlock", BLOCK_DESC)));
        Class<?> fixture = defineFake(patched);
        Object instance = fixture.getDeclaredConstructor().newInstance();
        Method render = fixture.getMethod("renderBlock", Object.class, Object.class);
        Field calls = fixture.getField("calls");
        Object state = new Object();
        Object pos = new Object();
        Object previous = System.getProperties().get(Hooks.BLOCK_CANCEL_KEY);
        try {
            System.getProperties().put(Hooks.BLOCK_CANCEL_KEY, (Function<Object, Boolean>) arg -> arg == state);
            assertTrue(Hooks.blockCancel(state));
            assertEquals(false, render.invoke(instance, state, pos));
            assertEquals(0, calls.getInt(null));

            Object[] fallbacks = {
                    null, "not a function",
                    (Function<Object, Boolean>) arg -> false,
                    (Function<Object, Boolean>) arg -> null,
                    (Function<Object, String>) arg -> "true",
                    (Function<Object, Boolean>) arg -> { throw new IllegalStateException("unavailable"); }
            };
            int expected = 0;
            for (Object value : fallbacks) {
                setBlockCancelProperty(value);
                assertFalse(Hooks.blockCancel(state));
                assertEquals(true, render.invoke(instance, state, pos));
                assertEquals(++expected, calls.getInt(null));
                assertEquals(false, render.invoke(instance, state, null));
                assertEquals(++expected, calls.getInt(null));
            }
        } finally {
            setBlockCancelProperty(previous);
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
        assertNull(BytecodePatcher.patch(patched, specs));
        assertArrayEquals(patched, BytecodePatcher.patch(fake, specs));
    }

    @Test
    void naturalStringBuilderCharAppendDoesNotBlockPatching() {
        byte[] source = classWithNaturalCharBuilder();
        assertTrue(new String(source, java.nio.charset.StandardCharsets.ISO_8859_1)
                .contains("(C)Ljava/lang/StringBuilder;"));
        assertFalse(BytecodePatcher.isPatched(source));

        List<HookSpec> specs = Collections.singletonList(
                new HookSpec("test/CharBuilder", "tick", "()V", HookSpec.Point.ENTRY,
                        "clientTick", "(Ljava/lang/Object;)V", new int[]{0}, false));
        byte[] patched = BytecodePatcher.patch(source, specs);
        assertNotNull(patched);
        assertTrue(BytecodePatcher.isPatched(patched));
        assertNull(BytecodePatcher.patch(patched, specs));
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

    /** Builds test.Fake with tick overloads and void and boolean render methods. */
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
        // Let the test record exactly when the original render body runs.
        MethodVisitor render = cw.visitMethod(Opcodes.ACC_PUBLIC, "render", "(Ljava/lang/Object;)V", null, null);
        render.visitCode();
        render.visitVarInsn(Opcodes.ALOAD, 1);
        render.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Runnable");
        render.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/lang/Runnable", "run", "()V", true);
        render.visitInsn(Opcodes.RETURN);
        render.visitMaxs(1, 2);
        render.visitEnd();
        // Count body executions independently of its result (pos != null).
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "calls", "I", null, null).visitEnd();
        MethodVisitor block = cw.visitMethod(Opcodes.ACC_PUBLIC, "renderBlock", BLOCK_DESC, null, null);
        block.visitCode();
        block.visitFieldInsn(Opcodes.GETSTATIC, "test/Fake", "calls", "I");
        block.visitInsn(Opcodes.ICONST_1);
        block.visitInsn(Opcodes.IADD);
        block.visitFieldInsn(Opcodes.PUTSTATIC, "test/Fake", "calls", "I");
        Label noPosition = new Label();
        block.visitVarInsn(Opcodes.ALOAD, 2);
        block.visitJumpInsn(Opcodes.IFNULL, noPosition);
        block.visitInsn(Opcodes.ICONST_1);
        block.visitInsn(Opcodes.IRETURN);
        block.visitLabel(noPosition);
        block.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
        block.visitInsn(Opcodes.ICONST_0);
        block.visitInsn(Opcodes.IRETURN);
        block.visitMaxs(2, 3);
        block.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static byte[] classWithNaturalCharBuilder() {
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/CharBuilder", null, "java/lang/Object", null);
        MethodVisitor ctor = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(Opcodes.RETURN);
        ctor.visitMaxs(1, 1);
        ctor.visitEnd();

        MethodVisitor tick = cw.visitMethod(Opcodes.ACC_PUBLIC, "tick", "()V", null, null);
        tick.visitCode();
        tick.visitInsn(Opcodes.RETURN);
        tick.visitMaxs(0, 1);
        tick.visitEnd();

        MethodVisitor format = cw.visitMethod(Opcodes.ACC_PUBLIC, "format", "(C)Ljava/lang/String;", null, null);
        format.visitCode();
        format.visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder");
        format.visitInsn(Opcodes.DUP);
        format.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false);
        format.visitVarInsn(Opcodes.ILOAD, 1);
        format.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append",
                "(C)Ljava/lang/StringBuilder;", false);
        format.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "toString",
                "()Ljava/lang/String;", false);
        format.visitInsn(Opcodes.ARETURN);
        format.visitMaxs(2, 2);
        format.visitEnd();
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

    @Test
    void cheatbreakerChatSpecPatchesAndCancelsOnlyLocalCommands() throws Exception {
        String owner = "IlllIIIIlllIIIllllIIlIllI";
        String methodName = "IllIIIIllIIlIIIllIIllIlll";
        HookSpec spec = AacAgent.buildSpecs().get(owner).stream()
                .filter(s -> methodName.equals(s.methodName)
                        && "(Ljava/lang/String;)V".equals(s.descriptor)
                        && s.chatSend)
                .findFirst()
                .orElse(null);
        assertNotNull(spec);
        assertEquals(HookSpec.Point.ENTRY, spec.point);
        assertEquals("chatSend", spec.hookName);
        assertEquals("(Ljava/lang/String;)Z", spec.hookDescriptor);
        assertArrayEquals(new int[]{1}, spec.objectArgs);

        byte[] patched = BytecodePatcher.patch(minimalCheatbreakerChatClass(),
                Collections.singletonList(spec));
        assertNotNull(patched);
        assertTrue(BytecodePatcher.isPatched(patched));
        Class<?> fixture = new ClassLoader(null) {
            Class<?> define() {
                return defineClass(owner.replace('/', '.'), patched, 0, patched.length);
            }
        }.define();
        Object instance = fixture.getDeclaredConstructor().newInstance();
        Method send = fixture.getMethod(methodName, String.class);
        Field calls = fixture.getField("calls");
        Object previous = System.getProperties().get(Hooks.CHAT_KEY);
        try {
            System.getProperties().put(Hooks.CHAT_KEY,
                    (Function<String, Boolean>) message -> ".help".equals(message));
            send.invoke(instance, "hello");
            assertEquals(1, calls.getInt(null), "ordinary chat must execute the original method");

            send.invoke(instance, ".help");
            assertEquals(1, calls.getInt(null), "a consumed local command must return before the original method");
        } finally {
            if (previous == null) System.getProperties().remove(Hooks.CHAT_KEY);
            else System.getProperties().put(Hooks.CHAT_KEY, previous);
        }
    }

    private static byte[] minimalCheatbreakerChatClass() {
        String owner = "IlllIIIIlllIIIllllIIlIllI";
        String methodName = "IllIIIIllIIlIIIllIIllIlll";
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, owner, null, "java/lang/Object", null);
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "calls", "I", null, null).visitEnd();
        MethodVisitor ctor = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(Opcodes.RETURN);
        ctor.visitMaxs(1, 1);
        ctor.visitEnd();
        MethodVisitor send = cw.visitMethod(Opcodes.ACC_PUBLIC, methodName, "(Ljava/lang/String;)V", null, null);
        send.visitCode();
        send.visitFieldInsn(Opcodes.GETSTATIC, owner, "calls", "I");
        send.visitInsn(Opcodes.ICONST_1);
        send.visitInsn(Opcodes.IADD);
        send.visitFieldInsn(Opcodes.PUTSTATIC, owner, "calls", "I");
        send.visitInsn(Opcodes.RETURN);
        send.visitMaxs(2, 2);
        send.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }
}
