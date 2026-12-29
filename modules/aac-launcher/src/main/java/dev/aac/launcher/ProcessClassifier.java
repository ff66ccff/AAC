package dev.aac.launcher;

import java.util.Locale;

/** Identifies process names that commonly belong to Minecraft launchers. */
public final class ProcessClassifier {
    private static final String[] MINECRAFT_KEYWORDS = {
            "minecraft",
            "lunar",
            "cheatbreaker",
            "forge",
            "launchwrapper",
            "fabric"
    };

    private ProcessClassifier() {
    }

    public static boolean isLikelyMinecraft(String displayName, String commandLine) {
        return containsKeyword(displayName) || containsKeyword(commandLine);
    }

    private static boolean containsKeyword(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        String lower = value.toLowerCase(Locale.ROOT);
        for (String keyword : MINECRAFT_KEYWORDS) {
            if (lower.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
