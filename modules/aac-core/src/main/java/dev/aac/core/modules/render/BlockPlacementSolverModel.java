package dev.aac.core.modules.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Pure helpers for finding empty positions adjacent to a solid target block. */
public final class BlockPlacementSolverModel {
    /** Reads whether a block coordinate contains a solid block. */
    public interface WorldView {
        boolean isSolid(int x, int y, int z);
    }

    /** A placement position and the face of the target block it is adjacent to. */
    public static final class Placement {
        public final int x;
        public final int y;
        public final int z;
        public final int face;

        /** Creates a placement value. */
        public Placement(int x, int y, int z, int face) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.face = face;
        }
    }

    private BlockPlacementSolverModel() {
    }

    /** Returns empty adjacent positions in face order, or an empty list for a missing target. */
    public static List<Placement> candidates(int targetX, int targetY, int targetZ,
                                             WorldView world) {
        if (world == null || !world.isSolid(targetX, targetY, targetZ)) {
            return Collections.emptyList();
        }
        List<Placement> result = new ArrayList<Placement>();
        for (int face = BlockFaceModel.DOWN; face <= BlockFaceModel.EAST; face++) {
            int[] position = BlockFaceModel.placeAgainst(targetX, targetY, targetZ, face);
            if (!world.isSolid(position[0], position[1], position[2])) {
                result.add(new Placement(position[0], position[1], position[2], face));
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Returns the first adjacent empty position, or null when none is available. */
    public static Placement first(int targetX, int targetY, int targetZ, WorldView world) {
        List<Placement> placements = candidates(targetX, targetY, targetZ, world);
        return placements.isEmpty() ? null : placements.get(0);
    }
}
