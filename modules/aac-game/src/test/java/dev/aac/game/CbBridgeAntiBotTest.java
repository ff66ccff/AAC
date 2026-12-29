package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.AntiBotModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CbBridgeAntiBotTest extends BridgeTestFixture {
    private final AntiBotModule module = new AntiBotModule();
    private final CbBridge bridge = new CbBridge();

    @BeforeEach
    void setUp() throws Exception {
        RootState.get().modules().register(module);
        module.setEnabled(true);
        FakeMc mc = new FakeMc();
        mc.player = new Object();
        mc.world = new Object();
        set(bridge, "minecraft", mc);
        set(bridge, "fPlayer", FakeMc.class.getDeclaredField("player"));
        set(bridge, "fWorld", FakeMc.class.getDeclaredField("world"));
    }

    @Test
    void nullAndEmptyCandidatesAreSafeAndModuleNullKeepsAll() {
        assertTrue(CbBridge.filterBotTargets(module, bridge, null).isEmpty());
        assertTrue(CbBridge.filterBotTargets(module, bridge, Collections.emptyList()).isEmpty());
        List<CbBridge.CbBotPlayer> candidates = Arrays.asList(
                new CbBridge.CbBotPlayer(target("Bad Name!")),
                new CbBridge.CbBotPlayer(target("Alex_42")));
        assertEquals(Arrays.asList("Bad Name!", "Alex_42"),
                names(CbBridge.filterBotTargets(null, bridge, candidates)));
        module.setEnabled(false);
        assertEquals(Arrays.asList("Bad Name!", "Alex_42"),
                names(CbBridge.filterBotTargets(module, bridge, candidates)));
    }

    @Test
    void hypixelFiltersInvalidNamesYoungTicksAndMissingPing() {
        CbBridge.CbBotPlayer valid = player("Alex_42");
        CbBridge.CbBotPlayer invalid = player("Bad Name");
        CbBridge.CbBotPlayer young = player("Young");
        young.ticks = 9;
        CbBridge.CbBotPlayer noPing = player("NoPing");
        noPing.ping = false;
        List<CbBridge.CbBotPlayer> all = Arrays.asList(valid, invalid, young, noPing);
        assertEquals(Collections.singletonList("Alex_42"),
                names(CbBridge.filterBotTargets(module, bridge, all)));
        module.setting("mode").setMode("HYPIXEL_2");
        assertEquals(Collections.singletonList("Alex_42"),
                names(CbBridge.filterBotTargets(module, bridge, all)));
    }

    @Test
    void hypixel2UsesArmorAndConflictingDuplicateUuids() {
        CbBridge.CbBotPlayer bare = player("Bare");
        bare.armor = false;
        CbBridge.CbBotPlayer first = player("Twin");
        first.uuid = new UUID(0, 1);
        CbBridge.CbBotPlayer second = player("Twin");
        second.uuid = new UUID(0, 2);
        CbBridge.CbBotPlayer unknown = player("Twin");
        CbBridge.CbBotPlayer sameUuid = player("Same");
        sameUuid.uuid = new UUID(0, 3);
        CbBridge.CbBotPlayer sameCopy = player("Same");
        sameCopy.uuid = new UUID(0, 3);
        module.setting("mode").setMode("HYPIXEL_2");
        assertEquals(Arrays.asList("Twin", "Same", "Same"),
                names(CbBridge.filterBotTargets(module, bridge,
                        Arrays.asList(bare, first, second, unknown, sameUuid, sameCopy))));
    }

    @Test
    void customUsesConfiguredTicksAndGroundFact() {
        module.setting("mode").setMode("CUSTOM");
        module.setting("ticks").setNumber(25);
        CbBridge.CbBotPlayer early = player("Early");
        early.ticks = 24;
        CbBridge.CbBotPlayer ready = player("Ready");
        ready.ticks = 25;
        CbBridge.CbBotPlayer jumping = player("Jumping");
        jumping.ticks = 30;
        jumping.onGround = false;
        List<CbBridge.CbBotPlayer> all = Arrays.asList(early, ready, jumping);
        assertEquals(Arrays.asList("Ready", "Jumping"),
                names(CbBridge.filterBotTargets(module, bridge, all)));
        module.setting("only_ground").setBool(true);
        assertEquals(Collections.singletonList("Ready"),
                names(CbBridge.filterBotTargets(module, bridge, all)));
    }

    @Test
    void safeDefaultsKeepValidPlayersWithMissingObservedFacts() {
        CbBridge.CbBotPlayer unknown = player("Unknown");
        CbBridge.CbBotPlayer nullName = new CbBridge.CbBotPlayer(
                new EspTarget(1, 2, 3, 0.6, 1.8, null, 20, true, 5));
        assertEquals(Arrays.asList("Unknown", null),
                names(CbBridge.filterBotTargets(module, bridge, Arrays.asList(unknown, nullName))));
    }

    @Test
    void espTargetsHonorsEnabledAntiBotModule() throws Exception {
        bindEspFakes();
        assertEquals(Collections.singletonList("Alex_42"), names(bridge.espTargets()));
        module.setEnabled(false);
        assertEquals(Arrays.asList("Bad Name!", "Alex_42"), names(bridge.espTargets()));
    }

    private void bindEspFakes() throws Exception {
        Class<?> entity = Class.forName("IlIIlllIIlIllIIIIlIllIIII");
        Object self = entity.getDeclaredConstructor().newInstance();
        BigDecimalAccess.set(entity, "name", self, "Self");
        Object bad = entity.getDeclaredConstructor().newInstance();
        BigDecimalAccess.set(entity, "name", bad, "Bad Name!");
        Object good = entity.getDeclaredConstructor().newInstance();
        BigDecimalAccess.set(entity, "name", good, "Alex_42");
        Object world = new FakeWorld();
        ((FakeWorld) world).entities = Arrays.asList(self, bad, good);
        FakeMc mc = new FakeMc();
        mc.player = self;
        mc.world = world;

        set(bridge, "minecraft", mc);
        set(bridge, "loader", getClass().getClassLoader());
        set(bridge, "n", CbNames.V_2026_12_3);
        set(bridge, "fPlayer", FakeMc.class.getDeclaredField("player"));
        set(bridge, "fWorld", FakeMc.class.getDeclaredField("world"));
        set(bridge, "fWorldEntities", FakeWorld.class.getDeclaredField("entities"));
        set(bridge, "fPosX", entity.getDeclaredField("x"));
        set(bridge, "fPosY", entity.getDeclaredField("y"));
        set(bridge, "fPosZ", entity.getDeclaredField("z"));
        set(bridge, "fOnGround", entity.getDeclaredField("onGround"));
        Method name = entity.getDeclaredMethod("c_");
        name.setAccessible(true);
        set(bridge, "mGetEntityName", name);
    }

    private static CbBridge.CbBotPlayer player(String name) {
        return new CbBridge.CbBotPlayer(target(name));
    }

    private static EspTarget target(String name) {
        return new EspTarget(1, 2, 3, 0.6, 1.8, name, 20, true, 5);
    }

    private static List<String> names(List<EspTarget> targets) {
        return targets.stream().map(t -> t.name).collect(Collectors.toList());
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = CbBridge.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    static final class FakeMc {
        Object player;
        Object world;
    }

    static final class FakeWorld {
        List<?> entities = Collections.emptyList();
    }

    static final class BigDecimalAccess {
        static void set(Class<?> type, String field, Object target, Object value) throws Exception {
            Field f = type.getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
    }
}
