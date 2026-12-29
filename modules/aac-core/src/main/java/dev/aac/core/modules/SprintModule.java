package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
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

    private boolean lastWanted;
    private int requests;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "sprint";
    }

    @Override
    protected void onDisable() {
        lastWanted = false;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastWanted = false;
        requests = 0;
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
        lastWanted = want;
        if (!want || game.isSprinting()) {
            return;
        }
        game.setSprinting(true);
        requests++;
    }

    /** Returns how many {@code setSprinting(true)} requests were issued since the last world leave. */
    public int sprintRequests() {
        return requests;
    }
}
