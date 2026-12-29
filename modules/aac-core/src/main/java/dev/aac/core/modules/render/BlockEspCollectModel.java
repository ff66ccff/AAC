package dev.aac.core.modules.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Collects matching block targets in stable nearest-first order. */
public final class BlockEspCollectModel {
    /** Immutable block position and identifier. */
    public static final class Block {
        public final String id;
        public final int x;
        public final int y;
        public final int z;

        public Block(String id, int x, int y, int z) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    /** Immutable block and its distance from the player. */
    public static final class Hit {
        public final Block block;
        public final double distance;

        public Hit(Block block, double distance) {
            this.block = block;
            this.distance = distance;
        }
    }

    private int maxBlocks = 256;
    private double maxDistance = 48.0D;
    private final Set<String> whitelist = new HashSet<String>();

    /** Replaces the whitelist with comma-separated, trimmed lowercase entries. */
    public void setWhitelist(String commaSeparated) {
        whitelist.clear();
        if (commaSeparated == null || commaSeparated.trim().isEmpty()) {
            return;
        }
        String[] entries = commaSeparated.split(",");
        for (String entry : entries) {
            String normalized = entry.trim().toLowerCase(Locale.ROOT);
            if (!normalized.isEmpty()) {
                whitelist.add(normalized);
            }
        }
    }

    /** Sets the maximum number of collected blocks, clamped to [1, 1024]. */
    public void setMaxBlocks(int n) {
        maxBlocks = n < 1 ? 1 : (n > 1024 ? 1024 : n);
    }

    /** Sets the maximum distance, clamped to [1, 256]. */
    public void setMaxDistance(double d) {
        if (Double.isNaN(d) || d < 1.0D) {
            maxDistance = 1.0D;
        } else if (d > 256.0D) {
            maxDistance = 256.0D;
        } else {
            maxDistance = d;
        }
    }

    /** Returns whether the identifier passes the current substring whitelist. */
    public boolean matches(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return false;
        }
        if (whitelist.isEmpty()) {
            return true;
        }
        String normalized = blockId.toLowerCase(Locale.ROOT);
        for (String entry : whitelist) {
            if (normalized.contains(entry)) {
                return true;
            }
        }
        return false;
    }

    /** Collects in-range matching blocks, sorted by distance and stable block fields. */
    public List<Hit> collect(List<Block> blocks, double px, double py, double pz) {
        List<Hit> hits = new ArrayList<Hit>();
        if (blocks == null) {
            return hits;
        }
        for (Block block : blocks) {
            if (block == null || !matches(block.id)) {
                continue;
            }
            double dx = px - (block.x + 0.5D);
            double dy = py - (block.y + 0.5D);
            double dz = pz - (block.z + 0.5D);
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance <= maxDistance) {
                hits.add(new Hit(block, distance));
            }
        }
        Collections.sort(hits, new Comparator<Hit>() {
            @Override
            public int compare(Hit left, Hit right) {
                int result = Double.compare(left.distance, right.distance);
                if (result != 0) {
                    return result;
                }
                result = Integer.compare(left.block.x, right.block.x);
                if (result != 0) {
                    return result;
                }
                result = Integer.compare(left.block.y, right.block.y);
                if (result != 0) {
                    return result;
                }
                result = Integer.compare(left.block.z, right.block.z);
                if (result != 0) {
                    return result;
                }
                return left.block.id.compareTo(right.block.id);
            }
        });
        if (hits.size() > maxBlocks) {
            return new ArrayList<Hit>(hits.subList(0, maxBlocks));
        }
        return hits;
    }
}
