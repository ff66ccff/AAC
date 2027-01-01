package dev.aac.game;

import dev.aac.agent.Hooks;
import dev.aac.core.RootState;
import dev.aac.core.game.GameApi;
import dev.aac.core.modules.XrayModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class XrayBlockCancelTest extends BridgeTestFixture {
    private final RootState root = RootState.get();
    private XrayModule xray;
    private TestGame game;
    private final List<Runnable> cacheCleanup = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        // Lookup only adds entries. Keep any bindings cached before this test.
        for (String name : new String[]{"BLOCK_METHODS", "REGISTRY_METHODS", "UNLOCALIZED_METHODS"}) {
            Map<?, ?> cache = (Map<?, ?>) field(CoreBridge.class, name).get(null);
            Set<?> previous = new HashSet<>(cache.keySet());
            cacheCleanup.add(() -> cache.keySet().retainAll(previous));
        }
        xray = new XrayModule();
        root.modules().register(xray);
        game = new TestGame();
        root.setGameApi(game);
    }

    @AfterEach
    void clearTestBindings() {
        cacheCleanup.forEach(Runnable::run);
    }

    static class Access {
        int reads;
        public State getBlockState(Object neighbor) {
            reads++;
            if (neighbor instanceof String) return new State(new Block((String) neighbor));
            throw new IllegalArgumentException();
        }
    }

    @Test
    void exposesOnlyFacesAgainstFilteredNeighborsAndKeepsOrdinaryOcclusion() throws Exception {
        XrayVisibility rule = new XrayVisibility(Access.class.getMethod("getBlockState", Object.class));
        Access access = new Access();
        assertFalse(rule.test(access, "minecraft:stone"));
        assertEquals(0, access.reads);
        xray.setEnabled(true);
        assertTrue(rule.test(access, "minecraft:stone"));
        assertFalse(rule.test(access, "minecraft:iron_ore"));
        assertFalse(rule.test(access, new Object()));
        assertFalse(rule.test(null, "minecraft:stone"));
        xray.setting("list").setText("stone");
        assertFalse(rule.test(access, "minecraft:stone"));
        assertTrue(rule.test(access, "minecraft:iron_ore"));
        xray.setting("blacklist").setBool(true);
        assertTrue(rule.test(access, "minecraft:stone"));
        xray.setting("show_all").setBool(true);
        assertFalse(rule.test(access, "minecraft:stone"));
        xray.setting("show_all").setBool(false);
        game.inWorld = false;
        assertFalse(rule.test(access, "minecraft:stone"));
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
        root.modules().register(xray);
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new Block("minecraft:dirt"))));
        xray.setEnabled(true);
        game.inWorld = false;
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new Block("minecraft:dirt"))));
    }

    @Test
    void missingPropertiesAndLookupExceptionsFailOpen() {
        xray.setEnabled(true);

        assertFalse(CoreBridge.shouldCancelBlockRender(new Object()));
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new ThrowingRegistryBlock())));
        assertFalse(CoreBridge.shouldCancelBlockRender(new State(new ThrowingLegacyBlock())));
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
    void installedBlockDecisionTracksLiveWorldAndModuleWithoutReinstalling() {
        State dirt = new State(new Block("minecraft:dirt"));
        CoreBridge.install(null);
        assertFalse(Hooks.blockCancel(dirt));
        xray.setEnabled(true);
        assertTrue(Hooks.blockCancel(dirt));
        assertFalse(Hooks.blockCancel(null));
        assertFalse(Hooks.blockCancel(new NullBlockState()));
        assertFalse(Hooks.blockCancel(new BrokenState()));
        assertFalse(Hooks.blockCancel(new State(new Block("minecraft:diamond_ore"))));
        xray.setting("show_all").setBool(true);
        assertFalse(Hooks.blockCancel(dirt));
        xray.setting("show_all").setBool(false);
        root.setGameApi(null);
        assertFalse(Hooks.blockCancel(dirt));
        root.setGameApi(game);
        assertTrue(Hooks.blockCancel(dirt));
        root.modules().unregister("xray");
        assertFalse(Hooks.blockCancel(dirt));
    }

    @Test
    void registryIdWinsOverLegacyNameAndUnusableIdsFallBackPerInstance() {
        class DualName {
            final String registry;
            final String legacy;
            DualName(String registry, String legacy) {
                this.registry = registry;
                this.legacy = legacy;
            }
            String getRegistryName() { return registry; }
            String getUnlocalizedName() { return legacy; }
        }
        xray.setEnabled(true);
        CoreBridge.install(null);
        assertTrue(Hooks.blockCancel(new State(new DualName("example:diamond_ore", "tile.oreDiamond"))));
        assertFalse(Hooks.blockCancel(new State(new DualName(" MINECRAFT:Diamond Ore ", "tile.stone"))));
        assertTrue(Hooks.blockCancel(new State(new DualName("diamond_ore", "tile.stone"))));
        assertFalse(Hooks.blockCancel(new State(new DualName(null, "tile.oreGold"))));
        assertTrue(Hooks.blockCancel(new State(new DualName(null, "tile.dirt"))));
        assertFalse(Hooks.blockCancel(new State(new DualName(null, null))));
    }

    @Test
    @SuppressWarnings("unchecked")
    void installWithNullPublishesFunctionOnlyWhenPropertyIsAbsent() throws Exception {
        CoreBridge.install(null);
        Object value = System.getProperties().get("aac.blockCancel");
        assertTrue(value instanceof Function);
        assertFalse(((Function<Object, Boolean>) value).apply(null));
        Function<Object, Boolean> sentinel = state -> Boolean.TRUE;
        System.getProperties().put("aac.blockCancel", sentinel);
        field(CoreBridge.class, "installed").setBoolean(null, false);
        CoreBridge.install(null);
        assertSame(sentinel, System.getProperties().get("aac.blockCancel"));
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
    public static final class ThrowingRegistryBlock {
        public String getRegistryName() { throw new IllegalStateException("broken registry name"); }
        public String getUnlocalizedName() { throw new IllegalStateException("broken unlocalized name"); }
    }
    public static final class ThrowingLegacyBlock {
        public String getUnlocalizedName() { throw new IllegalStateException("broken unlocalized name"); }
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
}
