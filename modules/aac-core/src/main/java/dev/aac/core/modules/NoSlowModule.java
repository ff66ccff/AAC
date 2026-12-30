package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides a pure decision for keeping sprint while using an item. */
public final class NoSlowModule extends AacModule {
    private static final int MODE_LEGIT = 0;
    private static final int MODE_STATIC = 1;
    private static final int MODE_NCP = 2;
    private static final int MODE_INTERACT = 3;
    private static final long NO_TICK = Long.MIN_VALUE;

    private final Setting mode = add(Setting.mode("mode", MODE_LEGIT,
            "LEGIT", "STATIC", "NCP", "INTERACT"));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 5.0, 1.0));
    private final Setting allowConsume = add(Setting.bool("allow_consume", true));
    private final Setting allowBlocking = add(Setting.bool("allow_blocking", true));
    private final Setting allowBow = add(Setting.bool("allow_bow", true));
    private final Setting slowAmount = add(Setting.number("slow_amount", 0.0, 0.0, 80.0, 5.0));
    private final Setting onlyWhileMoving = add(Setting.bool("only_while_moving", false));
    private final Setting pauseOnSneak = add(Setting.bool("pause_on_sneak", false));

    private Rng rng = new Rng();
    private long lastTick = NO_TICK;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "no_slow";
    }

    /** Pins a deterministic random source for tests. */
    public void setRngForTests(Rng source) {
        if (source != null) {
            rng = source;
        }
    }

    /** Returns whether the bridge should keep sprinting during item use. */
    public boolean shouldKeepSprinting(boolean usingItem, boolean sprintKeyDown, GameApi game) {
        return shouldKeepSprinting(usingItem, sprintKeyDown, "OTHER", game);
    }

    /**
     * Returns whether sprinting should be kept for the supplied item category
     * ({@code CONSUME}, {@code BLOCKING}, {@code BOW} or {@code OTHER}).
     */
    public boolean shouldKeepSprinting(boolean usingItem, boolean sprintKeyDown, String itemType,
                                       GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
            return false;
        }
        if (!usingItem || !sprintKeyDown) {
            return false;
        }
        if (!itemAllowed(itemType)) {
            return false;
        }
        if (onlyWhileMoving.asBool() && !game.forwardKeyDown() && !game.backKeyDown()) {
            return false;
        }
        if (pauseOnSneak.asBool() && game.isSneaking()) {
            return false;
        }
        long tick = game.tickCount();
        if (lastTick != NO_TICK && tick - lastTick < delay.asInt()) {
            return false;
        }
        if (!rng.chance(chance.asNumber() / 100.0)) {
            return false;
        }
        lastTick = tick;
        return true;
    }

    /** Returns whether the supplied item category is enabled. */
    public boolean itemAllowed(String itemType) {
        if (itemType == null) {
            return true;
        }
        String type = itemType.toUpperCase(java.util.Locale.ROOT);
        if (type.equals("CONSUME") || type.equals("EAT") || type.equals("DRINK")) {
            return allowConsume.asBool();
        }
        if (type.equals("BLOCKING") || type.equals("BLOCK") || type.equals("SHIELD")
                || type.equals("SWORD")) {
            return allowBlocking.asBool();
        }
        if (type.equals("BOW") || type.equals("CROSSBOW") || type.equals("TRIDENT")) {
            return allowBow.asBool();
        }
        return true;
    }

    /** Returns the configured slowdown percentage for the bridge. */
    public double slowAmount() {
        return slowAmount.asNumber();
    }

    /** Returns true when the packet-level NCP release/use refresh is selected. */
    public boolean isNcpMode() {
        return mode.asMode() == MODE_NCP;
    }

    /** Returns true when outgoing use-item placements should be redirected to a block. */
    public boolean isInteractMode() {
        return mode.asMode() == MODE_INTERACT;
    }

    /**
     * Returns the final movement factor for an affected item use, or a negative value when the
     * bridge should leave the client's vanilla slowdown untouched.
     */
    public double slowdownFactor(boolean usingItem, String itemType, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || !usingItem || !itemAllowed(itemType)) {
            return -1.0;
        }
        if (onlyWhileMoving.asBool() && !game.forwardKeyDown() && !game.backKeyDown()) {
            return -1.0;
        }
        if (pauseOnSneak.asBool() && game.isSneaking()) {
            return -1.0;
        }
        return Math.max(0.0, (100.0 - slowAmount.asNumber()) / 100.0);
    }

    /** Returns whether the NCP mode should refresh the server use state this tick. */
    public boolean shouldSendNcp(boolean usingItem, boolean moving, String itemType, GameApi game) {
        if (!isEnabled() || !isNcpMode() || game == null || !game.inWorld() || !usingItem
                || !moving || !itemAllowed(itemType)) {
            return false;
        }
        return !pauseOnSneak.asBool() || !game.isSneaking();
    }

    /** Returns whether an outgoing use-item place packet should be redirected in INTERACT mode. */
    public boolean shouldInterceptInteract(String itemType, GameApi game) {
        if (!isEnabled() || !isInteractMode() || game == null || !game.inWorld()
                || !itemAllowed(itemType)) {
            return false;
        }
        return !pauseOnSneak.asBool() || !game.isSneaking();
    }

    @Override
    protected void onEnable() {
        lastTick = NO_TICK;
    }

    @Override
    protected void onDisable() {
        lastTick = NO_TICK;
    }

    @Override
    public void onWorldLeave(GameApi game) {
        lastTick = NO_TICK;
    }
}
