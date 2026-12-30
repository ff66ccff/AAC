package dev.aac.game;

import dev.aac.core.RootState;
import dev.aac.core.modules.AntiBotModule;
import dev.aac.core.state.ModuleManager;
import dev.aac.game.VanillaBridge.EspPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.AbstractList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static dev.aac.game.VanillaBridge.filterBotTargets;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaBridgeAntiBotTest extends BridgeTestFixture {
    private final ModuleManager modules = RootState.get().modules();
    private final AntiBotModule module = new AntiBotModule();
    private final VanillaBridge bridge = new VanillaBridge();
    private final Client client = new Client();

    @BeforeEach
    void setUp() throws IllegalAccessException {
        modules.register(module);
        module.setEnabled(true);
        // Bind only the HUD inputs, without starting the runtime or loading a profile.
        bind("minecraft", client);
        bind("names", new NameResolver(NameResolver.Mode.NAMED, null));
        bind("fPlayer", VanillaBridge.findField(Client.class, "thePlayer"));
        bind("fWorld", VanillaBridge.findField(Client.class, "theWorld"));
    }

    private void bind(String field, Object value) throws IllegalAccessException {
        VanillaBridge.findField(VanillaBridge.class, field).set(bridge, value);
    }

    @Test
    void renderRequestsRespectRangeAndOnlyIncludeSelfFromDetachedCamera() throws Exception {
        module.setEnabled(false);
        Player other = new Player("Other");
        other.posZ = 12;
        other.armor = 8;
        client.theWorld.playerEntities = Arrays.asList(client.thePlayer, other);
        bind("cameraBound", true);
        bind("mEntityCanSee", Player.class.getDeclaredMethod("sees", Player.class));
        bind("mIsInvisible", Player.class.getDeclaredMethod("invisible"));
        dev.aac.core.modules.PlayerEspModule players = new dev.aac.core.modules.PlayerEspModule();
        dev.aac.core.modules.NametagsModule tags = new dev.aac.core.modules.NametagsModule();
        players.setting("through_walls").setBool(false);
        tags.setting("show_armor").setBool(true);
        tags.setting("show_items").setBool(true);
        RenderRequest request = new RenderRequest(null, players, tags);
        List<EspTarget> targets = bridge.espTargets(request);
        assertEquals(1, targets.size());
        EspTarget target = targets.get(0);
        assertEquals(8, target.armorPoints);
        assertEquals("Sword", target.heldItem);
        assertEquals(34, target.maxHealth);
        assertTrue(target.invisible);
        assertTrue(!target.lineOfSight);
        assertEquals(1, client.thePlayer.sightReads);
        other.posZ = 100;
        assertEquals(-1, bridge.espTargets(request).get(0).armorPoints);
        assertEquals(1, client.thePlayer.sightReads);
        assertEquals(1, other.heldReads);
        bind("cameraMode", 1);
        bind("viewCamZ", -5.0);
        bind("cameraEntity", new Player("Camera"));
        EspTarget local = bridge.espTargets(request).get(0);
        assertTrue(local.self);
        assertEquals(5.0, local.distance);
        assertEquals(1, bridge.espTargets().size());
    }

    @Test
    void nullAndEmptySnapshotsContainNoTargets() {
        assertTrue(filterBotTargets(module, bridge, null).isEmpty());
        assertTrue(filterBotTargets(module, bridge, Collections.emptyList()).isEmpty());
        assertTrue(filterBotTargets(module, bridge, Arrays.asList(null, new EspPlayer(null))).isEmpty());
        assertTrue(bridge.espTargets().isEmpty());
    }

    @Test
    void onlyFlaggedPlayersAreRemovedAndKeptSnapshotsAreUnchanged() {
        EspTarget player = target("Alex_42", true);
        EspTarget invalid = target("Invalid Name", true);
        EspTarget mob = target("Iron Golem", false);
        EspTarget unknown = target(null, true);
        List<EspPlayer> input = Arrays.asList(new EspPlayer(player), new EspPlayer(invalid),
                new EspPlayer(mob), new EspPlayer(unknown));
        List<EspTarget> all = Arrays.asList(player, invalid, mob, unknown);
        assertEquals(all, filterBotTargets(null, bridge, input));
        assertEquals(all, filterBotTargets(module, null, input));
        assertEquals(all, filterBotTargets(module, new VanillaBridge(), input));
        assertEquals(Arrays.asList(player, mob, unknown), filterBotTargets(module, bridge, input));
        module.setEnabled(false);
        assertEquals(all, filterBotTargets(module, bridge, input));
    }

    @Test
    void absentOrDisabledModuleSkipsExtraReadsAndKeepsOriginalTargets() {
        Player suspect = new Player("Bad Name");
        client.theWorld.playerEntities = Arrays.asList(null, client.thePlayer, suspect);
        module.setEnabled(false);
        assertEquals(Collections.singletonList("Bad Name"), names());
        modules.unregister(module.id());
        assertEquals(Collections.singletonList("Bad Name"), names());
        assertEquals(0, suspect.infoReads);
    }

    @Test
    void hypixelUsesObservedAgeAndPingWhilePreservingHudDataAndOrder() {
        Player first = new Player("First");
        first.posX = 3;
        first.posZ = 4;
        first.ticksExisted = 10;
        first.info = new Info(0);
        Player young = new Player("Young");
        young.ticksExisted = 9;
        Player missing = new Player("Missing");
        missing.info = null;
        Player negative = new Player("Negative");
        negative.info = new Info(-1);
        client.theWorld.playerEntities = Arrays.asList(client.thePlayer, first, young, null, missing,
                negative, new Player("Last"));
        List<EspTarget> targets = bridge.espTargets();
        assertEquals(2, targets.size());
        EspTarget kept = targets.get(0);
        assertEquals("First", kept.name);
        assertTrue(kept.player);
        assertEquals(3.0, kept.x);
        assertEquals(4.0, kept.z);
        assertEquals(5.0, kept.distance);
        assertEquals(17.0, kept.health);
        assertEquals("Last", targets.get(1).name);
    }

    @Test
    void hypixel2RequiresArmorAndOnlyFlagsDuplicatesWithDistinctKnownIds() {
        Player bare = new Player("Bare");
        bare.armor = 0;
        Player same = new Player("Same");
        Player copy = new Player("Same");
        copy.uuid = same.uuid;
        Player unknown = new Player("Same");
        unknown.uuid = null;
        client.theWorld.playerEntities = Arrays.asList(new Player("Twin"), same, bare,
                new Player("Twin"), copy, unknown);
        assertEquals(Arrays.asList("Twin", "Same", "Bare", "Twin", "Same", "Same"), names());
        module.setting("mode").setMode("HYPIXEL_2");
        assertEquals(Arrays.asList("Same", "Same", "Same"), names());
    }

    @Test
    void duplicateNamesExcludeOnlyPlayersWithKnownConflictingIds() {
        module.setting("mode").setMode("HYPIXEL_2");
        EspPlayer first = new EspPlayer(target("Twin", true));
        EspPlayer second = new EspPlayer(target("Twin", true));
        EspPlayer unknown = new EspPlayer(target("Twin", true));
        EspPlayer solo = new EspPlayer(target("Solo", true));
        EspPlayer mob = new EspPlayer(target("Solo", false));
        first.uuid = new UUID(0, 1);
        second.uuid = new UUID(0, 2);
        solo.uuid = new UUID(0, 3);
        mob.uuid = new UUID(0, 4);
        List<EspPlayer> players = Arrays.asList(first, unknown, solo, mob, second);
        assertEquals(Arrays.asList(unknown.target, solo.target, mob.target),
                filterBotTargets(module, bridge, players));
    }

    @Test
    void playerNamesAcceptOneToSixteenAsciiWordCharacters() {
        client.theWorld.playerEntities = Arrays.asList(new Player(""), new Player("_"),
                new Player("0123456789Abcd_E"), new Player("0123456789Abcd_EF"),
                new Player("Alex-1"), new Player("Al\u00e9x"));
        assertEquals(Arrays.asList("_", "0123456789Abcd_E"), names());
    }

    @Test
    void customUsesLiveTickAndGroundSettings() {
        module.setting("mode").setMode("CUSTOM");
        module.setting("ticks").setNumber(25);
        Player early = new Player("Early");
        early.ticksExisted = 24;
        Player ready = new Player("Ready");
        ready.ticksExisted = 25;
        ready.info = null;
        Player jumping = new Player("Jumping");
        jumping.onGround = false;
        client.theWorld.playerEntities = Arrays.asList(early, ready, jumping);
        assertEquals(Arrays.asList("Ready", "Jumping"), names());
        module.setting("only_ground").setBool(true);
        assertEquals(Collections.singletonList("Ready"), names());
        assertEquals(0, ready.infoReads);
    }

    @Test
    void interruptedWorldIterationStillFiltersCompletedSnapshots() {
        client.theWorld.playerEntities = new AbstractList<Player>() {
            @Override public int size() { return 3; }
            @Override public Player get(int index) {
                if (index == 0) return new Player("Bad!");
                if (index == 1) return new Player("Ready");
                throw new IllegalStateException("world changed");
            }
        };
        assertEquals(Collections.singletonList("Ready"), names());
    }

    @Test
    void missingMembersAndFailedReadsDoNotHideOtherPlayersOrMaskKnownFacts() {
        Object partial = new Object() {
            String getName() { return "Partial"; }
        };
        Player broken = new Player("Broken") {
            @Override Info getPlayerInfo() { throw new IllegalStateException(); }
        };
        client.theWorld.playerEntities = Arrays.asList(partial, broken, new Player("Bad!"), new Player("Last"));
        module.setting("mode").setMode("HYPIXEL_2");
        assertEquals(Arrays.asList("Partial", "Broken", "Last"), names());
        broken.ticksExisted = 1;
        assertEquals(Arrays.asList("Partial", "Last"), names());
    }

    private List<String> names() {
        return bridge.espTargets().stream().map(t -> t.name).collect(Collectors.toList());
    }

    private static EspTarget target(String name, boolean player) {
        return new EspTarget(1, 2, 3, 0.6, 1.8, name, 20, player, 5);
    }

    private static final class Client {
        final Player thePlayer = new Player("Self");
        final World theWorld = new World();
    }

    private static final class World {
        List<?> playerEntities = Collections.emptyList();
    }

    private static class Player {
        final String name;
        double posX, posY, posZ;
        int ticksExisted = 40;
        boolean onGround = true;
        int armor = 1;
        UUID uuid = UUID.randomUUID();
        Info info = new Info(30);
        int infoReads, sightReads, heldReads;
        boolean invisible() { return true; }
        boolean sees(Player entity) { sightReads++; return false; }
        float getMaxHealth() { return 34; }
        Player getHeldItem() { heldReads++; return this; }
        String getDisplayName() { return "Sword"; }

        Player(String name) { this.name = name; }
        String getName() { return name; }
        float getHealth() { return 17; }
        int getTotalArmorValue() { return armor; }
        UUID getUniqueID() { return uuid; }
        Info getPlayerInfo() { infoReads++; return info; }
    }

    private static final class Info {
        final int ping;
        Info(int ping) { this.ping = ping; }
        int getResponseTime() { return ping; }
    }
}
