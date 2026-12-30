package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Controls bridge sneaking while movement matches the selected direction mode. */
public final class BridgeAssistModule extends AacModule {
    private static final int MODE_NORMAL = 0;
    private static final int MODE_REVERSE = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_NORMAL, "NORMAL", "REVERSE"));
    private final Setting sneak = add(Setting.bool("sneak", true));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 5.0, 1.0));
    private final Setting minPitch = add(Setting.number("min_pitch", -90.0, -90.0, 90.0, 5.0));
    private final Setting airSneak = add(Setting.bool("air_sneak", false));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting blocksOnly = add(Setting.bool("blocks_only", false));
    private final Setting sprintPause = add(Setting.bool("sprint_pause", false));

    private Rng rng = new Rng();
    private boolean hasSneakTick;
    private long lastSneakTick;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "bridge_assist";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether the bridge input should request sneaking on this tick. */
    public boolean shouldSneak(boolean onGround, boolean movingBackwards, boolean movingForward,
                               GameApi game) {
        if (!placeEnabled(game) || !sneak.asBool() || (!onGround && !airSneak.asBool())) {
            return false;
        }
        if (game.pitch() < minPitch.asNumber()) {
            return false;
        }
        if (mode.asMode() == MODE_NORMAL) {
            if (!movingBackwards || movingForward) {
                return false;
            }
        } else if (!movingForward || movingBackwards) {
            return false;
        }
        if (coolingDown(game.tickCount())) {
            return false;
        }
        if (chance.asNumber() < 100.0 && !rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastSneakTick = game.tickCount();
        hasSneakTick = true;
        return true;
    }

    /** Returns whether bridge assistance can currently operate in the world. */
    public boolean placeEnabled(GameApi game) {
        return isEnabled() && sneak.asBool() && game != null && game.inWorld();
    }

    /** Returns whether only scaffold block slots should be considered. */
    public boolean blocksOnly() {
        return blocksOnly.asBool();
    }

    /** Returns whether sprinting should be paused while bridging. */
    public boolean sprintPause() {
        return sprintPause.asBool();
    }

    @Override
    protected void onDisable() {
        hasSneakTick = false;
        lastSneakTick = 0L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        hasSneakTick = false;
        lastSneakTick = 0L;
    }

    private boolean coolingDown(long tick) {
        return hasSneakTick && tick - lastSneakTick < delay.asInt();
    }
}
