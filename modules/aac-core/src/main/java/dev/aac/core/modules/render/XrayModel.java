package dev.aac.core.modules.render;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Pure block visibility rules for X-ray rendering. */
public final class XrayModel {
    /** Block IDs that remain visible when X-ray is enabled. */
    public static final Set<String> DEFAULT_VISIBLE = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList(
                    "minecraft:diamond_ore", "minecraft:iron_ore", "minecraft:gold_ore",
                    "minecraft:coal_ore", "minecraft:emerald_ore", "minecraft:redstone_ore",
                    "minecraft:lapis_ore")));

    private XrayModel() {
    }

    /** Shows every block when disabled and only listed IDs when enabled, regardless of opacity. */
    public static boolean isVisible(String blockName, boolean isOpaqueBlock, boolean xrayEnabled) {
        if (!xrayEnabled) {
            return true;
        }
        return blockName != null && DEFAULT_VISIBLE.contains(blockName.toLowerCase(Locale.ROOT));
    }

    /** Trims and lowercases a block ID, replacing each space with an underscore. */
    public static String normalizeId(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
    }
}
