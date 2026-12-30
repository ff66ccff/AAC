package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.ChestStealerModule;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CbBridgeChestStealerTest {
    static final class Item {
        static int getId(Item item) {
            return 264;
        }
    }

    static final class Stack {
        int size = 1;
        Object item = new Item();

        String displayName() {
            return "diamond";
        }
    }

    static final class Slot {
        final Object inventory;
        final Stack stack;

        Slot(Object inventory, Stack stack) {
            this.inventory = inventory;
            this.stack = stack;
        }

        Stack getStack() {
            return stack;
        }
    }

    static final class Container {
        int windowId = 7;
        final List<Slot> slots = new ArrayList<Slot>();
    }

    static final class Player {
        final Object inventory = new Object();
        Container openContainer;
        Container playerContainer;
    }

    static final class Screen {
        final Container container;

        Screen(Container container) {
            this.container = container;
        }
    }

    static final class Controller {
        int clicks;
        int lastSlot = -1;
        int lastWindow = -1;

        Object windowClick(int windowId, int slot, int button, int mode, Player player) {
            clicks++;
            lastSlot = slot;
            lastWindow = windowId;
            return null;
        }
    }

    static final class Client {
        Player thePlayer = new Player();
        Object theWorld = new Object();
        Screen currentScreen;
        Controller playerController = new Controller();
    }

    @Test
    void chestStealerShiftClicksChestSlotOnly() throws Exception {
        RootState root = RootState.get();
        ChestStealerModule chest = (ChestStealerModule) root.modules().get("chest_stealer");
        boolean added = false;
        if (chest == null) {
            chest = new ChestStealerModule();
            root.modules().register(chest);
            added = true;
        }
        boolean wasEnabled = chest.isEnabled();
        try {
            chest.setEnabled(true);
            Client client = new Client();
            client.thePlayer.playerContainer = new Container();
            Container chestContainer = new Container();
            chestContainer.slots.add(new Slot(new Object(), new Stack()));
            Stack playerStack = new Stack();
            chestContainer.slots.add(new Slot(client.thePlayer.inventory, playerStack));
            client.thePlayer.openContainer = chestContainer;
            client.currentScreen = new Screen(chestContainer);
            CbBridge bridge = bridge(client);

            Method apply = CbBridge.class.getDeclaredMethod("applyChestStealer");
            apply.setAccessible(true);
            apply.invoke(bridge);

            assertEquals(1, client.playerController.clicks);
            assertEquals(0, client.playerController.lastSlot);
            assertEquals(7, client.playerController.lastWindow);
        } finally {
            chest.setEnabled(wasEnabled);
            if (added) root.modules().unregister("chest_stealer");
        }
    }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "fPlayer", field(Client.class, "thePlayer"));
        set(bridge, "fWorld", field(Client.class, "theWorld"));
        set(bridge, "fScreen", field(Client.class, "currentScreen"));
        set(bridge, "fController", field(Client.class, "playerController"));
        set(bridge, "mWindowClick", Controller.class.getDeclaredMethod("windowClick",
                int.class, int.class, int.class, int.class, Player.class));
        set(bridge, "fOpenContainer", field(Player.class, "openContainer"));
        set(bridge, "fPlayerContainer", field(Player.class, "playerContainer"));
        set(bridge, "fWindowId", field(Container.class, "windowId"));
        set(bridge, "fInventory", field(Player.class, "inventory"));
        set(bridge, "stackClass", Stack.class);
        set(bridge, "fStackSize", field(Stack.class, "size"));
        set(bridge, "fItem", field(Stack.class, "item"));
        Method getId = Item.class.getDeclaredMethod("getId", Item.class);
        getId.setAccessible(true);
        set(bridge, "mItemId", getId);
        Method name = Stack.class.getDeclaredMethod("displayName");
        name.setAccessible(true);
        set(bridge, "mDisplayName", name);
        return bridge;
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
