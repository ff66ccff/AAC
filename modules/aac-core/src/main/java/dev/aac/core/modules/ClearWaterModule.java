package dev.aac.core.modules;

import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides clear and tinted water render settings for a game adapter. */
public final class ClearWaterModule extends AacModule {
    private static final int MODE_CLEAR = 0;
    private static final int MODE_TINTED = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_CLEAR, "CLEAR", "TINTED"));
    private final Setting opacity = add(Setting.number("opacity", 0.25, 0.05, 1.0, 0.05));
    private final Setting color = add(Setting.color("color", 0xFF3355FF));

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "clear_water";
    }

    /** Returns the water fog density requested by this module. */
    public float waterFogDensity() {
        if (!isEnabled()) {
            return 1.0f;
        }
        return mode.asMode() == MODE_CLEAR ? 0.0f : (float) opacity.asNumber();
    }

    /** Returns whether this module is active for rendering. */
    public boolean enabledForRender() {
        return isEnabled();
    }

    /** Returns the configured ARGB water tint. */
    public int tint() {
        return color.asColor();
    }

    /** Returns the fog tint as normalized {r, g, b} used while rendering water fog. */
    public float[] fogColor() {
        if (mode.asMode() == MODE_CLEAR) {
            return new float[] {0.88f, 0.95f, 1.0f};
        }
        int argb = color.asColor();
        return new float[] {
                ((argb >> 16) & 255) / 255.0f,
                ((argb >> 8) & 255) / 255.0f,
                (argb & 255) / 255.0f
        };
    }
}
