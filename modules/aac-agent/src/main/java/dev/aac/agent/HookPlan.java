package dev.aac.agent;

import dev.aac.api.Environment;
import dev.aac.api.McVersion;
import dev.aac.api.Namespace;
import dev.aac.mapping.MappingTable;
import dev.aac.mapping.Mappings;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the abstract "which client and namespace is this" decision into concrete runtime
 * class and method names for 1.8.9. New versions/clients add a branch here; the bytecode
 * patcher and hooks do not change.
 */
public final class HookPlan {
    public static final class Target {
        public final String owner;
        public final String method;
        public final String descriptor;
        public final HookSpec.Point point;
        public final String hook;

        Target(String owner, String method, String descriptor, HookSpec.Point point, String hook) {
            this.owner = owner;
            this.method = method;
            this.descriptor = descriptor;
            this.point = point;
            this.hook = hook;
        }

        public String key() {
            return owner + "#" + method + descriptor + "@" + point;
        }

        public String toString() {
            return key() + " -> " + hook;
        }
    }

    private HookPlan() {}

    /** Is the running client one of the environments we can inject into for 1.8.9? */
    public static Environment detectEnvironment(List<String> loadedClassNames) {
        boolean lunar = false, cb = false, forge = false, optifine = false;
        for (String n : loadedClassNames) {
            if (n.startsWith("com.moonsworth.lunar.")) lunar = true;
            else if (n.equals("Start") || n.startsWith("net.minecraft.client.main.")) cb = cb || n.startsWith("net.minecraft.client.main.");
            else if (n.startsWith("net.minecraftforge.") || n.startsWith("cpw.mods.fml.")) forge = true;
            else if (n.startsWith("optifine.") || n.startsWith("Config")) optifine = true;
        }
        if (lunar) return Environment.LUNAR;
        if (forge) return Environment.FORGE;
        if (optifine) return Environment.OPTIFINE;
        return Environment.VANILLA;
    }

    /**
     * Builds the 1.8.9 client tick hooks for the vanilla / Forge / OptiFine namespaces.
     * {@code namespace} is SRG (Forge runtime) or OBF (vanilla/OptiFine jars).
     */
    public static List<Target> vanilla1889(Namespace namespace) {
        MappingTable t = namespace == Namespace.SRG ? Mappings.forSrg("1.8.9") : Mappings.forObf("1.8.9");
        if (namespace == Namespace.SRG) {
            // Forge deobfuscates class names (net.minecraft.client.Minecraft) and SRG-renames members.
            String method = t.methodName("net/minecraft/client/Minecraft", "runTick", "()V");
            List<Target> out = new ArrayList<>();
            if (method != null) out.add(new Target("net/minecraft/client/Minecraft", method, "()V", HookSpec.Point.ENTRY, Hooks.CLIENT_TICK));
            return out;
        }
        return fromMapping("net/minecraft/client/Minecraft", "runTick", "()V", HookSpec.Point.ENTRY, Hooks.CLIENT_TICK, t);
    }

    /** 1.8.9 hooks for Lunar Client (Minecraft has official names inside Lunar's loader). */
    public static List<Target> lunar1889() {
        List<Target> out = new ArrayList<>();
        out.add(new Target("net/minecraft/client/Minecraft", "runTick", "()V", HookSpec.Point.ENTRY, Hooks.CLIENT_TICK));
        MappingTable srg = Mappings.forSrg("1.8.9");
        String gui = srg.className("net/minecraft/client/gui/GuiScreen");
        String input = srg.methodName("net/minecraft/client/gui/GuiScreen", "handleInput", "()V");
        if (gui != null && input != null) out.add(new Target(gui, input, "()V", HookSpec.Point.ENTRY, Hooks.GUI_INPUT));
        return out;
    }

    /**
     * 1.8.9 hooks for CheatBreaker. CB runs a fully obfuscated Minecraft fork; the tick
     * method name is resolved at runtime by {@link CbResolver} (structural search), so the
     * target here keeps the resolved method names.
     */
    public static List<Target> cheatbreaker1889(String minecraftClass, String tickMethod, String tickDesc) {
        List<Target> out = new ArrayList<>();
        if (minecraftClass != null && tickMethod != null) {
            out.add(new Target(minecraftClass, tickMethod, tickDesc, HookSpec.Point.ENTRY, Hooks.CLIENT_TICK));
        }
        return out;
    }

    private static List<Target> fromMapping(String mcpClass, String mcpMethod, String namedDesc, HookSpec.Point point, String hook, MappingTable table) {
        List<Target> out = new ArrayList<>();
        String owner = table.className(mcpClass);
        String method = table.methodName(mcpClass, mcpMethod, namedDesc);
        if (owner != null && method != null) {
            out.add(new Target(owner, method, namedDesc, point, hook));
        }
        return out;
    }
}
