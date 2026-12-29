package dev.aac.core.modules;

import dev.aac.core.game.GameApi;
import dev.aac.core.human.Rng;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

/** Provides pure placement decisions for blocks surrounding the player. */
public final class BlockInModule extends AacModule {
    private static final int MODE_SURROUND = 0;
    private static final int MODE_OP = 1;

    private final Setting mode = add(Setting.mode("mode", MODE_SURROUND, "SURROUND", "OP"));
    private final Setting delay = add(Setting.number("delay", 0.0, 0.0, 5.0, 1.0));
    private final Setting blocks = add(Setting.number("blocks", 2.0, 1.0, 4.0, 1.0));
    private final Setting chance = add(Setting.number("chance", 100.0, 0.0, 100.0, 5.0));

    private Rng rng = new Rng();
    private boolean hasPlaceTick;
    private long lastPlaceTick;

    @Override
    public Category category() {
        return Category.MOVEMENT;
    }

    @Override
    public String id() {
        return "block_in";
    }

    /** Replaces the random source for deterministic tests. */
    public void setRngForTests(Rng rng) {
        if (rng != null) {
            this.rng = rng;
        }
    }

    /**
     * Returns flattened {@code dx,dz} pairs around the player in fixed order.
     * For {@code blocks=1}, the result contains {@code {1,0},{-1,0}}; for
     * {@code blocks=2}, it contains the first four pairs; for {@code blocks=3},
     * the first six pairs; and for {@code blocks=4}, all eight pairs. Values
     * below one return an empty array and values above four return all pairs.
     */
    public static int[] offsetOffsets(int blocks) {
        int[][] offsets = {
                {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
        };
        if (blocks <= 0) {
            return new int[0];
        }
        int pairCount = Math.min(blocks * 2, offsets.length);
        int[] result = new int[pairCount * 2];
        for (int i = 0; i < pairCount; i++) {
            result[i * 2] = offsets[i][0];
            result[i * 2 + 1] = offsets[i][1];
        }
        return result;
    }

    /** Returns whether a block placement may be attempted on this tick. */
    public boolean shouldPlace(GameApi game) {
        if (!isEnabled() || game == null || !game.inWorld()) {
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

    @Override
    protected void onDisable() {
        clearPlaceState();
    }

    @Override
    public void onWorldLeave(GameApi game) {
        clearPlaceState();
    }

    private void clearPlaceState() {
        hasPlaceTick = false;
        lastPlaceTick = 0L;
    }
}
