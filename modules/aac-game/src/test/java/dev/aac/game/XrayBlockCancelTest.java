package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.core.modules.XrayModule;
import dev.aac.core.state.AacModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class XrayBlockCancelTest {
    private final RootState root = RootState.get();
    private AacModule previousModule;
    private GameApi previousGame;
    private XrayModule xray;
    private TestGame game;
    private Object previousProperty;

    @BeforeEach
    void setUp() {
        previousModule = root.modules().unregister("xray");
        previousGame = root.game();
        xray = new XrayModule();
        root.register(xray);
        game = new TestGame();
        root.setGameApi(game);
        previousProperty = System.getProperties().get("aac.blockCancel");
    }

    @AfterEach
    void tearDown() {
        root.modules().unregister("xray");
        if (previousModule != null) root.register(previousModule);
        root.setGameApi(previousGame);
        if (previousProperty == null) System.getProperties().remove("aac.blockCancel");
        else System.getProperties().put("aac.blockCancel", previousProperty);
    }

    @Test
    void nullAndBrokenStatesFailOpen() {
        xray.setEnabled(true);
        assertFalse(CoreBridge.shouldCancelBlockRender(null));
        assertFalse(CoreBridge.shouldCancelBlockRender(new BrokenState()));
        assertFalse(CoreBridge.shouldCancelBlockRender(new NullBlockState()));
    }

    @Test
    void missingOrDisabledModuleAndNoWorldDoNotCancel() {
        root.modules().unregister("xray");
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new Block("minecraft:dirt"))));
        root.register(xray);
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new Block("minecraft:dirt"))));
        xray.setEnabled(true);
        game.inWorld = false;
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new Block("minecraft:dirt"))));
    }

    @Test
    void whitelistBlockRemainsVisibleAndOtherResolvedBlockIsCancelled() {
        xray.setEnabled(true);
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new Block("minecraft:diamond_ore"))));
        assertTrue(CoreBridge.shouldCancelBlockRender(new State(new Block("minecraft:dirt"))));
    }

    @Test
    void showAllDisablesFilteringAndLegacyUnlocalizedOreNameIsRecognized() {
        xray.setEnabled(true);
        xray.setting("show_all").setBool(true);
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new LegacyBlock("tile.oreDiamond"))));
        xray.setting("show_all").setBool(false);
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new LegacyBlock("tile.oreDiamond"))));
        assertTrue(CoreBridge.shouldCancelBlockRender(new State(new LegacyBlock("tile.stone"))));
    }

    @Test
    void installPublishesFunctionOnlyWhenPropertyIsAbsent() throws Exception {
        System.getProperties().remove("aac.blockCancel");
        CoreBridge.setAdapter(new TestAdapter());
        Field installed = CoreBridge.class.getDeclaredField("installed");
        installed.setAccessible(true);
        installed.setBoolean(null, false);
        CoreBridge.install(new Object());
        Object value = System.getProperties().get("aac.blockCancel");
        assertTrue(value instanceof Function);
        assertFalse(((Function<Object, Boolean>) value).apply(null));
        Function<Object, Boolean> sentinel = state -> Boolean.TRUE;
        System.getProperties().put("aac.blockCancel", sentinel);
        installed.setBoolean(null, false);
        CoreBridge.install(new Object());
        assertSame(sentinel, System.getProperties().get("aac.blockCancel"));
        CoreBridge.setAdapter(null);
    }

    public static final class State {
        private final Object block;
        State(Object block) { this.block = block; }
        public Object getBlock() { return block; }
    }
    public static final class Block {
        private final String id;
        Block(String id) { this.id = id; }
        public String getRegistryName() { return id; }
    }
    public static final class LegacyBlock {
        private final String name;
        LegacyBlock(String name) { this.name = name; }
        public String getUnlocalizedName() { return name; }
    }
    public static final class BrokenState {
        public Object getBlock() { throw new IllegalStateException("broken state"); }
    }
    public static final class NullBlockState {
        public Object getBlock() { return null; }
    }
    private static final class TestGame implements GameApi {
        boolean inWorld = true;
        public boolean inGame() { return inWorld; }
        public boolean inWorld() { return inWorld; }
        public double playerX() { return 0; } public double playerY() { return 0; } public double playerZ() { return 0; }
        public float yaw() { return 0; } public float pitch() { return 0; }
        public void setYaw(float v) {} public void setPitch(float v) {}
        public float playerHealth() { return 20; } public int playerHurtTime() { return 0; }
        public boolean isSprinting() { return false; } public void setSprinting(boolean v) {}
        public boolean attackKeyDown() { return false; } public boolean useKeyDown() { return false; }
        public boolean forwardKeyDown() { return false; } public boolean jumpKeyDown() { return false; }
        public void leftClick() {} public void rightClick() {} public int fps() { return 60; }
        public long tickCount() { return 0; } public void chat(String text) {} public void notify(String text) {}
    }
    private static final class TestAdapter implements CoreBridge.Adapter {
        public void install(Object minecraft) {} public void tick(Object minecraft) {}
    }
}
