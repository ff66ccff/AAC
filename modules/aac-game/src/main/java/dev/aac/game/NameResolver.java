package dev.aac.game;

import dev.aac.api.Namespace;
import dev.aac.mapping.MappingTable;
import dev.aac.mapping.Mappings;

/**
 * Translates MCP class/field/method names to the runtime names used by the running 1.8.9
 * client. Four runtime naming schemes exist:
 *
 * <ul>
 *   <li>{@link Mode#NAMED} - official/MCP names (Lunar Client, Forge dev)</li>
 *   <li>{@link Mode#SRG} - Forge runtime: class names are deobfuscated (net.minecraft.*),
 *       members are SRG (func_* / field_*)</li>
 *   <li>{@link Mode#OBF} - vanilla/OptiFine jars: everything obfuscated (ave, h, aw)</li>
 *   <li>{@link Mode#CB} - CheatBreaker: re-randomized class and member names; only the
 *       handful of classes in cb_names.tsv are currently mapped</li>
 * </ul>
 */
public final class NameResolver {
    public enum Mode { NAMED, SRG, OBF, CB }

    private static final String MC = "net/minecraft/client/Minecraft";

    private final Mode mode;
    private final MappingTable table;
    private final MappingTable cbTable;

    public NameResolver(Mode mode, MappingTable table) {
        this.mode = mode == null ? Mode.NAMED : mode;
        this.table = table;
        this.cbTable = this.mode == Mode.CB ? Mappings.forCheatBreaker("1.8.9") : null;
    }

    /**
     * Picks the naming mode from the runtime Minecraft class. A class literally named
     * {@code net.minecraft.client.Minecraft} is Forge when its members are SRG and Lunar
     * (or another deobfuscated host) when they keep MCP names.
     */
    public static Mode detectMode(Class<?> mcClass) {
        if (mcClass == null) return Mode.NAMED;
        String name = mcClass.getName();
        if ("net.minecraft.client.Minecraft".equals(name)) {
            for (Class<?> c = mcClass; c != null; c = c.getSuperclass()) {
                try {
                    c.getDeclaredField("thePlayer");
                    return Mode.NAMED;
                } catch (NoSuchFieldException ignored) {
                }
            }
            return Mode.SRG;
        }
        MappingTable obf = Mappings.forObf("1.8.9");
        if (name.equals(obf.className(MC))) return Mode.OBF;
        MappingTable cb = Mappings.forCheatBreaker("1.8.9");
        if (name.equals(cb.className(MC))) return Mode.CB;
        // CheatBreaker 2026.11.0 build kept as a legacy alias (see CbNames).
        if ("IlIIIlIlIllIllIllIIllIlIl".equals(name)) return Mode.CB;
        return Mode.OBF;
    }

    /** Creates the resolver for a runtime Minecraft class. */
    public static NameResolver forClass(Class<?> mcClass) {
        Mode m = detectMode(mcClass);
        switch (m) {
            case SRG: return new NameResolver(Mode.SRG, Mappings.forSrg("1.8.9"));
            case OBF: return new NameResolver(Mode.OBF, Mappings.forObf("1.8.9"));
            case CB: return new NameResolver(Mode.CB, Mappings.forObf("1.8.9"));
            default: return new NameResolver(Mode.NAMED, null);
        }
    }

    public Mode mode() { return mode; }

    public Namespace namespace() {
        switch (mode) {
            case SRG: return Namespace.SRG;
            case OBF: return Namespace.OBF;
            case CB: return Namespace.CB;
            default: return Namespace.NAMED;
        }
    }

    /**
     * Resolves an MCP internal class name ({@code net/minecraft/entity/Entity}). Only the
     * vanilla/OptiFine jars rename classes at runtime: Forge deobfuscates class names (SRG
     * renames members only) and Lunar keeps official names, so SRG/NAMED pass them through.
     */
    public String className(String mcpClass) {
        if (mcpClass == null) return null;
        if (mode == Mode.NAMED || mode == Mode.SRG) return mcpClass;
        if (mode == Mode.CB) {
            return cbTable == null ? null : cbTable.className(mcpClass);
        }
        String c = table == null ? null : table.className(mcpClass);
        return c != null ? c : mcpClass;
    }

    /** Resolves a field declared on (or inherited by) an MCP class; null when unknown. */
    public String fieldName(String mcpOwner, String mcpField) {
        if (mcpOwner == null || mcpField == null) return null;
        if (mode == Mode.NAMED) return mcpField;
        if (mode == Mode.CB || table == null) return null;
        return table.fieldName(mcpOwner, mcpField);
    }

    /** Resolves a method declared on (or inherited by) an MCP class; null when unknown. */
    public String methodName(String mcpOwner, String mcpMethod, String mcpDesc) {
        if (mcpOwner == null || mcpMethod == null || mcpDesc == null) return null;
        if (mode == Mode.NAMED) return mcpMethod;
        if (mode == Mode.CB || table == null) return null;
        return table.methodName(mcpOwner, mcpMethod, mcpDesc);
    }

    /** True when member names can be looked up for this mode. */
    public boolean hasMembers() {
        return mode == Mode.NAMED || mode == Mode.SRG || mode == Mode.OBF;
    }
}
