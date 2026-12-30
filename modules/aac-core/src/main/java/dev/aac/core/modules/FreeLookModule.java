package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Allows the camera view to move independently from the real player view. */
public final class FreeLookModule extends AacModule {
    private static final int MODE_HOLD = 0;
    private static final int MODE_TOGGLE = 1;

    private static final int PERSPECTIVE_BACK = 0;
    private static final int PERSPECTIVE_FRONT = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_HOLD, "HOLD", "TOGGLE"));
    private final Setting sensitivity = add(Setting.number("sensitivity", 1.0, 0.2, 3.0, 0.1));
    private final Setting perspective = add(Setting.mode("perspective", PERSPECTIVE_BACK, "BACK", "FRONT"));
    private final Setting noPitchLimit = add(Setting.bool("no_pitch_limit", false));
    private final Setting invertY = add(Setting.bool("invert_y", false));
    private final FreeLookModel state = new FreeLookModel();

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "freelook";
    }

    /** Updates free-look state from the key press or release. */
    public void onKey(boolean pressed, GameApi game) {
        if (mode.asMode() == MODE_HOLD) {
            if (pressed) {
                if (!state.isActive()) {
                    state.enable(game.yaw(), game.pitch());
                }
            } else {
                state.disable();
            }
        } else if (pressed) {
            if (state.isActive()) {
                state.disable();
            } else {
                state.enable(game.yaw(), game.pitch());
            }
        }
    }

    /** Applies mouse deltas to the free-look view, or returns the real view. */
    public float[] onMouse(float deltaYaw, float deltaPitch, GameApi game) {
        if (state.isActive()) {
            float scale = (float) sensitivity.asNumber();
            float yawDelta = deltaYaw * scale;
            float pitchDelta = deltaPitch * scale;
            if (invertY.asBool()) {
                pitchDelta = -pitchDelta;
            }
            if (noPitchLimit.asBool()) {
                return new float[] {wrap(state.savedYaw() + yawDelta),
                        state.savedPitch() + pitchDelta};
            }
            return state.applyLook(game.yaw(), game.pitch(), yawDelta, pitchDelta);
        }
        return new float[] {game.yaw(), game.pitch()};
    }

    /** Returns whether free look is currently active. */
    public boolean isActive() {
        return state.isActive();
    }

    /** Returns the real player yaw saved when free look became active. */
    public float savedYaw() {
        return state.savedYaw();
    }

    /** Returns the real player pitch saved when free look became active. */
    public float savedPitch() {
        return state.savedPitch();
    }

    /** Restores the saved view and disables free look, or returns null when inactive. */
    public float[] restoreLook() {
        return state.isActive() ? state.restore() : null;
    }

    /** Returns whether the default or front-facing perspective is selected. */
    public boolean frontPerspective() {
        return perspective.asMode() == PERSPECTIVE_FRONT;
    }

    /** Returns the selected perspective mode name. */
    public String perspectiveName() {
        return perspective.asModeName();
    }

    /** Returns whether pitch clamping is disabled. */
    public boolean noPitchLimit() {
        return noPitchLimit.asBool();
    }

    /** Returns whether vertical mouse movement is inverted. */
    public boolean invertY() {
        return invertY.asBool();
    }

    /** Returns the configured look sensitivity multiplier. */
    public float sensitivity() {
        return (float) sensitivity.asNumber();
    }

    @Override
    protected void onDisable() {
        state.disable();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        state.disable();
    }

    private static float wrap(float angle) {
        float wrapped = angle % 360.0f;
        if (wrapped <= -180.0f) {
            wrapped += 360.0f;
        } else if (wrapped > 180.0f) {
            wrapped -= 360.0f;
        }
        return wrapped;
    }
}
