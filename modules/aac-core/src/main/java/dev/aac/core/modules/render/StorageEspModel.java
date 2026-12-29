package dev.aac.core.modules.render;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** Provides storage block matching and display defaults for storage ESP. */
public final class StorageEspModel {
    /** Default block identifiers considered storage targets. */
    public static final Set<String> DEFAULT_TYPES;

    static {
        Set<String> types = new LinkedHashSet<String>();
        types.add("minecraft:chest");
        types.add("minecraft:trapped_chest");
        types.add("minecraft:ender_chest");
        types.add("minecraft:shulker_box");
        types.add("minecraft:furnace");
        types.add("minecraft:dispenser");
        types.add("minecraft:dropper");
        types.add("minecraft:hopper");
        types.add("minecraft:brewing_stand");
        types.add("minecraft:beacon");
        DEFAULT_TYPES = Collections.unmodifiableSet(types);
    }

    private StorageEspModel() {
    }

    /** Returns whether a block identifier is included in the allowed storage types. */
    public static boolean matches(String blockId, Set<String> allowed) {
        String normalizedBlock = normalize(blockId);
        if (normalizedBlock.isEmpty()) {
            return false;
        }
        Set<String> types = allowed == null ? DEFAULT_TYPES : allowed;
        for (String type : types) {
            String normalizedType = normalize(type);
            if (normalizedType.isEmpty()) {
                continue;
            }
            if (normalizedBlock.equals(normalizedType)) {
                return true;
            }
            if (normalizedType.indexOf(':') < 0) {
                int separator = normalizedBlock.indexOf(':');
                if (separator >= 0 && normalizedBlock.substring(separator + 1).equals(normalizedType)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Returns the fixed tracer color for a storage block identifier. */
    public static int tracerColor(String blockId) {
        String normalized = normalize(blockId);
        int separator = normalized.indexOf(':');
        String path = separator < 0 ? normalized : normalized.substring(separator + 1);
        if ("chest".equals(path) || "trapped_chest".equals(path)) {
            return 0xFFFFAA00;
        }
        if ("ender_chest".equals(path)) {
            return 0xFF00CCCC;
        }
        return 0xFFFFFFFF;
    }

    /** Returns the default maximum render distance. */
    public static double defaultDistance() {
        return 48.0;
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
    }
}
