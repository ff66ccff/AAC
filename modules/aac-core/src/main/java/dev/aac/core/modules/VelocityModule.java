package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a knockback scaling decision for the game bridge. */
public final class VelocityModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;
    private static final int MODE_CANCEL = 2;
    private static final int MODE_REVERSE = 3;
    private static final int MODE_JUMP = 4;

    private final Setting horizontal = add(Setting.number("horizontal", 75.0, 0.0, 100.0, 5.0));
    private final Setting vertical = add(Setting.number("vertical", 100.0, 0.0, 100.0, 5.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT,
            "LEGIT", "STATIC", "CANCEL", "REVERSE", "JUMP"));
    private final Setting onlyWhileHurt = add(Setting.bool("only_while_hurt", false));
    private final Setting minHurtTime = add(Setting.number("min_hurt_time", 0.0, 0.0, 10.0, 1.0));
    private final Setting maxHurtTime = add(Setting.number("max_hurt_time", 10.0, 0.0, 10.0, 1.0));
    private final Setting onlyWhileMoving = add(Setting.bool("only_while_moving", false));
    private final Setting disableWhileBack = add(Setting.bool("disable_while_back", false));
    private final Setting onlyWhileTargeting = add(Setting.bool("only_while_targeting", false));
    private final Setting jumpChance = add(Setting.number("jump_chance", 0.0, 0.0, 100.0, 5.0));
    private final Setting jumpCooldown = add(Setting.number("jump_cooldown", 10.0, 0.0, 40.0, 1.0)
            .visibleWhen(() -> this.jumpChance.asNumber() > 0.0));

    private Rng rng = new Rng();
    private long lastJumpTick = Long.MIN_VALUE;

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "velocity";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /** Returns whether the bridge should apply the configured velocity scaling. */
    public boolean shouldModify(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (disableWhileBack.asBool() && game.backKeyDown()) {
            return false;
        }
        if (onlyWhileMoving.asBool() && !game.forwardKeyDown() && !game.isSprinting()) {
            return false;
        }
        int hurt = game.playerHurtTime();
        if (onlyWhileHurt.asBool() && hurt <= 0) {
            return false;
        }
        int hurtLow = Math.min(minHurtTime.asInt(), maxHurtTime.asInt());
        int hurtHigh = Math.max(minHurtTime.asInt(), maxHurtTime.asInt());
        if (hurt < hurtLow || hurt > hurtHigh) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        if (mode.asMode() == MODE_JUMP) {
            long tick = game.tickCount();
            if (lastJumpTick == Long.MIN_VALUE || tick - lastJumpTick >= jumpCooldown.asInt()) {
                double pct = jumpChance.asNumber() > 0.0 ? jumpChance.asNumber() : 100.0;
                if (rng.chance(pct / 100.0)) {
                    game.jump();
                    lastJumpTick = tick;
                }
            }
        } else if (jumpChance.asNumber() > 0.0) {
            long tick = game.tickCount();
            if (lastJumpTick == Long.MIN_VALUE || tick - lastJumpTick >= jumpCooldown.asInt()) {
                if (rng.chance(jumpChance.asNumber() / 100.0)) {
                    game.jump();
                    lastJumpTick = tick;
                }
            }
        }
        return true;
    }

    /** Returns true when knockback reduction should only happen while targeting an enemy. */
    public boolean isOnlyWhileTargeting() {
        return onlyWhileTargeting.asBool();
    }

    /** Returns scaled motion as {@code {x, z, y}} without changing the input values. */
    public double[] modify(double motionX, double motionZ, double motionY) {
        int selected = mode.asMode();
        if (selected == MODE_CANCEL) {
            return new double[] {0.0, 0.0, 0.0};
        }
        double[] multiplier = currentMultiplier();
        if (selected == MODE_REVERSE) {
            return new double[] {
                    -motionX * multiplier[0],
                    -motionZ * multiplier[0],
                    motionY * multiplier[1]
            };
        }
        if (selected == MODE_JUMP) {
            return new double[] {
                    motionX * multiplier[0],
                    motionZ * multiplier[0],
                    0.0
            };
        }
        return new double[] {
                motionX * multiplier[0],
                motionZ * multiplier[0],
                motionY * multiplier[1]
        };
    }

    /** Returns the current horizontal and vertical multipliers. */
    public double[] currentMultiplier() {
        double horizontalFactor = horizontal.asNumber() / 100.0;
        if (mode.asMode() == MODE_LEGIT) {
            horizontalFactor += rng.range(-0.03, 0.03);
        }
        horizontalFactor = clamp(horizontalFactor, 0.0, 1.0);
        return new double[] {horizontalFactor, vertical.asNumber() / 100.0};
    }

    @Override
    public void onDisable() {
        lastJumpTick = Long.MIN_VALUE;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        rng = new Rng(System.nanoTime());
        lastJumpTick = Long.MIN_VALUE;
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}
