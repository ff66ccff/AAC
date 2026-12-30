package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Provides inventory sorting settings and identifies junk items for dropping. */
public final class InventoryManagerModule extends AacModule {
    private static final String[] JUNK = {
        "dirt", "cobblestone", "rotten_flesh", "seeds", "feather", "gravel",
        "sand", "flint", "string", "spider_eye", "poisonous_potato", "wheat_seeds"
    };
    private static final String[] BLOCK_KEYWORDS = {
        "block", "stone", "dirt", "cobblestone", "wood", "log", "plank", "ore",
        "sand", "gravel", "brick", "glass"
    };
    private static final String[] ARMOR_KEYWORDS = {
        "helmet", "chestplate", "leggings", "boots", "elytra", "shield"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting sort = add(Setting.bool("sort", true));
    private final Setting dropJunk = add(Setting.bool("drop_junk", true));
    private final Setting keepBlocks = add(Setting.bool("keep_blocks", true));
    private final Setting delay = add(Setting.number("delay", 2, 0, 20, 1));
    private final Setting keepArmor = add(Setting.bool("keep_armor", true));
    private final Setting minDurability = add(
            Setting.number("min_durability", 10.0, 0.0, 100.0, 1.0));
    private final Setting sortMode = add(Setting.mode("sort_mode", 0, "NAME", "CATEGORY", "COUNT"));
    private final Setting whitelist = add(Setting.text("whitelist", ""));
    private final Setting extraJunk = add(Setting.text("extra_junk", ""));
    private long lastActionTick = -1L;

    @Override
    public String id() {
        return "inventory_manager";
    }

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    /** Returns whether the module should sort the inventory. */
    public boolean shouldSort() {
        return isEnabled() && sort.asBool();
    }

    /** Returns whether an item matches the junk rules and is safe to drop. */
    public boolean shouldDrop(String itemName, int count, double durabilityPercent) {
        if (!isEnabled() || !dropJunk.asBool() || itemName == null || count <= 0) {
            return false;
        }
        if (durabilityPercent >= 0.0 && durabilityPercent < minDurability.asNumber()) {
            return false;
        }

        String name = itemName.toLowerCase(Locale.ROOT);
        if (keepBlocks.asBool() && containsAny(name, BLOCK_KEYWORDS)) {
            return false;
        }
        if (keepArmor.asBool() && containsAny(name, ARMOR_KEYWORDS)) {
            return false;
        }
        if (matchesTokens(name, whitelist.asText())) {
            return false;
        }
        if (containsAny(name, JUNK)) {
            return true;
        }
        return matchesTokens(name, extraJunk.asText());
    }

    /** Returns whether the configured action delay has elapsed at the given tick. */
    public boolean ready(long tick) {
        if (!isEnabled()) {
            return false;
        }
        return lastActionTick < 0L || tick < lastActionTick || tick - lastActionTick >= delay.asInt();
    }

    /** Records a performed inventory action so the next one waits for the delay. */
    public void markAction(long tick) {
        lastActionTick = tick;
    }

    /** Returns the configured sorting mode. */
    public String sortMode() {
        return sortMode.asModeName();
    }

    /** Returns the configured comma-separated item whitelist. */
    public String whitelist() {
        return whitelist.asText();
    }

    /** Returns the configured comma-separated extra junk keywords. */
    public String extraJunk() {
        return extraJunk.asText();
    }

    @Override
    protected void onDisable() {
        lastActionTick = -1L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastActionTick = -1L;
    }

    private static boolean containsAny(String name, String[] keywords) {
        for (String keyword : keywords) {
            if (name.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesTokens(String name, String value) {
        if (value == null || value.trim().isEmpty()) {
            return false;
        }
        for (String token : value.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            if (!token.isEmpty() && name.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
