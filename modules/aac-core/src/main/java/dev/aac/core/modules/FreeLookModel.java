package dev.aac.core.modules;

/** Stores and applies a temporary free-look view independent of the real view. */
public final class FreeLookModel {
    private boolean active;
    private float savedYaw;
    private float savedPitch;

    /** Saves the real view and enables free look. */
    public void enable(float realYaw, float realPitch) {
        savedYaw = realYaw;
        savedPitch = realPitch;
        active = true;
    }

    /** Returns whether free look is enabled. */
    public boolean isActive() {
        return active;
    }

    /** Disables free look while keeping the saved view. */
    public void disable() {
        active = false;
    }

    /** Returns the yaw saved when free look was enabled. */
    public float savedYaw() {
        return savedYaw;
    }

    /** Returns the pitch saved when free look was enabled. */
    public float savedPitch() {
        return savedPitch;
    }

    /** Applies free-look deltas or normalizes the supplied real view when inactive. */
    public float[] applyLook(float currentYaw, float currentPitch, float deltaYaw, float deltaPitch) {
        if (active) {
            return new float[] {
                    wrap(savedYaw + deltaYaw),
                    clamp(savedPitch + deltaPitch)
            };
        }
        return new float[] {wrap(currentYaw), clamp(currentPitch)};
    }

    /** Returns the saved view and disables free look. */
    public float[] restore() {
        float[] view = new float[] {savedYaw, savedPitch};
        disable();
        return view;
    }

    /** Clears the active state and saved view. */
    public void reset() {
        active = false;
        savedYaw = 0.0f;
        savedPitch = 0.0f;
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

    private static float clamp(float pitch) {
        return pitch < -90.0f ? -90.0f : (pitch > 90.0f ? 90.0f : pitch);
    }
}
