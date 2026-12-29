package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.ModuleManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Factory and registry entry point for AAC's built-in assist modules. Modules are listed in a
 * stable order: combat modules first, then movement modules.
 */
public final class Modules {
    private Modules() {
    }

    /** Creates fresh instances of every built-in module in stable display order. */
    public static List<AacModule> createAll() {
        List<AacModule> list = new ArrayList<AacModule>();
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
        list.add(new SprintModule());
        list.add(new StrafeModule());
        list.add(new NoJumpDelayModule());
        list.add(new FakeLagModule());
        list.add(new BridgeAssistModule());
        list.add(new ScaffoldModule());
        list.add(new FullbrightModule());
        list.add(new EspTracersModule());
        list.add(new AutoArmorModule());
        list.add(new AutoToolModule());
        list.add(new ThrowPotModule());
        list.add(new AutoHealModule());
        list.add(new AutoTotemModule());
        list.add(new ChatSpammerModule());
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
                "reach", "right_clicker", "triggerbot", "anti_bot",
                "sprint", "strafe", "no_jump_delay", "fake_lag", "bridge_assist", "scaffold",
                "fullbright", "tracers",
                "auto_armor", "auto_tool", "throw_pot", "auto_heal", "auto_totem", "chat_spammer"));
    }
}
