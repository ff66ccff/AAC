package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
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

    /** Returns whether the bridge input should request sneaking on this tick. */
    public boolean shouldSneak(boolean onGround, boolean movingBackwards, boolean movingForward,
                               GameApi game) {
        if (!placeEnabled(game) || !sneak.asBool() || !onGround) {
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
        lastSneakTick = game.tickCount();
        hasSneakTick = true;
        return true;
    }

    /** Returns whether bridge assistance can currently operate in the world. */
    public boolean placeEnabled(GameApi game) {
        return isEnabled() && sneak.asBool() && game != null && game.inWorld();
    }

    @Override
    protected void onDisable() {
        hasSneakTick = false;
        lastSneakTick = 0L;
    }

    private boolean coolingDown(long tick) {
        return hasSneakTick && tick - lastSneakTick < delay.asInt();
    }
}
