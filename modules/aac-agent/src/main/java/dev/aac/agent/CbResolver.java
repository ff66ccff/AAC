package dev.aac.agent;

import java.util.ArrayList;
import java.util.List;

/**
 * Resolves CheatBreaker's obfuscated tick method. CB renames every class and member, but
 * the structure of {@code Minecraft} is stable: the tick method is a no-argument
 * {@code void} instance method, and the class declares fields typed like
 * {@code EntityPlayerSP}/{@code WorldClient}. We score every no-arg void method by the
 * field types it touches and pick the best match. The result is verified by the hook
 * logger: if the tick fires, the plan is right.
 */
public final class CbResolver {
    private CbResolver() {}

    /** Candidate description used for diagnostics and by tests without a class file. */
    public static final class Candidate {
        public final String name;
        public final String descriptor;
        public final int score;

        public Candidate(String name, String descriptor, int score) {
            this.name = name;
            this.descriptor = descriptor;
            this.score = score;
        }
    }

    /**
     * Picks the method that looks most like {@code Minecraft#runTick()V} from the given
     * simple descriptors ({"name", "()V", "score"} triples built by the scanner).
     */
    public static Candidate best(List<String[]> raw) {
        Candidate best = null;
        for (String[] row : raw) {
            if (row.length < 3) continue;
            if (!"()V".equals(row[1])) continue;
            int score;
            try {
                score = Integer.parseInt(row[2]);
            } catch (NumberFormatException e) {
                continue;
            }
            if (best == null || score > best.score) best = new Candidate(row[0], row[1], score);
        }
        return best;
    }

    public static List<String[]> emptyRows() {
        return new ArrayList<>();
    }
}
