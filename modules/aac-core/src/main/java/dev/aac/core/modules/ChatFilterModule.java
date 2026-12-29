package dev.aac.core.modules;

import dev.aac.core.modules.hud.ChatFilterModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.Arrays;
import java.util.StringJoiner;
import java.util.regex.Pattern;

/** Censors configured words or hides matching chat messages. */
public final class ChatFilterModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "CENSOR", "HIDE"));
    private final Setting words = add(Setting.text("words", "bad,toxic"));
    private final Setting caseSensitive = add(Setting.bool("case_sensitive", false));
    private final Setting filterOwn = add(Setting.bool("filter_own", true));

    private final ChatFilterModel model = new ChatFilterModel();
    private String syncedWords;
    private Pattern exactWords;

    /** Loads the initial word list before the first enable. */
    public ChatFilterModule() {
        syncWords();
    }

    @Override
    public Category category() {
        return Category.HUD;
    }

    @Override
    public String id() {
        return "chat_filter";
    }

    @Override
    protected void onEnable() {
        syncWords();
    }

    /** Replaces the comma-separated word list, ignoring blank entries. */
    public void setWordsText(String csv) {
        words.setText(csv);
        syncWords();
    }

    /** Returns whether a configured word occurs in the message. */
    public boolean matches(String message) {
        syncWords();
        if (!caseSensitive.asBool()) {
            return model.matches(message);
        }
        return message != null && exactWords != null && exactWords.matcher(message).find();
    }

    /** Censors matching words or hides the entire message in HIDE mode. */
    public String apply(String message) {
        if ("HIDE".equals(mode.asModeName())) {
            return matches(message) ? "" : message;
        }
        syncWords();
        if (!caseSensitive.asBool() || message == null || exactWords == null) {
            return model.filter(message);
        }
        return exactWords.matcher(message).replaceAll("***");
    }

    /** Returns whether the local player's messages should also be filtered. */
    public boolean filterOwn() {
        return filterOwn.asBool();
    }

    private void syncWords() {
        String csv = words.asText();
        if (csv.equals(syncedWords)) {
            return;
        }
        model.setWords(Arrays.asList(csv.split(",")));

        // The model only exposes case-insensitive matching. Keep its word order for exact matches.
        StringJoiner alternatives = new StringJoiner("|");
        for (String word : model.words()) {
            alternatives.add(Pattern.quote(word));
        }
        exactWords = model.words().isEmpty() ? null : Pattern.compile(alternatives.toString());
        syncedWords = csv;
    }
}
