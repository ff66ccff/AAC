package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures bed defense plate rendering. */
public final class BedPlatesModule extends AacModule {
    private static final int MODE_SIMPLE = 0;
    private static final int MODE_DETAILED = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_DETAILED, "SIMPLE", "DETAILED"));
    private final Setting distance = add(Setting.number("distance", 64.0, 8.0, 128.0, 8.0));
    private final Setting text = add(Setting.bool("text", true));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "bed_plates";
    }

    /** Returns whether a bed plate at the given distance should be shown. */
    public boolean shouldShow(double distance) {
        if (!isEnabled() || Double.isNaN(distance) || distance <= 0.0
                || distance > this.distance.asNumber()) {
            return false;
        }
        return true;
    }

    /** Returns whether detailed plate information is enabled. */
    public boolean detailed() {
        return mode.asMode() == MODE_DETAILED;
    }

    /** Returns whether plate text should be rendered. */
    public boolean showText() {
        return text.asBool();
    }
}
