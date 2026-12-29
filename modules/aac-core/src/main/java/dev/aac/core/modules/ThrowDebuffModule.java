package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Locale;

/** Decides when to throw a debuff potion at a nearby enemy. */
public final class ThrowDebuffModule extends AacModule {
    private static final String[] DEBUFFS = {"poison", "slowness", "weakness", "harming", "wither"};

    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting delay = add(Setting.number("delay", 4, 0, 20, 1));
    private final Setting health = add(Setting.number("health", 16.0, 1.0, 20.0, 0.5));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private Rng rng = new Rng();
    private long lastThrowTick = -1L;

    @Override
    public Category category() {
        return Category.INVENTORY;
    }

    @Override
    public String id() {
        return "throw_debuff";
    }

    /** Supplies a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns true for an approved throw and starts its cooldown at the current tick. */
    public boolean shouldThrow(String potionName, double enemyDistance, double ownHealth,
                               boolean enemyHasDebuff, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || enemyHasDebuff
                || enemyDistance <= 0.0 || enemyDistance > 12.0 || ownHealth < health.asNumber()
                || potionName == null) {
            return false;
        }
        long tick = game.tickCount();
        if (lastThrowTick >= 0L && tick - lastThrowTick < delay.asInt()) {
            return false;
        }
        if (!isDebuff(potionName) || !rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastThrowTick = tick;
        return true;
    }

    private static boolean isDebuff(String potionName) {
        String name = potionName.toLowerCase(Locale.ROOT);
        for (String debuff : DEBUFFS) {
            if (name.contains(debuff)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastThrowTick = -1L;
    }

    @Override
    protected void onDisable() {
        lastThrowTick = -1L;
    }
}
