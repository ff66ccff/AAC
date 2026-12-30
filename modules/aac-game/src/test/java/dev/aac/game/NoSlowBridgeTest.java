package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aac.core.RootState;
import dev.aac.core.modules.NoSlowModule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;

class NoSlowBridgeTest {
    enum Action {
        START_DESTROY_BLOCK, ABORT_DESTROY_BLOCK, STOP_DESTROY_BLOCK,
        DROP_ALL_ITEMS, DROP_ITEM, RELEASE_USE_ITEM
    }

    enum Facing { DOWN, UP, NORTH, SOUTH, WEST, EAST }

    enum Kind { BLOCK, MISS }

    static final class BlockPos {
        final int x, y, z;
        BlockPos(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
    }

    static final class ItemStack { }

    static final class C07 {
        C07(Action action, BlockPos pos, Facing facing) { }
    }

    static final class C08 {
        final BlockPos pos;
        final int direction;
        final ItemStack stack;
        C08(BlockPos pos, int direction, ItemStack stack, float x, float y, float z) {
            this.pos = pos; this.direction = direction; this.stack = stack;
        }
        int direction() { return direction; }
        ItemStack stack() { return stack; }
    }

    static final class Hit {
        BlockPos blockPos = new BlockPos(2, 3, 4);
        Facing sideHit = Facing.UP;
        Kind kind = Kind.BLOCK;
        BlockPos getBlockPos() { return blockPos; }
    }

    static final class Player {
        boolean using = true;
        boolean isUsingItem() { return using; }
    }

    static final class MovementInput {
        float moveForward = 1.0f;
        float moveStrafe = -1.0f;
    }

    static final class Client {
        final Player thePlayer = new Player();
        final Object theWorld = new Object();
        Hit objectMouseOver = new Hit();
        Hit hitResult = new Hit();
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static NoSlowModule module(boolean enabled, boolean wasEnabled, String mode, double slow) {
        RootState root = RootState.get();
        NoSlowModule m = (NoSlowModule) root.modules().get("no_slow");
        if (m == null) {
            m = new NoSlowModule();
            root.modules().register(m);
        }
        m.setEnabled(enabled);
        m.setting("mode").setMode(mode);
        m.setting("slow_amount").setNumber(slow);
        return m;
    }

    private static Field inputField(String name) throws Exception {
        return MovementInput.class.getDeclaredField(name);
    }

    private static void bindPackets(Object bridge) throws Exception {
        NoSlowPacketTool tool = new NoSlowPacketTool();
        tool.bind(C07.class, C08.class, ItemStack.class);
        assertTrue(tool.ready());
        set(bridge, "noSlowPackets", tool);
        set(bridge, "noSlowPacketsBound", true);
    }

    @Test
    void vanillaBridgeScalesMovementInputAndInterceptsUsePlace() throws Exception {
        RootState root = RootState.get();
        NoSlowModule m = module(true, true, "INTERACT", 30.0);
        m.setting("allow_consume").setBool(true);
        m.setting("allow_bow").setBool(true);
        m.setting("allow_blocking").setBool(true);
        boolean was = m.isEnabled();
        try {
            Client client = new Client();
            VanillaBridge bridge = new VanillaBridge();
            set(bridge, "minecraft", client);
            set(bridge, "fPlayer", Client.class.getDeclaredField("thePlayer"));
            set(bridge, "fWorld", Client.class.getDeclaredField("theWorld"));
            set(bridge, "names", new NameResolver(NameResolver.Mode.NAMED, null));
            set(bridge, "mNoSlowUsingItem", Player.class.getDeclaredMethod("isUsingItem"));
            set(bridge, "noSlowItemsBound", true);
            set(bridge, "fMoveInputForward", inputField("moveForward"));
            set(bridge, "fMoveInputStrafe", inputField("moveStrafe"));
            MovementInput input = new MovementInput();
            bridge.onMoveInput(input);
            assertEquals(3.5f, input.moveForward, 1e-5f);
            assertEquals(-3.5f, input.moveStrafe, 1e-5f);

            bindPackets(bridge);
            set(bridge, "fObjectMouseOver", Client.class.getDeclaredField("objectMouseOver"));
            set(bridge, "fRayBlockPos", Hit.class.getDeclaredField("blockPos"));
            set(bridge, "fRaySideHit", Hit.class.getDeclaredField("sideHit"));
            C08 use = new C08(new BlockPos(-1, -1, -1), 255, null, 0f, 0f, 0f);
            Method intercept = VanillaBridge.class.getDeclaredMethod("handleNoSlowIntercept", Object.class);
            intercept.setAccessible(true);
            assertTrue((Boolean) intercept.invoke(bridge, use));
        } finally {
            m.setEnabled(was);
            root.modules().unregister("no_slow");
            root.modules().register(new NoSlowModule());
        }
    }

    @Test
    void cbBridgeScalesMovementInputAndInterceptsUsePlace() throws Exception {
        RootState root = RootState.get();
        NoSlowModule m = module(true, true, "INTERACT", 30.0);
        try {
            Client client = new Client();
            CbBridge bridge = new CbBridge();
            set(bridge, "minecraft", client);
            set(bridge, "fPlayer", Client.class.getDeclaredField("thePlayer"));
            set(bridge, "fWorld", Client.class.getDeclaredField("theWorld"));
            set(bridge, "mUsingItem", Player.class.getDeclaredMethod("isUsingItem"));
            MovementInput input = new MovementInput();
            bridge.onMoveInput(input);
            assertEquals(3.5f, input.moveForward, 1e-5f);
            assertEquals(-3.5f, input.moveStrafe, 1e-5f);

            bindPackets(bridge);
            set(bridge, "fHitResult", Client.class.getDeclaredField("hitResult"));
            set(bridge, "fHitKind", Hit.class.getDeclaredField("kind"));
            set(bridge, "fBlockHit", Kind.class.getDeclaredField("BLOCK"));
            set(bridge, "fSideHit", Hit.class.getDeclaredField("sideHit"));
            set(bridge, "mHitPos", Hit.class.getDeclaredMethod("getBlockPos"));
            C08 use = new C08(new BlockPos(-1, -1, -1), 255, null, 0f, 0f, 0f);
            Method intercept = CbBridge.class.getDeclaredMethod("handleNoSlowIntercept", Object.class);
            intercept.setAccessible(true);
            assertTrue((Boolean) intercept.invoke(bridge, use));
        } finally {
            m.setEnabled(false);
            root.modules().unregister("no_slow");
            root.modules().register(new NoSlowModule());
        }
    }
}
