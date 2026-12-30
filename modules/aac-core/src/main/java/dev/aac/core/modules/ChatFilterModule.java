package dev.aac.core.modules;

import dev.aac.core.modules.hud.ChatFilterModel;
import dev.aac.core.state.AacModule;
import dev.aac.core.state.Category;
import dev.aac.core.state.Setting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Censors configured words or hides matching chat messages. */
public final class ChatFilterModule extends AacModule {
    private final Setting mode = add(Setting.mode("mode", 0, "CENSOR", "HIDE", "REPLACE"));
    private final Setting words = add(Setting.text("words", "bad,toxic"));
    private final Setting caseSensitive = add(Setting.bool("case_sensitive", false));
    private final Setting filterOwn = add(Setting.bool("filter_own", true));
    private final Setting replacement = add(Setting.text("replacement", "***")
            .visibleWhen(() -> "REPLACE".equals(mode.asModeName())));
    private final Setting replacementColor = add(Setting.color("replacement_color", 0xFFFF5555));
    private final Setting boundary = add(Setting.mode("boundary", 0, "CONTAINS", "WORD"));
    private final Setting useRegex = add(Setting.bool("use_regex", false));
    private final Setting whitelist = add(Setting.text("whitelist", ""));
    private final Setting prefix = add(Setting.text("prefix", ""));
    private final Setting filterChat = add(Setting.bool("filter_chat", true));
    private final Setting filterCommands = add(Setting.bool("filter_commands", true));
    private final Setting notify = add(Setting.bool("notify", false));
    private final Setting antiSpam = add(Setting.bool("anti_spam", false));

    private final ChatFilterModel model = new ChatFilterModel();
    private String syncedWords;
    private Pattern exactWords;
    private String lastDroppedInput;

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
        lastDroppedInput = null;
    }

    @Override
    protected void onDisable() {
        lastDroppedInput = null;
    }

    /** Replaces the comma-separated word list, ignoring blank entries. */
    public void setWordsText(String csv) {
        words.setText(csv);
        syncWords();
    }

    /** Returns whether a configured word occurs in the message. */
    public boolean matches(String message) {
        if (message == null) {
            return false;
        }
        if (!prefixAllowed(message) || isWhitelisted(message)) {
            return false;
        }
        syncWords();
        if (useRegex.asBool()) {
            Pattern pattern = compilePattern();
            return pattern != null && pattern.matcher(message).find();
        }
        if ("WORD".equals(boundary.asModeName())) {
            Pattern pattern = compilePattern();
            return pattern != null && pattern.matcher(message).find();
        }
        if (!caseSensitive.asBool()) {
            return model.matches(message);
        }
        return exactWords != null && exactWords.matcher(message).find();
    }

    /** Censors matching words, replaces them, or hides the entire message in HIDE mode. */
    public String apply(String message) {
        if ("HIDE".equals(mode.asModeName())) {
            if (matches(message)) {
                return "";
            }
            return message;
        }
        if (message == null) {
            return "";
        }
        if (!prefixAllowed(message) || isWhitelisted(message)) {
            return message;
        }
        if (!matches(message)) {
            return message;
        }
        syncWords();
        String original = message;
        String result;
        if ("REPLACE".equals(mode.asModeName())) {
            Pattern pattern = compilePattern();
            if (pattern == null) {
                return message;
            }
            String replacementText = replacement.asText();
            result = pattern.matcher(message).replaceAll(
                    Matcher.quoteReplacement(replacementText == null ? "" : replacementText));
        } else if (!caseSensitive.asBool() && !useRegex.asBool()
                && "CONTAINS".equals(boundary.asModeName())) {
            result = model.filter(message);
        } else {
            Pattern pattern = compilePattern();
            if (pattern == null) {
                return message;
            }
            result = pattern.matcher(message).replaceAll("***");
        }
        if (!result.equals(original)) {
            if (antiSpam.asBool()) {
                if (original.equals(lastDroppedInput)) {
                    return "";
                }
                lastDroppedInput = original;
            }
        }
        return result;
    }

    /** Returns whether the local player's messages should also be filtered. */
    public boolean filterOwn() {
        return filterOwn.asBool();
    }

    public boolean filterChat() {
        return filterChat.asBool();
    }

    public boolean filterCommands() {
        return filterCommands.asBool();
    }

    /** Returns whether a message from the given channel (command or chat) is filtered. */
    public boolean filterChannel(boolean command) {
        return command ? filterCommands.asBool() : filterChat.asBool();
    }

    public String replacement() {
        return replacement.asText();
    }

    public int replacementColor() {
        return replacementColor.asColor();
    }

    public String boundaryMode() {
        return boundary.asModeName();
    }

    public boolean useRegex() {
        return useRegex.asBool();
    }

    public String whitelist() {
        return whitelist.asText();
    }

    public String prefixFilter() {
        return prefix.asText();
    }

    public boolean notifyEnabled() {
        return notify.asBool();
    }

    public boolean antiSpam() {
        return antiSpam.asBool();
    }

    private boolean prefixAllowed(String message) {
        String required = prefix.asText();
        return required == null || required.isEmpty() || message.startsWith(required);
    }

    private boolean isWhitelisted(String message) {
        String csv = whitelist.asText();
        if (csv == null || csv.trim().isEmpty()) {
            return false;
        }
        String lower = message.toLowerCase(Locale.ROOT);
        for (String entry : csv.split(",")) {
            String trimmed = entry.trim();
            if (!trimmed.isEmpty() && lower.contains(trimmed.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private Pattern compilePattern() {
        List<String> entries = model.words();
        if (entries.isEmpty()) {
            return null;
        }
        boolean word = "WORD".equals(boundary.asModeName());
        boolean regex = useRegex.asBool();
        StringBuilder alternatives = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                alternatives.append('|');
            }
            String expr = regex ? entries.get(i) : Pattern.quote(entries.get(i));
            if (word) {
                alternatives.append("(?<![A-Za-z0-9_])(?:").append(expr)
                        .append(")(?![A-Za-z0-9_])");
            } else {
                alternatives.append(expr);
            }
        }
        int flags = caseSensitive.asBool() ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        try {
            return Pattern.compile(alternatives.toString(), flags);
        } catch (PatternSyntaxException exception) {
            return null;
        }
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
