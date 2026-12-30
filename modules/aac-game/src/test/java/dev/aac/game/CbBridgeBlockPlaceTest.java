package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.BlockInModule;
import dev.aac.core.modules.ScaffoldModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeBlockPlaceTest {
    enum Facing { DOWN, UP, NORTH, SOUTH, WEST, EAST }

    static final class Pos {
        final int x, y, z;

        Pos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        int IlIIIIIIIlIIIlIlIIIlIIllI() { return x; }

        int IlIlllIIIIIIlllIllIlIIIll() { return y; }

        int IlIllllIllIIIIIIIlllIlIlI() { return z; }
    }

    static final class HitType {
        static final Object BLOCK = new Object();
    }

    static final class Hit {
        final Object type = HitType.BLOCK;
        Pos pos;
        Facing side = Facing.UP;

        Hit(Pos pos) {
            this.pos = pos;
        }

        Pos IlIIIllllIIlIlIllIllllIII() { return pos; }
    }

    static class Item {
    }

    static final class BlockItem extends Item {
    }

    static final class Stack {
        int size = 1;
        Object item;
    }

    static final class Inventory {
        int currentItem;
        Object[] main = new Object[36];
    }

    static final class Player {
        double posX = 4.5;
        double posY = 61.0;
        double posZ = 7.5;
        final Inventory inventory = new Inventory();
    }

    static final class Client {
        final Player thePlayer = new Player();
        final Object theWorld = new Object();
        Object currentScreen;
        Hit hitResult;
        int rightClickDelayTimer = 4;
        int rightClicks;

        void rightClickMouse() {
            rightClicks++;
        }
    }

    @Test
    void scaffoldPlacesBlockUnderPlayer() throws Exception {
        RootState root = RootState.get();
        ScaffoldModule scaffold = (ScaffoldModule) root.modules().get("scaffold");
        boolean added = false;
        if (scaffold == null) {
            scaffold = new ScaffoldModule();
            root.modules().register(scaffold);
            added = true;
        }
        boolean wasEnabled = scaffold.isEnabled();
        try {
            scaffold.setEnabled(true);
            scaffold.setting("auto_switch").setBool(true);
            Client client = new Client();
            Stack block = new Stack();
            block.item = new BlockItem();
            client.thePlayer.inventory.main[2] = block;
            client.hitResult = new Hit(new Pos(4, 59, 7));
            CbBridge bridge = bridge(client);

            assertTrue(invoke(bridge, "applyBlockPlace", true));
            assertEquals(1, client.rightClicks);
            assertEquals(2, client.thePlayer.inventory.currentItem);
        } finally {
            scaffold.setEnabled(wasEnabled);
            if (added) root.modules().unregister("scaffold");
        }
    }

    @Test
    void blockInPlacesBlockBesidePlayer() throws Exception {
        RootState root = RootState.get();
        BlockInModule surround = (BlockInModule) root.modules().get("block_in");
        boolean added = false;
        if (surround == null) {
            surround = new BlockInModule();
            root.modules().register(surround);
            added = true;
        }
        boolean wasEnabled = surround.isEnabled();
        try {
            surround.setEnabled(true);
            surround.setting("auto_switch").setBool(true);
            Client client = new Client();
            Stack block = new Stack();
            block.item = new BlockItem();
            client.thePlayer.inventory.main[2] = block;
            client.hitResult = new Hit(new Pos(5, 60, 7));
            CbBridge bridge = bridge(client);

            assertTrue(invoke(bridge, "applyBlockPlace", true));
            assertEquals(1, client.rightClicks);
            assertEquals(2, client.thePlayer.inventory.currentItem);
        } finally {
            surround.setEnabled(wasEnabled);
            if (added) root.modules().unregister("block_in");
        }
    }

    @Test
    void scaffoldRequiresAutoSwitchOrSelectedBlockAndTowerFlag() throws Exception {
        RootState root = RootState.get();
        ScaffoldModule scaffold = (ScaffoldModule) root.modules().get("scaffold");
        boolean added = false;
        if (scaffold == null) {
            scaffold = new ScaffoldModule();
            root.modules().register(scaffold);
            added = true;
        }
        boolean wasEnabled = scaffold.isEnabled();
        boolean wasAuto = scaffold.setting("auto_switch").asBool();
        String wasMode = scaffold.setting("mode").asModeName();
        boolean wasTower = scaffold.setting("tower").asBool();
        try {
            scaffold.setEnabled(true);
            scaffold.setting("auto_switch").setBool(false);
            Client client = new Client();
            Stack block = new Stack();
            block.item = new BlockItem();
            client.thePlayer.inventory.main[2] = block;
            client.hitResult = new Hit(new Pos(4, 59, 7));
            CbBridge bridge = bridge(client);
            assertEquals(false, invoke(bridge, "applyBlockPlace", true));
            assertingTrue(invoke(bridge, "applyBlockPlace", true) == false);
            client.thePlayer.inventory.currentItem = 2;
            assertTrue(invoke(bridge, "applyBlockPlace", true));

            scaffold.setting("mode").setMode("TOWER");
            scaffold.setting("tower").setBool(false);
            client.thePlayer.inventory.currentItem = 2;
            set(bridge, "lastRightClickTick", -1L);
            assertFalse(invoke(bridge, "applyBlockPlace", true));
            scaffold.setting("tower").setBool(true);
            set(bridge, "lastRightClickTick", -1L);
            assertTrue(invoke(bridge, "applyBlockPlace", true));
        } finally {
            scaffold.setEnabled(wasEnabled);
            scaffold.setting("auto_switch").setBool(wasAuto);
            scaffold.setting("mode").setMode(wasMode);
            scaffold.setting("tower").setBool(wasTower);
            if (added) root.modules().unregister("scaffold");
        }
    }

    private static void assertingTrue(boolean value) { assertTrue(value); }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "fPlayer", field(Client.class, "thePlayer"));
        set(bridge, "fWorld", field(Client.class, "theWorld"));
        set(bridge, "fScreen", field(Client.class, "currentScreen"));
        set(bridge, "fPosX", field(Player.class, "posX"));
        set(bridge, "fPosY", field(Player.class, "posY"));
        set(bridge, "fPosZ", field(Player.class, "posZ"));
        set(bridge, "fHitResult", field(Client.class, "hitResult"));
        set(bridge, "fHitKind", field(Hit.class, "type"));
        set(bridge, "fBlockHit", field(HitType.class, "BLOCK"));
        set(bridge, "fSideHit", field(Hit.class, "side"));
        set(bridge, "mHitPos", method(Hit.class, "IlIIIllllIIlIlIllIllllIII"));
        set(bridge, "blockItemClass", BlockItem.class);
        set(bridge, "fInventory", field(Player.class, "inventory"));
        set(bridge, "fCurrentItem", field(Inventory.class, "currentItem"));
        set(bridge, "fMainInventory", field(Inventory.class, "main"));
        set(bridge, "fStackSize", field(Stack.class, "size"));
        set(bridge, "fItem", field(Stack.class, "item"));
        set(bridge, "mRightClickMouse", method(Client.class, "rightClickMouse"));
        set(bridge, "fRightClickDelayTimer", field(Client.class, "rightClickDelayTimer"));
        set(bridge, "lastRightClickTick", -1L);
        return bridge;
    }

    private static boolean invoke(Object target, String name, boolean arg) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name, boolean.class);
        m.setAccessible(true);
        return Boolean.TRUE.equals(m.invoke(target, Boolean.valueOf(arg)));
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Method method(Class<?> type, String name) throws Exception {
        Method m = type.getDeclaredMethod(name);
        m.setAccessible(true);
        return m;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
