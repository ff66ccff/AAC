package dev.aac.core.modules;

import dev.aac.core.modules.render.XrayModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Configures block visibility for X-ray rendering. */
public final class XrayModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "NORMAL", "CAVE", "CUSTOM"));
    private final Setting opacity = add(Setting.number("opacity", 0.25, 0.0, 1.0, 0.05));
    private final Setting showAll = add(Setting.bool("show_all", false));
    private final Setting list = add(Setting.text("list", ""));
    private final Setting blacklist = add(Setting.bool("blacklist", false));
    private final Setting range = add(Setting.number("range", 64.0, 8.0, 256.0, 4.0));
    private final Setting interval = add(Setting.number("interval", 1.0, 0.1, 10.0, 0.1));
    private final Setting outline = add(Setting.bool("outline", true));
    private final Setting fill = add(Setting.bool("fill", true));
    private final Setting tracers = add(Setting.bool("tracers", false));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "xray";
    }

    public boolean filtering() {
        return isEnabled() && !showAll.asBool();
    }

    /** Empty means vanilla meshes. Only settings consumed by shouldShow affect compiled chunks. */
    public String meshFilter() {
        if (!filtering()) return "";
        String custom = list.asText().trim();
        if (custom.isEmpty()) return "ores";
        return (blacklist() ? "exclude:" : "include:") + custom;
    }

    /** Returns whether the given block should be rendered by the enabled module. */
    public boolean shouldShow(String blockId, boolean isOpaqueBlock) {
        if (!isEnabled()) {
            return false;
        }
        if (showAll.asBool()) {
            return true;
        }
        String normalized = XrayModel.normalizeId(blockId);
        if (normalized.isEmpty()) {
            return false;
        }
        String custom = list.asText().trim();
        if (!custom.isEmpty()) {
            boolean listed = containsBlock(custom, normalized);
            return blacklist.asBool() ? !listed : listed;
        }
        return XrayModel.isVisible(blockId, isOpaqueBlock, true);
    }

    /** Returns whether a block ID is explicitly listed in the custom list. */
    public boolean inCustomList(String blockId) {
        String normalized = XrayModel.normalizeId(blockId);
        if (normalized.isEmpty()) {
            return false;
        }
        return containsBlock(list.asText(), normalized);
    }

    /** Returns whether the custom list acts as a blacklist rather than a whitelist. */
    public boolean blacklist() {
        return blacklist.asBool();
    }

    /** Returns the ore scan range in blocks. */
    public double range() {
        return range.asNumber();
    }

    /** Returns the scan interval in seconds. */
    public double interval() {
        return interval.asNumber();
    }

    /** Returns whether ore outlines should be drawn. */
    public boolean outline() {
        return outline.asBool();
    }

    /** Returns whether ore faces should be filled. */
    public boolean fill() {
        return fill.asBool();
    }

    /** Returns whether tracer lines to ores are drawn. */
    public boolean tracers() {
        return tracers.asBool();
    }

    /** Returns the configured render opacity. */
    public float opacity() {
        return (float) opacity.asNumber();
    }

    private static boolean containsBlock(String csv, String normalizedBlock) {
        if (csv == null || normalizedBlock.isEmpty()) {
            return false;
        }
        String[] entries = csv.split(",");
        for (String entry : entries) {
            String normalized = XrayModel.normalizeId(entry);
            if (normalized.isEmpty()) {
                continue;
            }
            if (normalized.equals(normalizedBlock)) {
                return true;
            }
            String entryPath = normalized.indexOf(':') >= 0
                    ? normalized.substring(normalized.indexOf(':') + 1) : normalized;
            String blockPath = normalizedBlock.indexOf(':') >= 0
                    ? normalizedBlock.substring(normalizedBlock.indexOf(':') + 1)
                    : normalizedBlock;
            if (entryPath.equals(blockPath)) {
                return true;
            }
        }
        return false;
    }

    /** Normalizes a block identifier using the same rules as the X-ray model. */
    public static String normalize(String blockId) {
        return blockId == null ? "" : XrayModel.normalizeId(blockId.toLowerCase(Locale.ROOT));
    }
}
