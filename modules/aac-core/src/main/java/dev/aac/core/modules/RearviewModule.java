package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a rear-facing camera offset while its key is active. */
public final class RearviewModule extends AacModule {
    private static final int MODE_HOLD = 0;
    private static final int MODE_TOGGLE = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_HOLD, "HOLD", "TOGGLE"));
    private final Setting distance = add(Setting.number("distance", 4.0, 1.0, 16.0, 0.5));
    private final Setting fovSetting = add(Setting.number("fov", 70.0, 30.0, 110.0, 5.0));
    private final Setting invert = add(Setting.bool("invert", false));
    private boolean active;

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "rearview";
    }

    /** Updates the active state from a key press or release. */
    public void onKey(boolean pressed) {
        if (mode.asMode() == MODE_HOLD) {
            active = pressed;
        } else if (pressed) {
            active = !active;
        }
    }

    /** Returns whether the rear-view camera is active. */
    public boolean isActive() {
        return active;
    }

    /** Returns the horizontal camera offset for the supplied yaw. */
    public double[] cameraOffset(double yawDegrees) {
        if (!active) {
            return new double[] {0.0, 0.0, 0.0};
        }
        double direction = invert.asBool() ? -1.0 : 1.0;
        double yawRadians = Math.toRadians(yawDegrees);
        double scale = distance.asNumber() * direction;
        return new double[] {-Math.sin(yawRadians) * scale, 0.0,
                Math.cos(yawRadians) * scale};
    }

    /** Returns the configured field of view. */
    public float fov() {
        return (float) fovSetting.asNumber();
    }

    /** Returns the camera yaw looking in the opposite direction of the player view. */
    public float cameraYaw(float playerYaw) {
        float yaw = playerYaw + 180.0f;
        while (yaw > 180.0f) yaw -= 360.0f;
        while (yaw <= -180.0f) yaw += 360.0f;
        return yaw;
    }

    /** Returns the camera pitch used for the rear-facing view. */
    public float cameraPitch(float playerPitch) {
        return playerPitch;
    }

    @Override
    protected void onDisable() {
        active = false;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        active = false;
    }
}
