package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.modules.inventory.InventoryCleanerModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Selects excess inventory stacks subject to a drop chance and tick delay. */
public final class InventoryCleanerModule extends AacModule {
    private static final String[] ARMOR_KEYWORDS = {
        "helmet", "chestplate", "leggings", "boots", "elytra", "turtle_helmet", "shield"
    };
    private static final String[] VALUABLE_KEYWORDS = {
        "diamond", "netherite", "emerald", "totem", "golden_apple", "enchanted_golden_apple",
        "nether_star", "ancient_debris", "trident", "shulker"
    };
    private static final String[] BLOCK_KEYWORDS = {
        "block", "stone", "dirt", "cobblestone", "wood", "log", "plank", "sand", "gravel",
        "obsidian", "wool", "glass", "brick"
    };

    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "FAST"));
    private final Setting keep = add(Setting.number("keep", 1, 0, 5, 1));
    private final Setting delay = add(Setting.number("delay", 2, 0, 20, 1));
    private final Setting chance = add(Setting.number("chance", 100.0, 0, 100, 5));
    private final Setting keepArmor = add(Setting.bool("keep_armor", false));
    private final Setting keepValuable = add(Setting.bool("keep_valuable", false));
    private final Setting keepBlocks = add(Setting.bool("keep_blocks", false));
    private final Setting whitelist = add(Setting.text("whitelist", ""));
    private final Setting blacklist = add(Setting.text("blacklist", ""));
    private final Setting sortMode = add(Setting.mode("sort_mode", 0, "NONE", "NAME", "COUNT"));

    private Rng rng = new Rng();
    private long tickCount;
    private long lastDropTick = -1L;

    @Override
    public String id() {
        return "inventory_cleaner";
    }

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    @Override
    public void onTick(GameApi game) {
        tickCount = game.tickCount();
    }

    /** Returns slots in encounter order and starts the cooldown only for a nonempty result. */
    public int[] slotsToDrop(List<InventoryCleanerModel.Entry> entries) {
        if (!isEnabled()) {
            return new int[0];
        }
        if (lastDropTick >= 0L && tickCount - lastDropTick < delay.asInt()) {
            return new int[0];
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return new int[0];
        }
        int[] slots = InventoryCleanerModel.slotsToDrop(entries, keep.asInt());
        if (hasFilters()) {
            slots = applyFilters(slots, entries);
        }
        if (slots.length > 0) {
            lastDropTick = tickCount;
        }
        return slots;
    }

    /** Returns the configured sorting mode for cleanup ordering. */
    public String sortMode() {
        return sortMode.asModeName();
    }

    @Override
    protected void onDisable() {
        resetCooldown();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        resetCooldown();
    }

    private boolean hasFilters() {
        return keepArmor.asBool() || keepValuable.asBool() || keepBlocks.asBool()
                || !whitelist.asText().trim().isEmpty()
                || !blacklist.asText().trim().isEmpty();
    }

    private int[] applyFilters(int[] slots, List<InventoryCleanerModel.Entry> entries) {
        List<Integer> result = new ArrayList<Integer>();
        String forcedDrop = blacklist.asText().trim().toLowerCase(Locale.ROOT);
        for (int slot : slots) {
            String name = nameForSlot(entries, slot);
            String lower = name.toLowerCase(Locale.ROOT);
            if (keepArmor.asBool() && containsAny(lower, ARMOR_KEYWORDS)) {
                continue;
            }
            if (keepValuable.asBool() && containsAny(lower, VALUABLE_KEYWORDS)) {
                continue;
            }
            if (keepBlocks.asBool() && containsAny(lower, BLOCK_KEYWORDS)) {
                continue;
            }
            if (matchesTokens(lower, whitelist.asText())) {
                continue;
            }
            if (!forcedDrop.isEmpty() && !matchesTokens(lower, forcedDrop)) {
                continue;
            }
            result.add(Integer.valueOf(slot));
        }
        int[] array = new int[result.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = result.get(i).intValue();
        }
        return array;
    }

    private static String nameForSlot(List<InventoryCleanerModel.Entry> entries, int slot) {
        if (entries == null) {
            return "";
        }
        for (InventoryCleanerModel.Entry entry : entries) {
            if (entry != null && entry.slot == slot && entry.name != null) {
                return entry.name;
            }
        }
        return "";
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

    private void resetCooldown() {
        tickCount = 0L;
        lastDropTick = -1L;
    }
}
