package dev.aac.agent;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbHookPlanTest {

    @Test
    void cbPlanIncludesVerifiedNetworkTargetsForBothBuilds() {
        List<HookPlan.Target> plan = HookPlan.cheatbreaker1889();
        HookPlan.Target oldSend = find(plan, HookPlan.CB_NETWORK_CLASS, HookPlan.CB_NETWORK_SEND, Hooks.PACKET_SEND);
        HookPlan.Target oldCancel = find(plan, HookPlan.CB_NETWORK_CLASS, HookPlan.CB_NETWORK_SEND, Hooks.PACKET_CANCEL);
        HookPlan.Target oldReceive = find(plan, HookPlan.CB_NETWORK_HANDLER_CLASS, HookPlan.CB_HANDLE_CHAT,
                Hooks.PACKET_RECEIVE);
        HookPlan.Target oldChat = find(plan, HookPlan.CB_NETWORK_HANDLER_CLASS, HookPlan.CB_HANDLE_CHAT,
                Hooks.CHAT_RECEIVE);
        assertNotNull(oldSend);
        assertNotNull(oldCancel);
        assertNotNull(oldReceive);
        assertNotNull(oldChat);
        assertEquals(HookPlan.CB_NETWORK_SEND_DESC, oldSend.descriptor);
        assertEquals(HookPlan.CB_HANDLE_CHAT_DESC, oldReceive.descriptor);
        assertEquals(1, oldSend.argumentSlot);
        assertEquals(1, oldCancel.argumentSlot);
        assertEquals(1, oldReceive.argumentSlot);
        assertEquals(1, oldChat.argumentSlot);

        HookPlan.Target newSend = find(plan, HookPlan.CB_NETWORK_CLASS_2026_12_3,
                HookPlan.CB_NETWORK_SEND_2026_12_3, Hooks.PACKET_SEND);
        HookPlan.Target newChat = find(plan, HookPlan.CB_NETWORK_HANDLER_CLASS_2026_12_3,
                HookPlan.CB_HANDLE_CHAT_2026_12_3, Hooks.CHAT_RECEIVE);
        assertNotNull(newSend);
        assertNotNull(newChat);
        assertEquals(HookPlan.CB_NETWORK_SEND_DESC_2026_12_3, newSend.descriptor);
        assertEquals(HookPlan.CB_HANDLE_CHAT_DESC_2026_12_3, newChat.descriptor);
        assertTrue(HookPlan.network1889(dev.aac.api.Namespace.CB).isEmpty());

        Map<String, List<HookSpec>> specs = AacAgent.buildSpecs();
        assertCancelDecision(specs.get(HookPlan.CB_NETWORK_CLASS),
                HookPlan.CB_NETWORK_SEND, HookPlan.CB_NETWORK_SEND_DESC, Hooks.PACKET_CANCEL, Hooks.PACKET_CANCEL_KEY);
        assertCancelDecision(specs.get(HookPlan.CB_NETWORK_HANDLER_CLASS_2026_12_3),
                HookPlan.CB_HANDLE_CHAT_2026_12_3, HookPlan.CB_HANDLE_CHAT_DESC_2026_12_3,
                Hooks.CHAT_RECEIVE, Hooks.CHAT_RECEIVE_KEY);
        assertOptionalNotification(specs.get(HookPlan.CB_NETWORK_CLASS_2026_12_3),
                HookPlan.CB_NETWORK_SEND_2026_12_3, HookPlan.CB_NETWORK_SEND_DESC_2026_12_3,
                Hooks.PACKET_SEND, Hooks.PACKET_SEND_KEY);
    }

    @Test
    void cbPlanIncludesVerifiedWorldRenderTargetsForBothBuilds() {
        List<HookPlan.Target> plan = HookPlan.cheatbreaker1889();
        assertWorldTargets(plan, HookPlan.CB_RENDER_BLOCK_CLASS, HookPlan.CB_RENDER_BLOCK_METHOD,
                HookPlan.CB_RENDER_BLOCK_DESC, HookPlan.CB_RENDER_ENTITY_CLASS,
                HookPlan.CB_RENDER_ENTITY_METHOD, HookPlan.CB_RENDER_ENTITY_DESC,
                HookPlan.CB_WORLD_PASS_CLASS, HookPlan.CB_WORLD_PASS_METHOD, HookPlan.CB_WORLD_PASS_DESC);
        assertWorldTargets(plan, HookPlan.CB_RENDER_BLOCK_CLASS_2026_12_3,
                HookPlan.CB_RENDER_BLOCK_METHOD_2026_12_3, HookPlan.CB_RENDER_BLOCK_DESC_2026_12_3,
                HookPlan.CB_RENDER_ENTITY_CLASS_2026_12_3, HookPlan.CB_RENDER_ENTITY_METHOD_2026_12_3,
                HookPlan.CB_RENDER_ENTITY_DESC_2026_12_3, HookPlan.CB_WORLD_PASS_CLASS_2026_12_3,
                HookPlan.CB_WORLD_PASS_METHOD_2026_12_3, HookPlan.CB_WORLD_PASS_DESC_2026_12_3);

        Map<String, List<HookSpec>> specs = AacAgent.buildSpecs();
        List<HookSpec> block = specs.get(HookPlan.CB_RENDER_BLOCK_CLASS_2026_12_3);
        assertNotNull(block);
        assertEquals(1, block.stream().filter(s -> HookPlan.CB_RENDER_BLOCK_METHOD_2026_12_3
                .equals(s.methodName) && HookPlan.CB_RENDER_BLOCK_DESC_2026_12_3.equals(s.descriptor)
                && Hooks.RENDER_BLOCK.equals(s.hookName)).count());
        assertEquals(1, block.stream().filter(s -> HookPlan.CB_RENDER_BLOCK_METHOD_2026_12_3
                .equals(s.methodName) && HookPlan.CB_RENDER_BLOCK_DESC_2026_12_3.equals(s.descriptor)
                && Hooks.RENDER_BLOCK_POS.equals(s.hookName)).count());
        assertEquals(1, block.stream().filter(s -> HookPlan.CB_RENDER_BLOCK_METHOD_2026_12_3
                .equals(s.methodName) && HookPlan.CB_RENDER_BLOCK_DESC_2026_12_3.equals(s.descriptor)
                && Hooks.RENDER_BLOCK_CANCEL.equals(s.hookName)
                && s.returnsBoolean && Hooks.BLOCK_CANCEL_KEY.equals(s.cancelFunctionKey)).count());
        List<HookSpec> entity = specs.get(HookPlan.CB_RENDER_ENTITY_CLASS);
        assertNotNull(entity);
        assertEquals(1, entity.stream().filter(s -> HookPlan.CB_RENDER_ENTITY_METHOD.equals(s.methodName)
                && Hooks.RENDER_ENTITY.equals(s.hookName)
                && s.point == HookSpec.Point.ENTRY).count());
        assertEquals(1, entity.stream().filter(s -> HookPlan.CB_RENDER_ENTITY_METHOD.equals(s.methodName)
                && Hooks.RENDER_ENTITY_RETURN.equals(s.hookName)
                && s.point == HookSpec.Point.BEFORE_RETURN).count());
        List<HookSpec> world = specs.get(HookPlan.CB_WORLD_PASS_CLASS_2026_12_3);
        assertNotNull(world);
        assertTrue(world.stream().anyMatch(s -> HookPlan.CB_WORLD_PASS_METHOD_2026_12_3.equals(s.methodName)
                && HookPlan.CB_WORLD_PASS_DESC_2026_12_3.equals(s.descriptor)
                && Hooks.WORLD_RENDER.equals(s.hookName)));
    }

    private static void assertWorldTargets(List<HookPlan.Target> plan, String blockClass, String blockMethod,
                                           String blockDesc, String entityClass, String entityMethod,
                                           String entityDesc, String worldClass, String worldMethod,
                                           String worldDesc) {
        HookPlan.Target state = find(plan, blockClass, blockMethod, Hooks.RENDER_BLOCK);
        HookPlan.Target pos = find(plan, blockClass, blockMethod, Hooks.RENDER_BLOCK_POS);
        HookPlan.Target cancel = find(plan, blockClass, blockMethod, Hooks.RENDER_BLOCK_CANCEL);
        HookPlan.Target entity = find(plan, entityClass, entityMethod, Hooks.RENDER_ENTITY);
        HookPlan.Target ret = find(plan, entityClass, entityMethod, Hooks.RENDER_ENTITY_RETURN);
        HookPlan.Target world = find(plan, worldClass, worldMethod, Hooks.WORLD_RENDER);
        assertNotNull(state);
        assertNotNull(pos);
        assertNotNull(cancel);
        assertNotNull(entity);
        assertNotNull(ret);
        assertNotNull(world);
        assertEquals(blockDesc, state.descriptor);
        assertEquals(blockDesc, pos.descriptor);
        assertEquals(blockDesc, cancel.descriptor);
        assertEquals(entityDesc, entity.descriptor);
        assertEquals(entityDesc, ret.descriptor);
        assertEquals(worldDesc, world.descriptor);
        assertEquals(1, state.argumentSlot);
        assertEquals(2, pos.argumentSlot);
        assertEquals(1, cancel.argumentSlot);
        assertEquals(1, entity.argumentSlot);
        assertEquals(1, ret.argumentSlot);
        assertEquals(0, world.argumentSlot);
        assertEquals(HookSpec.Point.ENTRY, state.point);
        assertEquals(HookSpec.Point.ENTRY, pos.point);
        assertEquals(HookSpec.Point.ENTRY, cancel.point);
        assertEquals(HookSpec.Point.ENTRY, entity.point);
        assertEquals(HookSpec.Point.BEFORE_RETURN, ret.point);
        assertEquals(HookSpec.Point.ENTRY, world.point);
    }

    private static void assertCancelDecision(List<HookSpec> specs, String method, String desc,
                                             String hook, String key) {
        assertNotNull(specs);
        HookSpec spec = specs.stream().filter(s -> method.equals(s.methodName) && desc.equals(s.descriptor)
                && hook.equals(s.hookName)).findFirst().orElse(null);
        assertNotNull(spec);
        assertTrue(spec.returnsBoolean);
        assertFalse(spec.chatSend);
        assertEquals(key, spec.cancelFunctionKey);
        assertArrayEquals(new int[]{1}, spec.objectArgs);
        assertNull(spec.notificationKey);
    }

    private static void assertOptionalNotification(List<HookSpec> specs, String method, String desc,
                                                   String hook, String key) {
        assertNotNull(specs);
        HookSpec spec = specs.stream().filter(s -> method.equals(s.methodName) && desc.equals(s.descriptor)
                && hook.equals(s.hookName)).findFirst().orElse(null);
        assertNotNull(spec);
        assertFalse(spec.returnsBoolean);
        assertNull(spec.cancelFunctionKey);
        assertEquals(key, spec.notificationKey);
        assertArrayEquals(new int[]{1}, spec.objectArgs);
    }

    private static HookPlan.Target find(List<HookPlan.Target> plan, String owner, String method, String hook) {
        for (HookPlan.Target target : plan) {
            if (owner.equals(target.owner) && method.equals(target.method) && hook.equals(target.hook)) {
                return target;
            }
        }
        return null;
    }
}
