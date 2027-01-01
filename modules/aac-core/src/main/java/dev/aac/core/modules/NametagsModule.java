package dev.aac.core.modules;

import dev.aac.core.modules.hud.NameTagsModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Configures entity name tags and builds their visible text lines. */
public final class NametagsModule extends AacModule {
    private final Setting mode;
    private final Setting showHealth;
    private final Setting showDistance;
    private final Setting scale;
    private final Setting color;
    private final Setting background;
    private final Setting showArmor;
    private final Setting showItems;
    private final Setting opacity;
    private final Setting border;
    private final Setting borderWidth;
    private final Setting range;

    /** Registers the name tag settings in display order. */
    public NametagsModule() {
        mode = add(Setting.mode("mode", 0, "DEFAULT", "MINIMAL"));
        showHealth = add(Setting.bool("show_health", true));
        showDistance = add(Setting.bool("show_distance", true));
        scale = add(Setting.number("scale", 1.0, 0.5, 2.0, 0.05));
        background = add(Setting.bool("background", true));
        color = add(Setting.color("color", 0xFFFFFFFF));
        showArmor = add(Setting.bool("show_armor", false));
        showItems = add(Setting.bool("show_items", false));
        opacity = add(Setting.number("opacity", 0.5, 0.0, 1.0, 0.05)
                .visibleWhen(() -> background.asBool()));
        border = add(Setting.bool("border", false));
        borderWidth = add(Setting.number("border_width", 1.0, 0.5, 8.0, 0.5)
                .visibleWhen(() -> border.asBool()));
        range = add(Setting.number("range", 64.0, 8.0, 128.0, 4.0));
    }

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "nametags";
    }

    /** Returns the configured name tag lines, or an empty list while disabled. */
    public List<String> lines(String name, double health, double maxHealth, double distance) {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        boolean details = mode.asMode() == 0;
        return NameTagsModel.tagLines(name, health, maxHealth, distance,
                details && showHealth.asBool() && Double.isFinite(health) && health >= 0,
                details && showDistance.asBool(), scale.asNumber());
    }

    /** Returns tag lines including optional armor and held-item lines. */
    public List<String> lines(String name, double health, double maxHealth, double distance,
                              int armorPoints, String itemName) {
        List<String> base = lines(name, health, maxHealth, distance);
        if (base.isEmpty() || mode.asMode() != 0) {
            return base;
        }
        List<String> result = new ArrayList<String>(base);
        if (showArmor.asBool() && armorPoints >= 0) {
            result.add("Armor: " + armorPoints);
        }
        if (showItems.asBool() && itemName != null && !itemName.trim().isEmpty()) {
            result.add("Item: " + itemName.trim());
        }
        return result;
    }

    /** Returns whether tag lines should be shown at the given distance. */
    public boolean visibleAt(double distance) {
        return isEnabled() && !Double.isNaN(distance) && distance >= 0.0
                && distance <= range.asNumber();
    }

    /** Returns the configured ARGB text color. */
    public int color() {
        return color.asColor();
    }

    /** Returns the configured background ARGB color with opacity applied. */
    public int backgroundColor() {
        return ColorUtil.multiplyAlpha(0xFF000000, (float) opacity.asNumber());
    }

    /** Returns the background opacity in [0, 1]. */
    public float backgroundOpacity() {
        return (float) opacity.asNumber();
    }

    /** Returns whether a background panel is drawn. */
    public boolean background() {
        return background.asBool();
    }

    /** Returns whether a tag border is requested. */
    public boolean border() {
        return border.asBool();
    }

    /** Returns the border width in pixels. */
    public float borderWidth() {
        return (float) borderWidth.asNumber();
    }

    /** Returns whether armor points are added as a line. */
    public boolean showArmor() {
        return showArmor.asBool();
    }

    /** Returns whether the held item name is added as a line. */
    public boolean showItems() {
        return showItems.asBool();
    }

    /** Returns the maximum name tag range in blocks. */
    public double range() {
        return range.asNumber();
    }

    /** Returns the configured tag scale multiplier. */
    public float scale() {
        return (float) scale.asNumber();
    }
}
