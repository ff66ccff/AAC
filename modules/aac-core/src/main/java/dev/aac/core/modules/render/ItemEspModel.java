package dev.aac.core.modules.render;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Pure item visibility rules for item ESP rendering. */
public final class ItemEspModel {
    /** Item identifiers considered valuable by default. */
    public static final Set<String> VALUABLE = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
            "minecraft:diamond",
            "minecraft:emerald",
            "minecraft:gold_ingot",
            "minecraft:iron_ingot",
            "minecraft:netherite_ingot",
            "minecraft:golden_apple",
            "minecraft:ender_pearl",
            "minecraft:totem_of_undying",
            "minecraft:shulker_shell",
            "minecraft:elytra")));

    private ItemEspModel() {
    }

    /** Returns whether the item should be shown under the selected filters. */
    public static boolean shouldShow(String itemId, boolean showAllItems, boolean onlyValuable) {
        if (showAllItems) {
            return itemId != null;
        }
        if (onlyValuable) {
            String key = key(itemId);
            if (key.isEmpty()) {
                return false;
            }
            for (String valuable : VALUABLE) {
                if (key(valuable).equals(key)) {
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    /** Normalized id without the optional {@code minecraft:} namespace (e.g. {@code diamond}). */
    public static String key(String itemId) {
        String normalized = normalize(itemId);
        return normalized.startsWith("minecraft:") ? normalized.substring("minecraft:".length()) : normalized;
    }

    /** Normalizes an item identifier for case-insensitive matching. */
    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return normalized.isEmpty() ? "" : normalized;
    }
}
