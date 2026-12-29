package dev.aac.core.modules;

import dev.aac.core.modules.render.ItemEspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures which dropped items are visible to item ESP. */
public final class ItemEspModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "VALUABLE", "ALL"));
    private final Setting distance = add(Setting.number("distance", 32.0, 4.0, 96.0, 4.0));
    private final Setting tracers = add(Setting.bool("tracers", false));
    private final Setting color = add(Setting.color("color", 0xFFFFFF00));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "item_esp";
    }

    /** Returns whether an item passes the enabled, distance and mode filters. */
    public boolean shouldShow(String itemId, double itemDistance) {
        if (!isEnabled() || Double.isNaN(itemDistance) || itemDistance <= 0.0
                || itemDistance > distance.asNumber()) {
            return false;
        }
        if ("ALL".equals(mode.asModeName())) {
            return ItemEspModel.shouldShow(itemId, true, false);
        }
        return ItemEspModel.shouldShow(itemId, false, true);
    }

    /** Returns the configured ESP color. */
    public int color() {
        return color.asColor();
    }

    /** Returns whether a tracer line is drawn from the screen bottom to each item. */
    public boolean tracers() {
        return tracers.asBool();
    }

    /** Returns the configured maximum distance. */
    public double distance() {
        return distance.asNumber();
    }
}
