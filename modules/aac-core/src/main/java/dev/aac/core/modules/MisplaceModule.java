package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure decision for placing a block at a nearby target. */
public final class MisplaceModule extends AacModule {
    private static final long NO_PLACE = Long.MIN_VALUE / 2L;

    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting distance = add(Setting.number("distance", 4.5, 1.5, 8.0, 0.5));
    private final Setting placeDelay = add(Setting.number("place_delay", 100.0, 0.0, 500.0, 10.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting autoBlock = add(Setting.bool("auto_block", true));
    private final Setting minDistance = add(
            Setting.number("min_distance", 0.0, 0.0, 8.0, 0.5));
    private final Setting supportRequired = add(Setting.bool("support_required", true));
    private final Setting onlyWhileSneaking = add(Setting.bool("only_while_sneaking", false));
    private final Setting rotate = add(Setting.bool("rotate", true));
    private final Setting swapBack = add(Setting.bool("swap_back", true));
    private final Setting itemFilter = add(Setting.text("item_filter", ""));

    private Rng rng = new Rng();
    private long lastPlaceMillis = NO_PLACE;

    @Override
    public Category category() {
        return Category.WORLD;
    }

    @Override
    public String id() {
        return "misplace";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source == null) {
            throw new IllegalArgumentException("Random source must not be null");
        }
        rng = source;
    }

    /** Returns whether the bridge should place a block for the current target. */
    public boolean shouldPlace(boolean holdingBlock, boolean clicked, double targetDistance,
                               boolean hasSupport, long nowMillis, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!holdingBlock || !clicked) {
            return false;
        }
        if (Double.isNaN(targetDistance) || targetDistance <= minDistance.asNumber()
                || targetDistance > distance.asNumber()) {
            return false;
        }
        if (supportRequired.asBool() && !hasSupport) {
            return false;
        }
        if (nowMillis - lastPlaceMillis < placeDelay.asInt()) {
            return false;
        }
        lastPlaceMillis = nowMillis;
        return rng.chance(chance.asNumber() / 100.0);
    }

    /** Returns whether the bridge should automatically select a block. */
    public boolean autoBlock() {
        return autoBlock.asBool();
    }

    /** Returns whether the player must be sneaking for placement. */
    public boolean onlyWhileSneaking() {
        return onlyWhileSneaking.asBool();
    }

    /** Returns whether the bridge should rotate toward the placement target. */
    public boolean rotate() {
        return rotate.asBool();
    }

    /** Returns whether the previous held item should be restored afterwards. */
    public boolean swapBack() {
        return swapBack.asBool();
    }

    /** Returns the configured comma-separated item filter. */
    public String itemFilter() {
        return itemFilter.asText();
    }

    @Override
    protected void onDisable() {
        lastPlaceMillis = NO_PLACE;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastPlaceMillis = NO_PLACE;
    }
}
