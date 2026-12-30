package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides scaffold placement decisions and block facing geometry. */
public final class ScaffoldModule extends AacModule {
    private static final int MODE_NORMAL = 0;
    private static final int MODE_TOWER = 1;
    private static final int ROTATION_NONE = 0;
    private static final int ROTATION_STATIC = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_NORMAL, "NORMAL", "TOWER"));
    private final Setting rotation = add(Setting.mode("rotation", ROTATION_STATIC, "NONE", "STATIC"));
    private final Setting expand = add(Setting.number("expand", 0.0, 0.0, 2.0, 1.0));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 5.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting swing = add(Setting.bool("swing", true));
    private final Setting tower = add(Setting.bool("tower", true));
    private final Setting onlyWhileMoving = add(Setting.bool("only_while_moving", false));
    private final Setting allowAir = add(Setting.bool("allow_air", false));
    private final Setting timer = add(Setting.number("timer", 1.0, 0.1, 2.0, 0.05));
    private final Setting autoSwitch = add(Setting.bool("auto_switch", false));

    private Rng rng = new Rng();
    private boolean hasPlaceTick;
    private long lastPlaceTick;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "scaffold";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns the block directly below the given player foot position. */
    public static int[] blockBelow(double x, double y, double z) {
        return new int[] {(int) Math.floor(x), (int) Math.floor(y) - 1, (int) Math.floor(z)};
    }

    /** Returns the Minecraft yaw and pitch from the player's eye to a block center. */
    public static double[] facingYawPitch(double fromX, double fromY, double fromZ,
                                          int bx, int by, int bz) {
        double eyeY = fromY + 1.62;
        double dx = bx + 0.5 - fromX;
        double dy = by + 0.5 - eyeY;
        double dz = bz + 0.5 - fromZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double yaw = Math.atan2(dz, dx) * 180.0 / Math.PI - 90.0;
        while (yaw <= -180.0) {
            yaw += 360.0;
        }
        while (yaw > 180.0) {
            yaw -= 360.0;
        }
        double pitch = -Math.atan2(dy, horizontal) * 180.0 / Math.PI;
        return new double[] {yaw, pitch};
    }

    /** Returns row-major x/z offsets for the requested square expansion. */
    public static int[] expandOffsets(int expand) {
        if (expand <= 0) {
            return new int[0];
        }
        int width = expand * 2 + 1;
        int[] offsets = new int[width * width * 2];
        int index = 0;
        for (int dz = -expand; dz <= expand; dz++) {
            for (int dx = -expand; dx <= expand; dx++) {
                offsets[index++] = dx;
                offsets[index++] = dz;
            }
        }
        return offsets;
    }

    /** Returns whether a scaffold placement may be attempted on this tick. */
    public boolean shouldPlace(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!allowAir.asBool() && !isOnGround(game)) {
            return false;
        }
        if (onlyWhileMoving.asBool() && !game.forwardKeyDown() && !game.backKeyDown()) {
            return false;
        }
        long tick = game.tickCount();
        if (hasPlaceTick && tick - lastPlaceTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastPlaceTick = tick;
        hasPlaceTick = true;
        return true;
    }

    /** Returns the scaffold timer multiplier requested by the bridge. */
    public float timerSpeed() {
        return (float) timer.asNumber();
    }

    /** Returns whether the bridge should auto-select a block hotbar slot. */
    public boolean autoSwitch() {
        return autoSwitch.asBool();
    }

    /** Returns whether tower mode is permitted. */
    public boolean towerEnabled() {
        return tower.asBool();
    }

    /** Returns true when the selected mode is TOWER. */
    public boolean isTowerMode() {
        return mode.asMode() == MODE_TOWER;
    }

    /** Returns whether placement should use the static face rotation. */
    public boolean rotationStatic() {
        return rotation.asMode() == ROTATION_STATIC;
    }

    /** Returns whether placement should send an explicit swing. */
    public boolean swingEnabled() {
        return swing.asBool();
    }

    @Override
    protected void onDisable() {
        hasPlaceTick = false;
        lastPlaceTick = 0L;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        hasPlaceTick = false;
        lastPlaceTick = 0L;
    }

    private static boolean isOnGround(GameApi game) {
        double y = game.playerY();
        return !Double.isNaN(y) && !Double.isInfinite(y)
                && Math.abs(y - Math.floor(y)) < 1.0e-6;
    }
}
