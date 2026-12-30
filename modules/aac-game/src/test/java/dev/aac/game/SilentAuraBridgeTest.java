package dev.aac.game;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.aac.core.RootState;
import dev.aac.core.modules.AutoBlockModule;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;

class SilentAuraBridgeTest {
    static final class Stack {
        final Item item;
        Stack(Item item) { this.item = item; }
    }

    static final class Item {
        String getUnlocalizedName() { return "Diamond Sword"; }
    }

    static final class Inventory {
        int currentItem = 0;
        final Object[] main = new Object[] { new Stack(new Item()) };
    }

    static final class Player {
        final Inventory inventory = new Inventory();
    }

    static final class Client {
        final Player thePlayer = new Player();
        final Object theWorld = new Object();
        Object currentScreen;
        int rightClickDelayTimer;
        int rightClicks;
        void rightClickMouse() { rightClicks++; }
    }

    static final class Helper {
        static int itemId(Object item) { return 276; }
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static AutoBlockModule enableAutoBlock(boolean created) {
        RootState root = RootState.get();
        AutoBlockModule block = (AutoBlockModule) root.modules().get("auto_block");
        if (block == null) {
            block = new AutoBlockModule();
            root.modules().register(block);
        }
        block.setEnabled(true);
        block.setting("chance").setNumber(100.0);
        block.setting("delay").setNumber(0.0);
        block.setting("range").setNumber(6.0);
        block.setting("min_range").setNumber(0.0);
        block.setting("only_while_left_clicking").setBool(false);
        block.setting("only_while_hurt").setBool(false);
        block.setting("players_only").setBool(false);
        return block;
    }

    @Test
    void vanillaBridgeAutoBlocksSilentAuraTarget() throws Exception {
        RootState root = RootState.get();
        AutoBlockModule existing = (AutoBlockModule) root.modules().get("auto_block");
        boolean created = existing == null;
        boolean was = existing != null && existing.isEnabled();
        AutoBlockModule block = enableAutoBlock(created);
        try {
            Client client = new Client();
            VanillaBridge bridge = new VanillaBridge();
            set(bridge, "minecraft", client);
            set(bridge, "fPlayer", Client.class.getDeclaredField("thePlayer"));
            set(bridge, "fWorld", Client.class.getDeclaredField("theWorld"));
            set(bridge, "names", new NameResolver(NameResolver.Mode.NAMED, null));
            set(bridge, "playerClass", Player.class);
            set(bridge, "extrasBound", true);
            set(bridge, "invBound", true);
            set(bridge, "fInventoryPlayer", Player.class.getDeclaredField("inventory"));
            set(bridge, "fCurrentItem", Inventory.class.getDeclaredField("currentItem"));
            set(bridge, "fMainInventory", Inventory.class.getDeclaredField("main"));
            set(bridge, "fStackItem", Stack.class.getDeclaredField("item"));
            set(bridge, "mGetUnlocalizedName", Item.class.getDeclaredMethod("getUnlocalizedName"));
            set(bridge, "mRightClickMouse", Client.class.getDeclaredMethod("rightClickMouse"));
            Method invoke = VanillaBridge.class.getDeclaredMethod("applySilentAutoBlock", Object.class, double.class);
            invoke.setAccessible(true);
            invoke.invoke(bridge, new Object(), 2.0);
            assertEquals(1, client.rightClicks);
        } finally {
            block.setEnabled(was);
            if (created) root.modules().unregister("auto_block");
        }
    }

    @Test
    void cbBridgeAutoBlocksSilentAuraTarget() throws Exception {
        RootState root = RootState.get();
        AutoBlockModule existing = (AutoBlockModule) root.modules().get("auto_block");
        boolean created = existing == null;
        boolean was = existing != null && existing.isEnabled();
        AutoBlockModule block = enableAutoBlock(created);
        try {
            Client client = new Client();
            CbBridge bridge = new CbBridge();
            set(bridge, "minecraft", client);
            set(bridge, "fPlayer", Client.class.getDeclaredField("thePlayer"));
            set(bridge, "fWorld", Client.class.getDeclaredField("theWorld"));
            set(bridge, "fScreen", Client.class.getDeclaredField("currentScreen"));
            set(bridge, "fInventory", Player.class.getDeclaredField("inventory"));
            set(bridge, "fCurrentItem", Inventory.class.getDeclaredField("currentItem"));
            set(bridge, "fMainInventory", Inventory.class.getDeclaredField("main"));
            set(bridge, "fItem", Stack.class.getDeclaredField("item"));
            set(bridge, "mItemId", Helper.class.getDeclaredMethod("itemId", Object.class));
            set(bridge, "mRightClickMouse", Client.class.getDeclaredMethod("rightClickMouse"));
            set(bridge, "fRightClickDelayTimer", Client.class.getDeclaredField("rightClickDelayTimer"));
            Method invoke = CbBridge.class.getDeclaredMethod("applySilentAutoBlock", Object.class, double.class);
            invoke.setAccessible(true);
            invoke.invoke(bridge, new Object(), 2.0);
            assertEquals(1, client.rightClicks);
        } finally {
            block.setEnabled(was);
            if (created) root.modules().unregister("auto_block");
        }
    }
}
