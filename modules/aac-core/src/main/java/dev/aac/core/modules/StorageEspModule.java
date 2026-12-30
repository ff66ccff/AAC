package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.render.StorageEspModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;
import dev.aac.core.util.ColorUtil;

/** Provides filtering and display settings for storage ESP rendering. */
public final class StorageEspModule extends AacModule {
    private static final int MODE_BOX = 0;
    private static final int MODE_OUTLINE = 1;
    private static final int MODE_BOTH = 2;

    private static final int COLOR_CATEGORY = 0;
    private static final int COLOR_STATIC = 1;
    private static final int COLOR_RAINBOW = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_BOTH, "BOX", "OUTLINE", "BOTH"));
    private final Setting distance = add(Setting.number("distance", 48.0, 8.0, 128.0, 8.0));
    private final Setting tracers = add(Setting.bool("tracers", false));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting colorMode = add(Setting.mode("color_mode", COLOR_CATEGORY,
            "CATEGORY", "STATIC", "RAINBOW"));
    private final Setting color = add(Setting.color("color", 0xFFFFAA00)
            .visibleWhen(() -> colorMode.asMode() == COLOR_STATIC));
    private final Setting limit = add(Setting.number("limit", 256.0, 1.0, 512.0, 1.0));
    private final Setting fade = add(Setting.bool("fade", false));
    private final Setting labels = add(Setting.bool("labels", false));
    private final Setting ignoreOpened = add(Setting.bool("ignore_opened", false));

    private Rng rng = new Rng();
    private final long renderSeed = rng.nextLong(Long.MAX_VALUE);

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "storage_esp";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether a storage block should be rendered at the given distance. */
    public boolean shouldDraw(String blockId, double blockDistance) {
        return eligible(blockId, blockDistance) && rng.chance(chance.asNumber() / 100.0);
    }

    /** Returns whether a storage block should be rendered considering its opened state. */
    public boolean shouldDraw(String blockId, double blockDistance, boolean opened) {
        if (opened && ignoreOpened.asBool()) {
            return false;
        }
        return shouldDraw(blockId, blockDistance);
    }

    /** Both render passes must make the same chance decision for a given block. */
    public boolean shouldDrawAt(String blockId, double blockDistance, double x, double y, double z) {
        if (!eligible(blockId, blockDistance)) return false;
        double percent = chance.asNumber();
        if (percent <= 0 || percent >= 100) return percent >= 100;
        long pos = ((long) Math.floor(x) & 0x3ffffffL) << 38
                | ((long) Math.floor(z) & 0x3ffffffL) << 12
                | ((long) Math.floor(y) & 0xfffL);
        return new java.util.SplittableRandom(renderSeed ^ pos).nextDouble() < percent / 100.0;
    }

    private boolean eligible(String blockId, double blockDistance) {
        if (!isEnabled() || !(blockDistance > 0 && blockDistance <= distance.asNumber())
                || blockId == null) return false;
        String id = blockId.indexOf(':') < 0 ? "minecraft:" + blockId.trim() : blockId;
        return StorageEspModel.matches(id, null);
    }

    /** Returns the fixed tracer color for a storage block identifier. */
    public int colorFor(String blockId) {
        switch (colorMode.asMode()) {
            case COLOR_STATIC:
                return color.asColor();
            case COLOR_RAINBOW:
                return 0xFF000000 | rainbow((blockId == null ? 0.0 : blockId.hashCode() % 97) / 97.0);
            default:
                return StorageEspModel.tracerColor(blockId);
        }
    }

    /** Returns the effective color with optional distance alpha fading. */
    public int colorFor(String blockId, double blockDistance) {
        int base = colorFor(blockId);
        if (!fade.asBool()) {
            return base;
        }
        double clamped = Math.max(0.0, Math.min(1.0, blockDistance / distance.asNumber()));
        return ColorUtil.multiplyAlpha(base, (float) (1.0 - clamped * 0.75));
    }

    /** Returns whether the selected mode draws box outlines. */
    public boolean drawOutline() {
        return mode.asMode() == MODE_OUTLINE || mode.asMode() == MODE_BOTH;
    }

    /** Returns whether the selected mode fills the box. */
    public boolean drawFill() {
        return mode.asMode() == MODE_BOX || mode.asMode() == MODE_BOTH;
    }

    /** Returns whether a tracer line is drawn from the screen bottom to each storage block. */
    public boolean tracers() {
        return tracers.asBool();
    }

    /** Returns the maximum number of storage markers. */
    public int maxBlocks() {
        return limit.asInt();
    }

    /** Returns whether distance alpha fading is enabled. */
    public boolean fade() {
        return fade.asBool();
    }

    /** Returns whether storage labels are displayed. */
    public boolean labels() {
        return labels.asBool();
    }

    /** Returns whether opened containers are skipped. */
    public boolean ignoreOpened() {
        return ignoreOpened.asBool();
    }

    /** Returns the active color mode name. */
    public String colorModeName() {
        return colorMode.asModeName();
    }

    private static int rainbow(double phase) {
        float h = (float) (phase - Math.floor(phase));
        float x = h * 6f;
        int r = Math.round(255 * clamp01(Math.abs(x - 3f) - 1f));
        int g = Math.round(255 * clamp01(2f - Math.abs(x - 2f)));
        int b = Math.round(255 * clamp01(2f - Math.abs(x - 4f)));
        return (r << 16) | (g << 8) | b;
    }

    private static float clamp01(float value) {
        return value < 0f ? 0f : (value > 1f ? 1f : value);
    }
}
