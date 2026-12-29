package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Factory and registry entry point for AAC's built-in assist modules. Modules are listed in a
 * stable order: combat first, then movement, render, inventory, world and HUD modules.
 */
public final class Modules {
    private Modules() {
    }

    /** Creates fresh instances of every built-in module in stable display order. */
    public static List<AacModule> createAll() {
        List<AacModule> list = new ArrayList<AacModule>();
        // Combat
        list.add(new AimAssistModule());
        list.add(new AutoClickerModule());
        list.add(new HitSelectModule());
        list.add(new WTapModule());
        list.add(new VelocityModule());
        list.add(new NoHitDelayModule());
        list.add(new ReachModule());
        list.add(new RightClickerModule());
        list.add(new TriggerBotModule());
        list.add(new AntiBotModule());
        list.add(new AntiFireballModule());
        list.add(new BacktrackModule());
        list.add(new LagRangeModule());
        list.add(new JumpResetModule());
        list.add(new AutoBlockModule());
        list.add(new SprintResetModule());
        list.add(new AutoWeaponModule());
        list.add(new SilentAuraModule());
        // Movement
        list.add(new SprintModule());
        list.add(new StrafeModule());
        list.add(new NoJumpDelayModule());
        list.add(new FakeLagModule());
        list.add(new BridgeAssistModule());
        list.add(new ScaffoldModule());
        list.add(new AntiAfkModule());
        list.add(new AutoPearlModule());
        list.add(new BlockInModule());
        list.add(new TimerModule());
        list.add(new NoSlowModule());
        list.add(new AntiVoidModule());
        list.add(new NoFallModule());
        list.add(new SafeWalkModule());
        list.add(new BlinkModule());
        list.add(new MLGModule());
        // Render
        list.add(new FullbrightModule());
        list.add(new EspTracersModule());
        list.add(new HitboxesModule());
        list.add(new PitchLockModule());
        list.add(new ChamsModule());
        list.add(new XrayModule());
        list.add(new StorageEspModule());
        list.add(new ItemEspModule());
        list.add(new BedPlatesModule());
        list.add(new TrajectoriesModule());
        list.add(new FreeLookModule());
        list.add(new NametagsModule());
        list.add(new ClearWaterModule());
        list.add(new BlockOverlayModule());
        list.add(new HitColorModule());
        list.add(new InventoryBlurModule());
        list.add(new PlayerEspModule());
        list.add(new BlockEspModule());
        list.add(new CapeModule());
        list.add(new SearchModule());
        list.add(new AntiDebuffModule());
        list.add(new FreeCamModule());
        list.add(new ProjectilesModule());
        list.add(new SpawnerFinderModule());
        list.add(new RearviewModule());
        // Inventory
        list.add(new AutoArmorModule());
        list.add(new AutoToolModule());
        list.add(new ThrowPotModule());
        list.add(new AutoHealModule());
        list.add(new AutoTotemModule());
        list.add(new AutoEatModule());
        list.add(new ChestStealerModule());
        list.add(new RefillModule());
        list.add(new AutoGapModule());
        list.add(new InventoryCleanerModule());
        list.add(new ArmorSwitchModule());
        list.add(new ThrowDebuffModule());
        list.add(new AutoItemModule());
        list.add(new InventoryManagerModule());
        // World
        list.add(new ChatSpammerModule());
        list.add(new FastPlaceModule());
        list.add(new FastBreakModule());
        list.add(new TimeChangerModule());
        list.add(new WeatherChangerModule());
        list.add(new AutoRespawnModule());
        list.add(new AutoReconnectModule());
        list.add(new PanicModule());
        // HUD
        list.add(new TargetIndicatorModule());
        list.add(new PotionStatusModule());
        list.add(new ArmorStatusModule());
        list.add(new TextGuiModule());
        list.add(new RadarModule());
        list.add(new CompassModule());
        list.add(new KeystrokesModule());
        list.add(new ClockModule());
        list.add(new CoordsFpsModule());
        list.add(new ReachDisplayModule());
        list.add(new WatermarkModule());
        list.add(new ScoreboardModule());
        list.add(new ChatFilterModule());
        list.add(new NameProtectModule());
        list.add(new FriendsModule());
        list.add(new MacrosModule());
        list.add(new DuelInfoModule());
        list.add(new NoClickDelayModule());
        return Collections.unmodifiableList(list);
    }

    /** Registers every built-in module in the given manager and returns the created list. */
    public static List<AacModule> register(ModuleManager manager) {
        if (manager == null) {
            throw new IllegalArgumentException("ModuleManager must not be null");
        }
        List<AacModule> created = createAll();
        for (AacModule module : created) {
            manager.register(module);
        }
        return created;
    }

    /** Returns the stable list of built-in module ids in registration order. */
    public static List<String> ids() {
        return Collections.unmodifiableList(Arrays.asList(
                "aim_assist", "auto_clicker", "hit_select", "w_tap", "velocity", "no_hit_delay",
                "reach", "right_clicker", "triggerbot", "anti_bot", "anti_fireball",
                "backtrack", "lag_range", "jump_reset", "auto_block", "sprint_reset", "auto_weapon",
                "silent_aura",
                "sprint", "strafe", "no_jump_delay", "fake_lag", "bridge_assist", "scaffold",
                "anti_afk", "auto_pearl", "block_in", "timer", "no_slow", "anti_void", "no_fall",
                "safe_walk", "blink", "mlg",
                "fullbright", "tracers", "hitboxes", "pitch_lock",
                "chams", "xray", "storage_esp", "item_esp", "bed_plates", "trajectories", "freelook",
                "nametags", "clear_water", "block_overlay", "hit_color", "inventory_blur",
                "player_esp", "block_esp", "cape", "search", "anti_debuff", "freecam", "projectiles",
                "spawner_finder", "rearview",
                "auto_armor", "auto_tool", "throw_pot", "auto_heal", "auto_totem", "auto_eat",
                "chest_stealer", "refill", "auto_gap", "inventory_cleaner", "armor_switch",
                "throw_debuff", "auto_item", "inventory_manager",
                "chat_spammer", "fast_place", "fastbreak", "time_changer", "weather_changer",
                "auto_respawn", "auto_reconnect", "panic",
                "target_indicator", "potion_status", "armor_status", "text_gui", "radar",
                "compass", "keystrokes", "clock", "coords_fps", "reach_display", "watermark",
                "scoreboard", "chat_filter", "name_protect", "friends", "macros",
                "duel_info", "no_click_delay"));
    }
}
