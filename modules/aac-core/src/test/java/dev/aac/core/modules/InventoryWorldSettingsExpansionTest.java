package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.inventory.InventoryCleanerModel.Entry;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers newly exposed inventory and world module parameters. */
class InventoryWorldSettingsExpansionTest {
    private final FakeGame game = new FakeGame();

    @Test
    void autoArmorHonorsThresholdBlacklistChanceAndAccessors() {
        AutoArmorModule module = new AutoArmorModule();
        module.setEnabled(true);
        module.setting("durability_threshold").setNumber(60.0);
        assertFalse(module.shouldEquip("Helmet", 0, 3, 5, 10, false, 2, 5, 10, false, game));
        module.setting("durability_threshold").setNumber(50.0);
        assertTrue(module.shouldEquip("Helmet", 0, 3, 5, 10, false, 2, 5, 10, false, game));

        AutoArmorModule blacklisted = new AutoArmorModule();
        blacklisted.setEnabled(true);
        blacklisted.setting("blacklist").setText("diamond, netherite");
        assertFalse(blacklisted.shouldEquip("Diamond Helmet", 2, 3, 10, 10, false,
                2, 10, 10, false, game));
        assertFalse(blacklisted.preferEnchanted());
        assertFalse(blacklisted.equipBeforeDamage());
        assertFalse(blacklisted.swapBack());
        assertTrue(blacklisted.onlyInventory());

        AutoArmorModule chance = new AutoArmorModule();
        chance.setEnabled(true);
        chance.setRngForTests(new Rng(3L));
        chance.setting("chance").setNumber(0.0);
        assertFalse(chance.shouldSwap(20.0, 10.0, game));
        chance.setting("chance").setNumber(100.0);
        assertTrue(chance.shouldSwap(20.0, 10.0, game));
    }

    @Test
    void autoToolHonorsThresholdChanceAndAccessors() {
        AutoToolModule module = new AutoToolModule();
        module.setEnabled(true);
        int[] tiers = new int[] {3, 3};
        int[] durability = new int[] {50, 100};
        assertEquals(1, module.bestSlot(tiers, durability, 0, 1));
        module.setting("durability_threshold").setNumber(120.0);
        assertEquals(0, module.bestSlot(tiers, durability, 0, 1));

        AutoToolModule chance = new AutoToolModule();
        chance.setEnabled(true);
        chance.setRngForTests(new Rng(4L));
        chance.setting("chance").setNumber(0.0);
        assertFalse(chance.shouldSwitch(2, 0, game));
        chance.setting("chance").setNumber(100.0);
        assertTrue(chance.shouldSwitch(2, 0, game));
        assertFalse(chance.swapBack());
        assertFalse(chance.checkInventory());
        assertFalse(chance.preferEfficiency());
        assertFalse(chance.preferSilkTouch());
        assertFalse(chance.preferFortune());
        assertEquals("pickaxe,axe,shovel,shears,sword", chance.toolTypes());
    }

    @Test
    void throwPotHonorsMinimumsHurtGateAndAccessors() {
        ThrowPotModule module = new ThrowPotModule();
        module.setEnabled(true);
        module.setRngForTests(new Rng(5L));
        module.setting("delay").setNumber(0.0);
        module.setting("min_health").setNumber(5.0);
        assertFalse(module.shouldThrow(5.0f, 1, game));
        assertTrue(module.shouldThrow(6.0f, 1, game));
        module.setting("min_potions").setNumber(2.0);
        assertFalse(module.shouldThrow(10.0f, 1, game));
        module.setting("min_potions").setNumber(1.0);
        module.setting("only_when_hurt").setBool(true);
        assertFalse(module.shouldThrow(10.0f, 1, game));
        game.hurtTime = 5;
        assertTrue(module.shouldThrow(10.0f, 1, game));
        assertEquals("HOTBAR", module.swapMode());
        module.setting("swap_mode").setMode("OFFHAND");
        assertEquals("OFFHAND", module.swapMode());
        assertEquals("healing,regeneration,instant_health", module.potionFilter());
        assertTrue(module.allowInventory());
    }

    @Test
    void autoHealHonorsFallbackMinCountChanceAndAccessors() {
        AutoHealModule module = new AutoHealModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setRngForTests(new Rng(6L));
        module.setting("min_count").setNumber(2.0);
        assertFalse(module.shouldHeal(10.0f, 1, 3, game));
        module.setting("allow_fallback").setBool(true);
        assertTrue(module.shouldHeal(10.0f, 1, 3, game));
        module.setting("min_health").setNumber(11.0);
        assertFalse(module.shouldHeal(10.0f, 1, 3, game));
        module.setting("min_health").setNumber(0.0);
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldHeal(10.0f, 1, 3, game));
        assertTrue(module.allowFallback());
        assertTrue(module.swapToHotbar());
        assertTrue(module.allowInventory());
    }

    @Test
    void autoTotemHonorsMinTotemsChanceAndAccessors() {
        AutoTotemModule module = new AutoTotemModule();
        module.setEnabled(true);
        module.setting("mode").setMode("ALWAYS");
        module.setting("delay").setNumber(0.0);
        module.setRngForTests(new Rng(7L));
        module.setting("min_totems").setNumber(2.0);
        assertFalse(module.shouldEquipTotem(20.0f, 1, false, game));
        assertTrue(module.shouldEquipTotem(20.0f, 2, false, game));
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldEquipTotem(20.0f, 2, false, game));
        assertEquals("SWAP", module.swapMode());
        module.setting("swap_mode").setMode("PICKUP");
        assertEquals("PICKUP", module.swapMode());
        assertFalse(module.swapBack());
        assertTrue(module.allowInventory());
        assertFalse(module.predictFall());
    }

    @Test
    void autoEatHonorsHoldingMinHungerAndAccessors() {
        AutoEatModule module = new AutoEatModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setting("only_when_holding").setBool(true);
        assertFalse(module.shouldEat(10, 1, false, game));
        assertTrue(module.shouldEat(10, 1, true, game));
        module.setting("only_when_holding").setBool(false);
        module.setting("min_hunger").setNumber(5.0);
        assertFalse(module.shouldEat(5, 1, true, game));
        assertTrue(module.shouldEat(6, 1, true, game));
        assertEquals("", module.foodFilter());
        assertTrue(module.allowInventory());
        assertFalse(module.refillFromInventory());
        assertFalse(module.preferSaturated());
    }

    @Test
    void chestStealerHonorsMinValueAndAccessors() {
        ChestStealerModule module = new ChestStealerModule();
        module.setEnabled(true);
        module.setRngForTests(new Rng(8L));
        assertEquals(0, module.nextSlot(new int[] {10, 20}, 0, game));
        module.onWorldLeave(game);
        module.setting("min_value").setNumber(15.0);
        assertEquals(1, module.nextSlot(new int[] {10, 20}, 0, game));
        assertEquals("", module.itemFilter());
        assertTrue(module.onlyChests());
        assertFalse(module.enderChest());
        assertTrue(module.autoClose());
        assertEquals(4.5, module.containerRange(), 1.0e-9);
    }

    @Test
    void refillHonorsChanceAndAccessors() {
        RefillModule module = new RefillModule();
        module.setEnabled(true);
        module.setRngForTests(new Rng(9L));
        module.setting("chance").setNumber(0.0);
        assertFalse(module.shouldRefill(0, game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.shouldRefill(0, game));
        assertEquals("", module.itemFilter());
        assertEquals("", module.blacklist());
        assertTrue(module.swapBack());
        assertTrue(module.preferFullStacks());
        assertFalse(module.includeOffhand());
        assertFalse(module.autoSort());
    }

    @Test
    void autoGapHonorsMinHealthHurtGateAndAccessors() {
        AutoGapModule module = new AutoGapModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setting("min_health").setNumber(5.0);
        assertFalse(module.shouldEat(5.0f, 1, game));
        assertTrue(module.shouldEat(5.5f, 1, game));
        module.setting("only_when_hurt").setBool(true);
        assertFalse(module.shouldEat(5.5f, 1, game));
        game.hurtTime = 2;
        assertTrue(module.shouldEat(5.5f, 1, game));
        assertEquals("", module.gappleFilter());
        assertTrue(module.allowInventory());
        assertFalse(module.refillFromInventory());
        assertTrue(module.swapToHotbar());
    }

    @Test
    void inventoryCleanerHonorsKeepFiltersAndBlacklist() {
        List<Entry> entries = Arrays.asList(
                new Entry(1, "Diamond_Sword", 1, false, false),
                new Entry(2, "Diamond_Sword", 1, false, false),
                new Entry(3, "Iron_Helmet", 1, false, false),
                new Entry(4, "Iron_Helmet", 1, false, false),
                new Entry(5, "Stone", 64, false, false),
                new Entry(6, "Stone", 32, false, false));
        InventoryCleanerModule module = cleaner();
        assertEquals("[2, 4, 6]", Arrays.toString(module.slotsToDrop(entries)));
        module.setting("keep_valuable").setBool(true);
        assertEquals("[4, 6]", Arrays.toString(module.slotsToDrop(entries)));
        module.setting("keep_armor").setBool(true);
        assertEquals("[6]", Arrays.toString(module.slotsToDrop(entries)));
        module.setting("keep_blocks").setBool(true);
        assertEquals("[]", Arrays.toString(module.slotsToDrop(entries)));

        InventoryCleanerModule forced = cleaner();
        forced.setting("blacklist").setText("stone");
        assertEquals("[6]", Arrays.toString(forced.slotsToDrop(entries)));
        forced.setting("blacklist").setText("");
        forced.setting("whitelist").setText("diamond");
        assertEquals("[4, 6]", Arrays.toString(forced.slotsToDrop(entries)));
        assertEquals("NONE", forced.sortMode());
        forced.setting("sort_mode").setMode("COUNT");
        assertEquals("COUNT", forced.sortMode());
    }

    @Test
    void armorSwitchHonorsLowHealthGateMinGainAndAccessors() {
        ArmorSwitchModule module = new ArmorSwitchModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setting("only_while_low").setBool(true);
        game.health = 20.0f;
        assertFalse(module.shouldSwitch(10, 50, true, game));
        game.health = 5.0f;
        assertTrue(module.shouldSwitch(10, 50, true, game));

        ArmorSwitchModule gain = new ArmorSwitchModule();
        gain.setEnabled(true);
        gain.setting("delay").setNumber(0.0);
        gain.setting("min_gain").setNumber(20.0);
        assertFalse(gain.shouldSwitch(10, 25, true, game));
        assertTrue(gain.shouldSwitch(10, 35, true, game));
        assertFalse(gain.preferProtection());
        assertFalse(gain.equipBeforeDamage());
        assertFalse(gain.swapBack());
        assertTrue(gain.onlyInventory());
    }

    @Test
    void throwDebuffHonorsRangePotionTypesAndAccessors() {
        ThrowDebuffModule module = new ThrowDebuffModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setting("range").setNumber(20.0);
        assertTrue(module.shouldThrow("poison", 15.0, 20.0, false, game));
        module.setting("min_range").setNumber(6.0);
        assertFalse(module.shouldThrow("poison", 5.0, 20.0, false, game));
        assertTrue(module.shouldThrow("poison", 6.5, 20.0, false, game));
        module.setting("potion_types").setText("harming");
        assertFalse(module.shouldThrow("poison", 7.0, 20.0, false, game));
        assertTrue(module.shouldThrow("harming", 7.0, 20.0, false, game));
        assertEquals("harming", module.potionTypes());
        assertFalse(module.onlyWhenHolding());
        assertTrue(module.swapToHotbar());
        assertTrue(module.allowInventory());
    }

    @Test
    void autoItemHonorsMinHealthHurtGateAndAccessors() {
        AutoItemModule module = new AutoItemModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        module.setRngForTests(new Rng(10L));
        module.setting("min_health").setNumber(5.0);
        assertFalse(module.shouldUse(null, 5.0, true, game));
        assertTrue(module.shouldUse(null, 6.0, true, game));
        module.setting("only_when_hurt").setBool(true);
        assertFalse(module.shouldUse(null, 6.0, true, game));
        game.hurtTime = 1;
        assertTrue(module.shouldUse(null, 6.0, true, game));
        assertEquals("", module.fallbackItem());
        assertEquals("HOTBAR", module.useMode());
        module.setting("use_mode").setMode("OFFHAND");
        assertEquals("OFFHAND", module.useMode());
        assertTrue(module.allowInventory());
    }

    @Test
    void inventoryManagerHonorsDurabilityWhitelistExtraJunkAndAccessors() {
        InventoryManagerModule module = new InventoryManagerModule();
        module.setEnabled(true);
        module.setting("min_durability").setNumber(50.0);
        assertFalse(module.shouldDrop("feather", 1, 40.0));
        assertTrue(module.shouldDrop("feather", 1, 50.0));
        module.setting("whitelist").setText("feather");
        assertFalse(module.shouldDrop("feather", 1, 50.0));
        module.setting("whitelist").setText("");
        module.setting("extra_junk").setText("boots");
        assertFalse(module.shouldDrop("leather_boots", 1, -1));
        module.setting("keep_armor").setBool(false);
        assertTrue(module.shouldDrop("leather_boots", 1, -1));
        assertEquals("NAME", module.sortMode());
        module.setting("sort_mode").setMode("CATEGORY");
        assertEquals("CATEGORY", module.sortMode());
        assertEquals("boots", module.extraJunk());
    }

    @Test
    void chatSpammerHonorsPrefixStartDelayAndAccessors() {
        ChatSpammerModule module = new ChatSpammerModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.5);
        module.setting("lines").setText("hi");
        module.setting("prefix").setText("[A] ");
        module.setting("start_delay").setNumber(1.0);
        assertEquals(null, module.nextMessage(0L));
        assertEquals(null, module.nextMessage(1_000_000_000L));
        assertEquals("[A] hi", module.nextMessage(1_500_000_000L));
        assertTrue(module.setting("prefix").isVisible());
        assertFalse(module.sendOnJoin());
        assertFalse(module.sendOnDeath());
        module.setting("on_join").setBool(true);
        assertTrue(module.sendOnJoin());
        module.setting("on_death").setBool(true);
        assertTrue(module.sendOnDeath());
    }

    @Test
    void fastPlaceHonorsChanceAndAccessors() {
        FastPlaceModule module = new FastPlaceModule();
        module.setEnabled(true);
        module.setRngForTests(new Rng(11L));
        module.setting("chance").setNumber(0.0);
        assertFalse(module.canPlace(game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.canPlace(game));
        assertTrue(module.blocksOnly());
        assertFalse(module.onlyWhileHolding());
        assertEquals("", module.itemFilter());
        assertEquals(0.0, module.minHoldTime(), 1.0e-9);
        assertEquals("BOTH", module.applyTo());
        assertFalse(module.pitchCheck());
        assertEquals(0.0, module.startDelayValue(), 1.0e-9);
    }

    @Test
    void fastBreakHonorsChanceAndAccessors() {
        FastBreakModule module = new FastBreakModule();
        module.setEnabled(true);
        module.setRngForTests(new Rng(12L));
        module.setting("chance").setNumber(0.0);
        assertFalse(module.canMine(game));
        module.setting("chance").setNumber(100.0);
        assertTrue(module.canMine(game));
        assertFalse(module.onlyWhileMining());
        assertFalse(module.onlyWhileHolding());
        assertEquals("", module.toolFilter());
        assertEquals("", module.blockFilter());
        assertEquals(0.8, module.breakDamage(), 1.0e-9);
        assertEquals(0, module.startDelayTicks());
    }

    @Test
    void timeChangerExposesConditionAndAccessors() {
        TimeChangerModule module = new TimeChangerModule();
        module.setEnabled(true);
        assertTrue(module.onlyInWorld());
        assertTrue(module.clientOnly());
        assertFalse(module.onlyWhileRaining());
        assertEquals(0.0, module.timeSpeed(), 1.0e-9);
        assertEquals("NONE", module.condition());
        module.setting("condition").setMode("RAINING");
        assertEquals("RAINING", module.condition());
        assertTrue(module.restoreOnDisable());
        assertEquals(1000, module.worldTime());
    }

    @Test
    void weatherChangerHonorsRainIntensityAndAccessors() {
        WeatherChangerModule module = new WeatherChangerModule();
        module.setEnabled(true);
        module.setting("mode").setMode("RAIN");
        assertEquals(10, module.rainStrength());
        module.setting("rain_intensity").setNumber(4.0);
        assertEquals(4, module.rainStrength());
        assertTrue(module.onlyInWorld());
        assertTrue(module.clientOnly());
        assertTrue(module.restoreOnDisable());
        assertTrue(module.showParticles());
        assertTrue(module.playSound());
        assertFalse(module.smoothTransition());
    }

    @Test
    void autoRespawnHonorsOneShotAndAccessors() {
        AutoRespawnModule module = new AutoRespawnModule();
        module.setEnabled(true);
        module.setting("one_shot").setBool(true);
        game.ticks = 5L;
        assertTrue(module.shouldRespawn(true, 0L, game));
        assertFalse(module.shouldRespawn(true, 0L, game));
        assertTrue(module.onlyWhenDead());
        assertFalse(module.autoRejoin());
        assertEquals(0.0, module.rejoinDelay(), 1.0e-9);
        assertTrue(module.closeScreen());
    }

    @Test
    void autoReconnectHonorsMaxAttemptsAndAccessors() {
        AutoReconnectModule module = new AutoReconnectModule();
        module.setEnabled(true);
        module.setting("max_attempts").setNumber(1.0);
        assertTrue(module.shouldReconnect(true, true, 1_000_000_000L));
        assertFalse(module.shouldReconnect(true, true, 5_000_000_000L));
        module.onReconnected();
        assertTrue(module.shouldReconnect(true, true, 6_000_000_000L));
        assertFalse(module.onlyTimeout());
        assertFalse(module.notifyOnRetry());
        assertFalse(module.playSound());
        assertEquals("", module.onJoinCommand());
    }

    @Test
    void panicExposesFadeAndEmergencySettings() {
        PanicModule module = new PanicModule();
        assertEquals(0.3, module.fadeSeconds(), 1.0e-9);
        assertTrue(module.hideModules());
        assertFalse(module.restoreModules());
        assertEquals(-1, module.emergencyKey());
        module.setting("emergency_keys").setKey(42);
        assertEquals(42, module.emergencyKey());
        assertTrue(module.closeScreen());
    }

    @Test
    void misplaceHonorsSupportRequirementMinDistanceAndAccessors() {
        MisplaceModule module = new MisplaceModule();
        module.setEnabled(true);
        module.setting("place_delay").setNumber(0.0);
        assertFalse(module.shouldPlace(true, true, 2.0, false, 0L, game));
        module.setting("support_required").setBool(false);
        assertTrue(module.shouldPlace(true, true, 2.0, false, 0L, game));
        module.setting("min_distance").setNumber(3.0);
        assertFalse(module.shouldPlace(true, true, 2.0, true, 0L, game));
        assertTrue(module.shouldPlace(true, true, 3.5, true, 0L, game));
        assertFalse(module.onlyWhileSneaking());
        assertTrue(module.rotate());
        assertTrue(module.swapBack());
        assertEquals("", module.itemFilter());
    }

    private static InventoryCleanerModule cleaner() {
        InventoryCleanerModule module = new InventoryCleanerModule();
        module.setEnabled(true);
        module.setting("delay").setNumber(0.0);
        return module;
    }
}
