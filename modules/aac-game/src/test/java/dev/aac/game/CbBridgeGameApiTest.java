package dev.aac.game;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeGameApiTest {
    static class Item {
    }

    static final class BlockItem extends Item {
    }

    static final class Stack {
        int count = 1;
        Object item;
    }

    static final class Inventory {
        int currentItem;
        Object[] mainInventory = new Object[36];
    }

    static final class Container {
    }

    static final class Screen {
        Container inventorySlots;
    }

    static final class OtherScreen {
        Object unrelated = new Object();
    }

    static final class Player {
        Inventory inventory = new Inventory();
        Object openContainer;
    }

    static final class Controller {
        boolean isHittingBlock;
    }

    static final class Client {
        Player thePlayer = new Player();
        Object theWorld = new Object();
        Screen currentScreen;
        Controller playerController = new Controller();
    }

    private static CbBridge bridge(Client client) throws Exception {
        CbBridge bridge = new CbBridge();
        set(bridge, "minecraft", client);
        set(bridge, "fPlayer", Client.class.getDeclaredField("thePlayer"));
        set(bridge, "fWorld", Client.class.getDeclaredField("theWorld"));
        set(bridge, "fScreen", Client.class.getDeclaredField("currentScreen"));
        set(bridge, "fController", Client.class.getDeclaredField("playerController"));
        set(bridge, "fIsHittingBlock", Controller.class.getDeclaredField("isHittingBlock"));
        set(bridge, "fOpenContainer", Player.class.getDeclaredField("openContainer"));
        set(bridge, "fInventory", Player.class.getDeclaredField("inventory"));
        set(bridge, "fCurrentItem", Inventory.class.getDeclaredField("currentItem"));
        set(bridge, "fMainInventory", Inventory.class.getDeclaredField("mainInventory"));
        set(bridge, "fStackSize", Stack.class.getDeclaredField("count"));
        set(bridge, "fItem", Stack.class.getDeclaredField("item"));
        set(bridge, "blockItemClass", BlockItem.class);
        return bridge;
    }

    @Test
    void holdingBlockChecksHeldItemTypeAndStackCount() throws Exception {
        Client client = new Client();
        CbBridge bridge = bridge(client);
        Stack stack = new Stack();
        client.thePlayer.inventory.mainInventory[2] = stack;
        client.thePlayer.inventory.currentItem = 2;
        assertFalse(bridge.holdingBlock());

        stack.item = new Item();
        assertFalse(bridge.holdingBlock());

        stack.item = new BlockItem();
        assertTrue(bridge.holdingBlock());

        stack.count = 0;
        assertFalse(bridge.holdingBlock());
    }

    @Test
    void breakingBlockReadsControllerFlag() throws Exception {
        Client client = new Client();
        CbBridge bridge = bridge(client);
        assertFalse(bridge.breakingBlock());
        client.playerController.isHittingBlock = true;
        assertTrue(bridge.breakingBlock());
    }

    @Test
    void containerOpenMatchesCurrentScreenContainer() throws Exception {
        Client client = new Client();
        CbBridge bridge = bridge(client);
        assertFalse(bridge.containerOpen());

        Container container = new Container();
        client.thePlayer.openContainer = container;
        client.currentScreen = new Screen();
        assertFalse(bridge.containerOpen());

        client.currentScreen.inventorySlots = container;
        assertTrue(bridge.containerOpen());

        Container other = new Container();
        client.currentScreen.inventorySlots = other;
        assertFalse(bridge.containerOpen());

        client.currentScreen = null;
        assertFalse(bridge.containerOpen());
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }
}
