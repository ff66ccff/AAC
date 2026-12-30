package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a temporary camera position that moves independently of the player. */
public final class FreeCamModule extends AacModule {
    private static final int MODE_HOLD = 0;
    private static final int MODE_TOGGLE = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_HOLD, "HOLD", "TOGGLE"));
    private final Setting speed = add(Setting.number("speed", 1.0, 0.1, 5.0, 0.1));
    private final Setting tracers = add(Setting.bool("tracers", false));
    private final Setting showHand = add(Setting.bool("show_hand", true));
    private final Setting disableOnDamage = add(Setting.bool("disable_on_damage", false));
    private final Setting verticalSpeed = add(Setting.number("vertical_speed", 1.0, 0.1, 5.0, 0.1));
    private final Setting allowInteract = add(Setting.bool("allow_interact", true));
    private final Setting allowPlacing = add(Setting.bool("allow_placing", true));
    private final Setting allowChatting = add(Setting.bool("allow_chatting", true));
    private boolean active;
    private final double[] position = new double[3];

    @Override
    public Category category() {
        return Category.RENDER;
    }

    @Override
    public String id() {
        return "freecam";
    }

    /** Updates the active state from a key press or release. */
    public void onKey(boolean pressed) {
        if (mode.asMode() == MODE_HOLD) {
            active = pressed;
        } else if (pressed) {
            active = !active;
        }
    }

    /** Returns whether free camera movement is active. */
    public boolean isActive() {
        return active;
    }

    /** Moves the camera position by the supplied delta when active. */
    public void move(double dx, double dy, double dz) {
        if (!active) {
            return;
        }
        double scale = speed.asNumber();
        position[0] += dx * scale;
        position[1] += dy * scale;
        position[2] += dz * scale;
    }

    /** Places the camera at an absolute world position when starting free camera. */
    public void setPosition(double x, double y, double z) {
        position[0] = x;
        position[1] = y;
        position[2] = z;
    }

    /** Horizontal movement direction for yaw and forward/strafe input in Minecraft convention. */
    public static double[] moveVector(float yawDegrees, double forward, double strafe) {
        double yaw = Math.toRadians(yawDegrees);
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        return new double[] {
                -sin * forward - cos * strafe,
                cos * forward - sin * strafe
        };
    }

    /** Advances the camera by one client tick of movement input. */
    public void step(float yawDegrees, double forward, double strafe, double vertical) {
        if (!active) {
            return;
        }
        double[] horizontal = moveVector(yawDegrees, forward, strafe);
        move(horizontal[0] * 0.215, vertical * 0.215 * verticalSpeed.asNumber(),
                horizontal[1] * 0.215);
    }

    /** Returns a copy of the current camera position. */
    public double[] position() {
        return new double[] {position[0], position[1], position[2]};
    }

    /** Disables free camera movement and returns its position to the origin. */
    public void reset() {
        active = false;
        position[0] = 0.0;
        position[1] = 0.0;
        position[2] = 0.0;
    }

    /** Returns whether the local player's hand is rendered while in free camera. */
    public boolean showHand() {
        return showHand.asBool();
    }

    /** Returns whether free camera disables when the player takes damage. */
    public boolean disableOnDamage() {
        return disableOnDamage.asBool();
    }

    /** Returns the vertical movement speed multiplier. */
    public float verticalSpeed() {
        return (float) verticalSpeed.asNumber();
    }

    /** Returns whether interaction packets are allowed while in free camera. */
    public boolean allowInteract() {
        return allowInteract.asBool();
    }

    /** Returns whether block placing is allowed while in free camera. */
    public boolean allowPlacing() {
        return allowPlacing.asBool();
    }

    /** Returns whether chatting is allowed while in free camera. */
    public boolean allowChatting() {
        return allowChatting.asBool();
    }

    /** Returns whether free camera tracers are enabled. */
    public boolean tracers() {
        return tracers.asBool();
    }

    @Override
    public void onDamage(GameApi game) {
        if (isEnabled() && active && disableOnDamage.asBool()) {
            setEnabled(false);
        }
    }

    @Override
    protected void onDisable() {
        reset();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        reset();
    }
}
