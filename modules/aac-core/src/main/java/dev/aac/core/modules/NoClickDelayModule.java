package dev.aac.core.modules;

import dev.aac.core.human.Rng;
import dev.aac.core.modules.combat.ClickDelayModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Configures the randomized delay between consecutive clicks. */
public final class NoClickDelayModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "LEGIT", "STATIC"));
    private final Setting minClicks = add(Setting.number("min_clicks", 8, 1, 30, 1));
    private final Setting maxClicks = add(Setting.number("max_clicks", 12, 1, 30, 1));
    private final Setting enabledDelay = add(Setting.bool("enabled_delay", true));
    private final Setting chance = add(Setting.number("chance", 100, 0, 100, 1));
    private final Setting delayTicks = add(Setting.number("delay_ticks", 0, 0, 10, 1));
    private final Setting onlyWhileHolding = add(Setting.bool("only_while_holding", false));
    private final Setting onlyWhileMoving = add(Setting.bool("only_while_moving", false));
    private final Setting breakBlocks = add(Setting.bool("break_blocks", true));
    private final Setting useItems = add(Setting.bool("use_items", true));
    private final ClickDelayModel model = new ClickDelayModel();
    private Rng chanceRng = new Rng();
    private long extraBlockedUntil;

    /** Creates the module with its default click delay settings. */
    public NoClickDelayModule() {
        syncModel();
    }

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "no_click_delay";
    }

    /** Replaces the model's random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        model.setRngForTests(rng);
    }

    /** Replaces the chance roll source for deterministic tests. */
    public void setChanceRngForTests(Rng rng) {
        if (rng != null) {
            chanceRng = rng;
        }
    }

    private Rng chanceSource() {
        return chanceRng;
    }

    /** Returns whether a click is allowed at the given time. */
    public boolean canClick(long nanoTime) {
        syncModel();
        if (!isEnabled() || !enabledDelay.asBool() || chance.asNumber() <= 0.0) {
            return true;
        }
        if (nanoTime < extraBlockedUntil) {
            return false;
        }
        return model.canClick(nanoTime);
    }

    /** Records an allowed click, or passes it through when delay enforcement is inactive. */
    public boolean onClick(long nanoTime) {
        syncModel();
        if (!isEnabled() || !enabledDelay.asBool() || chance.asNumber() <= 0.0) {
            return true;
        }
        if (nanoTime < extraBlockedUntil || !model.canClick(nanoTime)) {
            return false;
        }
        double percent = chance.asNumber();
        if (percent < 100.0 && !chanceSource().chance(percent / 100.0)) {
            return true;
        }
        boolean clicked = model.onClick(nanoTime);
        if (clicked) {
            int ticks = delayTicks.asInt();
            extraBlockedUntil = ticks > 0 ? nanoTime + ticks * 50_000_000L : 0L;
        }
        return clicked;
    }

    /** Returns the remaining cooldown in milliseconds. */
    public int clicksUntilNext(long nanoTime) {
        syncModel();
        if (!isEnabled() || !enabledDelay.asBool() || chance.asNumber() <= 0.0) {
            return 0;
        }
        int modelMs = model.clicksUntilNext(nanoTime);
        int extraMs = 0;
        if (extraBlockedUntil > nanoTime) {
            long remaining = extraBlockedUntil - nanoTime;
            extraMs = (int) ((remaining + 999_999L) / 1_000_000L);
        }
        return Math.max(modelMs, extraMs);
    }

    /** Returns whether the gate settings allow delay enforcement in this state. */
    public boolean shouldApply(boolean holding, boolean moving) {
        if (onlyWhileHolding.asBool() && !holding) {
            return false;
        }
        if (onlyWhileMoving.asBool() && !moving) {
            return false;
        }
        return true;
    }

    /** Returns whether the gate settings allow enforcement for mining or item use. */
    public boolean shouldApplyFor(boolean mining, boolean usingItem) {
        if (mining && !breakBlocks.asBool()) {
            return false;
        }
        if (usingItem && !useItems.asBool()) {
            return false;
        }
        return true;
    }

    public String modeName() {
        return mode.asModeName();
    }

    public double chance() {
        return chance.asNumber();
    }

    public int delayTicks() {
        return delayTicks.asInt();
    }

    public boolean onlyWhileHolding() {
        return onlyWhileHolding.asBool();
    }

    public boolean onlyWhileMoving() {
        return onlyWhileMoving.asBool();
    }

    public boolean breakBlocks() {
        return breakBlocks.asBool();
    }

    public boolean useItems() {
        return useItems.asBool();
    }

    @Override
    protected void onEnable() {
        syncModel();
    }

    @Override
    protected void onDisable() {
        model.reset();
        extraBlockedUntil = 0L;
    }

    private void syncModel() {
        model.setRange(minClicks.asInt(), maxClicks.asInt());
        model.setEnabled(enabledDelay.asBool());
    }
}
