package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.InventoryManagerModule;
import dev.aac.core.modules.RefillModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeInventoryActionTest extends BridgeTestFixture {

    static final class FakeMc {
        FakePlayer player;
        FakeWorld world;
        FakeScreen screen;
        FakeController controller;
    }

    static final class FakeWorld {
    }

    static final class FakeScreen {
        FakeContainer container;
    }

    static final class FakeContainer {
        int windowId = 7;
    }

    static final class FakePlayer {
        FakeInventory inventory;
        FakeContainer openContainer;
        FakeContainer playerContainer;
    }

    static final class FakeInventory {
        FakeStack[] stacks = new FakeStack[36];
        FakeStack[] armor = new FakeStack[4];
        int currentItem;
        FakeStack cursor;
    }

    static final class FakeStack {
        FakeItem item;
        int size;
        int damage;
        Object tag;
        int maxStackSize = 64;
        boolean damageable;
        String name;

        FakeStack(FakeItem item, int size, String name) {
            this.item = item;
            this.size = size;
            this.name = name;
        }

        int maxStackSize() { return maxStackSize; }
        boolean damageable() { return damageable; }
        String displayName() { return name; }
    }

    static final class FakeItem {
        final int id;

        FakeItem(int id) { this.id = id; }

        static int id(FakeItem item) { return item.id; }
    }

    static final class FakeController {
        final List<int[]> clicks = new ArrayList<int[]>();

        FakeStack windowClick(int windowId, int slot, int button, int mode, FakePlayer player) {
            clicks.add(new int[]{windowId, slot, button, mode});
            FakeInventory inv = player.inventory;
            FakeStack[] stacks = inv.stacks;
            int index = slot >= 36 && slot <= 44 ? slot - 36 : slot;
            if (mode == 2) {
                int hotbar = button;
                if (index >= 0 && index < stacks.length && hotbar >= 0 && hotbar < 9) {
                    FakeStack swap = stacks[index];
                    stacks[index] = stacks[hotbar];
                    stacks[hotbar] = swap;
                }
                return null;
            }
            if (mode == 0) {
                FakeStack slotStack = index >= 0 && index < stacks.length ? stacks[index] : null;
                if (inv.cursor == null) {
                    inv.cursor = slotStack;
                    if (index >= 0 && index < stacks.length) stacks[index] = null;
                } else {
                    if (index >= 0 && index < stacks.length) stacks[index] = inv.cursor;
                    inv.cursor = slotStack;
                }
                return null;
            }
            if (mode == 4 && button == 1 && index >= 0 && index < stacks.length) {
                stacks[index] = null;
            }
            return null;
        }
    }

    private final CbBridge bridge = new CbBridge();
    private final FakeMc mc = new FakeMc();

    @BeforeEach
    void setUp() throws Exception {
        field(RootState.class, "ticks").setLong(RootState.get(), 100L);
        mc.player = new FakePlayer();
        mc.player.inventory = new FakeInventory();
        mc.player.openContainer = new FakeContainer();
        mc.player.playerContainer = mc.player.openContainer;
        mc.screen = new FakeScreen();
        mc.screen.container = mc.player.openContainer;
        mc.world = new FakeWorld();
        mc.controller = new FakeController();
        bindBridge();
        set(bridge, "fPlayer", FakeMc.class.getDeclaredField("player"));
        set(bridge, "fWorld", FakeMc.class.getDeclaredField("world"));
        set(bridge, "fScreen", FakeMc.class.getDeclaredField("screen"));
        set(bridge, "fInventory", FakePlayer.class.getDeclaredField("inventory"));
        set(bridge, "fMainInventory", FakeInventory.class.getDeclaredField("stacks"));
        set(bridge, "fArmor", FakeInventory.class.getDeclaredField("armor"));
        set(bridge, "fCurrentItem", FakeInventory.class.getDeclaredField("currentItem"));
        set(bridge, "fCursor", FakeInventory.class.getDeclaredField("cursor"));
        set(bridge, "fStackSize", FakeStack.class.getDeclaredField("size"));
        set(bridge, "fItem", FakeStack.class.getDeclaredField("item"));
        set(bridge, "fDamage", FakeStack.class.getDeclaredField("damage"));
        set(bridge, "fTag", FakeStack.class.getDeclaredField("tag"));
        set(bridge, "fOpenContainer", FakePlayer.class.getDeclaredField("openContainer"));
        set(bridge, "fPlayerContainer", FakePlayer.class.getDeclaredField("playerContainer"));
        set(bridge, "fWindowId", FakeContainer.class.getDeclaredField("windowId"));
        set(bridge, "fController", FakeMc.class.getDeclaredField("controller"));
        Method id = FakeItem.class.getDeclaredMethod("id", FakeItem.class);
        id.setAccessible(true);
        set(bridge, "mItemId", id);
        Method name = FakeStack.class.getDeclaredMethod("displayName");
        name.setAccessible(true);
        set(bridge, "mDisplayName", name);
        Method maxStack = FakeStack.class.getDeclaredMethod("maxStackSize");
        maxStack.setAccessible(true);
        set(bridge, "mMaxStackSize", maxStack);
        Method damageable = FakeStack.class.getDeclaredMethod("damageable");
        damageable.setAccessible(true);
        set(bridge, "mDamageable", damageable);
        Method click = FakeController.class.getDeclaredMethod("windowClick",
                int.class, int.class, int.class, int.class, FakePlayer.class);
        click.setAccessible(true);
        set(bridge, "mWindowClick", click);
    }

    private void bindBridge() throws Exception {
        set(bridge, "minecraft", mc);
    }

    @Test
    void pureInventoryHelpersMapContainerSlots() {
        assertEquals(36, CbBridge.containerSlotForInventoryIndex(0));
        assertEquals(44, CbBridge.containerSlotForInventoryIndex(8));
        assertEquals(9, CbBridge.containerSlotForInventoryIndex(9));
        assertEquals(35, CbBridge.containerSlotForInventoryIndex(35));
    }

    @Test
    void refillOnlyRunsThroughApplyInventoryManagementAndMovesBestStack() throws Exception {
        FakeItem cobble = new FakeItem(4);
        FakeStack held = new FakeStack(cobble, 3, "Cobblestone");
        FakeStack small = new FakeStack(cobble, 10, "Cobblestone");
        FakeStack large = new FakeStack(cobble, 32, "Cobblestone");
        mc.player.inventory.stacks[0] = held;
        mc.player.inventory.stacks[10] = small;
        mc.player.inventory.stacks[12] = large;

        RefillModule refill = new RefillModule();
        RootState.get().modules().register(refill);
        refill.setEnabled(true);

        invokeApplyInventoryManagement();

        assertEquals(1, mc.controller.clicks.size());
        assertArrayEquals(new int[]{7, 12, 0, 2}, mc.controller.clicks.get(0));
        assertEquals(large, mc.player.inventory.stacks[0]);
        assertEquals(held, mc.player.inventory.stacks[12]);
    }

    @Test
    void refillGatingRequiresOpenPlayerInventoryAndEmptyCursor() throws Exception {
        FakeItem cobble = new FakeItem(4);
        mc.player.inventory.stacks[0] = new FakeStack(cobble, 3, "Cobblestone");
        mc.player.inventory.stacks[12] = new FakeStack(cobble, 32, "Cobblestone");
        RefillModule refill = new RefillModule();
        RootState.get().modules().register(refill);
        refill.setEnabled(true);

        mc.screen = null;
        invokeApplyInventoryManagement();
        assertTrue(mc.controller.clicks.isEmpty());

        mc.screen = new FakeScreen();
        mc.screen.container = new FakeContainer();
        invokeApplyInventoryManagement();
        assertTrue(mc.controller.clicks.isEmpty());

        mc.screen.container = mc.player.openContainer;
        mc.player.inventory.cursor = new FakeStack(new FakeItem(1), 1, "Stone");
        invokeApplyInventoryManagement();
        assertTrue(mc.controller.clicks.isEmpty());

        mc.player.inventory.cursor = null;
        mc.player.openContainer = new FakeContainer();
        invokeApplyInventoryManagement();
        assertTrue(mc.controller.clicks.isEmpty());

        mc.player.openContainer = mc.player.playerContainer;
        mc.screen.container = mc.player.openContainer;
        invokeApplyInventoryManagement();
        assertEquals(1, mc.controller.clicks.size());
    }

    @Test
    void inventoryManagerDropsJunkThenHonorsDelayAndSorts() throws Exception {
        FakeItem junk = new FakeItem(367);
        FakeItem diamond = new FakeItem(264);
        mc.player.inventory.stacks[9] = new FakeStack(diamond, 1, "Diamond");
        mc.player.inventory.stacks[10] = new FakeStack(junk, 5, "Rotten Flesh");
        mc.player.inventory.stacks[11] = new FakeStack(junk, 2, "Rotten Flesh");

        InventoryManagerModule manager = new InventoryManagerModule();
        RootState.get().modules().register(manager);
        manager.setEnabled(true);

        invokeApplyInventoryManagement();
        assertEquals(1, mc.controller.clicks.size());
        assertArrayEquals(new int[]{7, 10, 1, 4}, mc.controller.clicks.get(0));
        assertEquals(null, mc.player.inventory.stacks[10]);

        invokeApplyInventoryManagement();
        assertEquals(1, mc.controller.clicks.size());
        assertEquals(0L, field(RootState.class, "ticks").getLong(RootState.get()) - 100L);
        field(RootState.class, "ticks").setLong(RootState.get(), 102L);
        invokeApplyInventoryManagement();
        assertEquals(2, mc.controller.clicks.size());
        assertArrayEquals(new int[]{7, 11, 1, 4}, mc.controller.clicks.get(1));

        mc.player.inventory.stacks[9] = new FakeStack(new FakeItem(2), 1, "Low");
        mc.player.inventory.stacks[10] = new FakeStack(new FakeItem(1), 1, "High");
        mc.controller.clicks.clear();
        manager.setting("drop_junk").setBool(false);
        manager.setting("sort").setBool(true);
        field(RootState.class, "ticks").setLong(RootState.get(), 104L);
        invokeApplyInventoryManagement();
        assertEquals(3, mc.controller.clicks.size());
        assertArrayEquals(new int[]{7, 9, 0, 0}, mc.controller.clicks.get(0));
        assertArrayEquals(new int[]{7, 10, 0, 0}, mc.controller.clicks.get(1));
        assertArrayEquals(new int[]{7, 9, 0, 0}, mc.controller.clicks.get(2));
        assertEquals(null, mc.player.inventory.cursor);
        assertEquals(1, mc.player.inventory.stacks[9].item.id);
        assertEquals(2, mc.player.inventory.stacks[10].item.id);
        assertFalse(mc.controller.clicks.isEmpty());
    }

    private void invokeApplyInventoryManagement() throws Exception {
        Method method = CbBridge.class.getDeclaredMethod("applyInventoryManagement");
        method.setAccessible(true);
        method.invoke(bridge);
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = CbBridge.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void assertArrayEquals(int[] expected, int[] actual) {
        org.junit.jupiter.api.Assertions.assertArrayEquals(expected, actual);
    }
}
