package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides pure bot suspicion checks for candidates supplied by the game bridge. */
public final class AntiBotModule extends AacModule {
    private static final int MODE_HYPIXEL = 0;
    private static final int MODE_HYPIXEL_2 = 1;
    private static final int MODE_CUSTOM = 2;

    private final Setting mode = add(Setting.mode("mode", MODE_HYPIXEL,
            "HYPIXEL", "HYPIXEL_2", "CUSTOM"));
    private final Setting onlyGround = add(Setting.bool("only_ground", false)
            .visibleWhen(() -> mode.asMode() == MODE_CUSTOM));
    private final Setting ticks = add(Setting.number("ticks", 20.0, 0.0, 200.0, 5.0)
            .visibleWhen(() -> mode.asMode() == MODE_CUSTOM));
    private final Setting checkName = add(Setting.bool("check_name", true));
    private final Setting checkPing = add(Setting.bool("check_ping", true)
            .visibleWhen(() -> mode.asMode() != MODE_CUSTOM));
    private final Setting checkTicks = add(Setting.bool("check_ticks", true)
            .visibleWhen(() -> mode.asMode() != MODE_CUSTOM));
    private final Setting minTicks = add(Setting.number("min_ticks", 10.0, 0.0, 200.0, 5.0)
            .visibleWhen(() -> mode.asMode() != MODE_CUSTOM && checkTicks.asBool()));
    private final Setting checkArmor = add(Setting.bool("check_armor", true)
            .visibleWhen(() -> mode.asMode() == MODE_HYPIXEL_2));
    private final Setting checkDuplicate = add(Setting.bool("check_duplicate", true)
            .visibleWhen(() -> mode.asMode() == MODE_HYPIXEL_2));

    @Override
    public Category category() {
        return Category.COMBAT;
    }

    @Override
    public String id() {
        return "anti_bot";
    }

    /**
     * Snapshot of the candidate facts needed by the pure bot checks. The name is retained for
     * bridge callers and diagnostics; name format is supplied separately as a parsed fact.
     */
    public static final class Candidate {
        public final String name;
        public final boolean nameIsValidFormat;
        public final int ticksExisted;
        public final boolean hasArmor;
        public final boolean hasPing;
        public final boolean sameNameAsOtherWithDifferentUuid;
        public final boolean movesErratically;

        /** Creates a snapshot of the facts observed by the bridge. */
        public Candidate(String name, boolean nameIsValidFormat, int ticksExisted, boolean hasArmor,
                         boolean hasPing, boolean sameNameAsOtherWithDifferentUuid,
                         boolean movesErratically) {
            this.name = name;
            this.nameIsValidFormat = nameIsValidFormat;
            this.ticksExisted = ticksExisted;
            this.hasArmor = hasArmor;
            this.hasPing = hasPing;
            this.sameNameAsOtherWithDifferentUuid = sameNameAsOtherWithDifferentUuid;
            this.movesErratically = movesErratically;
        }
    }

    /**
     * Returns whether the candidate matches the selected bot suspicion rules. Disabled modules,
     * missing candidates, null game access, and players outside a world are never flagged.
     * HYPIXEL flags invalid name format, missing ping, or fewer than 10 existed ticks.
     * HYPIXEL_2 adds missing armor and a duplicate name with a different UUID. CUSTOM flags
     * invalid name format or fewer than the configured ticks; when only_ground is enabled,
     * it also flags candidates whose movesErratically fact is false, which is the bridge's
     * movement/ground approximation.
     */
    public boolean isBot(Candidate candidate, GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld() || candidate == null) {
            return false;
        }
        if (checkName.asBool() && !candidate.nameIsValidFormat) {
            return true;
        }
        if (mode.asMode() == MODE_CUSTOM) {
            return candidate.ticksExisted < Math.max(0, ticks.asInt())
                    || (onlyGround.asBool() && !candidate.movesErratically);
        }
        if (checkPing.asBool() && !candidate.hasPing) {
            return true;
        }
        if (checkTicks.asBool() && candidate.ticksExisted < minTicks.asInt()) {
            return true;
        }
        return mode.asMode() == MODE_HYPIXEL_2
                && ((checkArmor.asBool() && !candidate.hasArmor)
                || (checkDuplicate.asBool() && candidate.sameNameAsOtherWithDifferentUuid));
    }
}
