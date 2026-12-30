package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/**
 * Keeps the player sprinting while moving forward.
 *
 * <p>In {@code LEGIT} mode the module only requests sprint while the forward key is held,
 * optionally keeping an already active sprint for a moment when the player slows down
 * ({@code keep_on_slow}). In {@code ALWAYS} mode it can also keep sprinting without the
 * forward key unless {@code only_forward} is set. The module never spams
 * {@code setSprinting(true)}: it only calls it when the player is not sprinting yet.</p>
 */
public final class SprintModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_ALWAYS = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT, "LEGIT", "ALWAYS"));
    private final Setting keepOnSlow = add(Setting.bool("keep_on_slow", false)
            .visibleWhen(() -> mode.asMode() == MODE_LEGIT));
    private final Setting onlyForward = add(Setting.bool("only_forward", true)
            .visibleWhen(() -> mode.asMode() == MODE_ALWAYS));
    private final Setting pauseOnSneak = add(Setting.bool("pause_on_sneak", false));
    private final Setting pauseOnUse = add(Setting.bool("pause_on_use", false));
    private final Setting pauseOnAttack = add(Setting.bool("pause_on_attack", false));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting requestDelay = add(Setting.number("request_delay", 0.0, 0.0, 10.0, 1.0));

    private Rng rng = new Rng();
    private boolean lastWanted;
    private int requests;
    private boolean hasRequestTick;
    private long lastRequestTick;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "sprint";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    @Override
    protected void onDisable() {
        lastWanted = false;
        hasRequestTick = false;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastWanted = false;
        requests = 0;
        hasRequestTick = false;
        lastRequestTick = 0L;
    }

    @Override
    public void onTick(GameApi game) {
        if (!isEnabled() || !game.inWorld()) {
            return;
        }
        boolean forward = game.forwardKeyDown();
        boolean want;
        if (mode.asMode() == MODE_ALWAYS) {
            want = forward || !onlyForward.asBool();
        } else {
            want = forward || (keepOnSlow.asBool() && game.isSprinting());
        }
        if (want && pauseOnSneak.asBool() && game.isSneaking()) {
            want = false;
        }
        if (want && pauseOnUse.asBool() && game.useKeyDown()) {
            want = false;
        }
        if (want && pauseOnAttack.asBool() && game.attackKeyDown()) {
            want = false;
        }
        lastWanted = want;
        if (!want || game.isSprinting()) {
            return;
        }
        long tick = game.tickCount();
        if (hasRequestTick && tick - lastRequestTick < requestDelay.asInt()) {
            return;
        }
        if (chance.asNumber() < 100.0 && !rng.chance(chance.asNumber() / 100.0)) {
            return;
        }
        game.setSprinting(true);
        requests++;
        lastRequestTick = tick;
        hasRequestTick = true;
    }

    /** Returns how many {@code setSprinting(true)} requests were issued since the last world leave. */
    public int sprintRequests() {
        return requests;
    }

    /** Returns whether sprinting was wanted on the last tick. */
    public boolean lastWanted() {
        return lastWanted;
    }
}
