package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Prevents walking beyond the edge of supported blocks. */
public final class SafeWalkModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting lookAhead = add(Setting.number("look_ahead", 0.5, 0.1, 1.5, 0.1));
    private final Setting sneak = add(Setting.bool("sneak", true));

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "safe_walk";
    }

    /** Returns whether the player should sneak to avoid stepping off a ledge. */
    public boolean shouldSneak(boolean onGround, double x, double y, double z, float yaw,
                               SafeWalkModel.SolidCheck check, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !sneak.asBool()) {
            return false;
        }
        return SafeWalkModel.shouldSneak(onGround, x, y, z, yaw, lookAhead.asNumber(), check);
    }
}
