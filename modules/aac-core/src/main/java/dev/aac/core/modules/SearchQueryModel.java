package dev.aac.core.modules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** Parses and evaluates include and exclude search terms for block IDs. */
public final class SearchQueryModel {
    private SearchQueryModel() {
    }

    /** Immutable parsed search query. */
    public static final class Query {
        public final List<String> include;
        public final List<String> exclude;

        /** Creates a query with immutable copies of the supplied terms. */
        public Query(List<String> include, List<String> exclude) {
            this.include = immutableCopy(include);
            this.exclude = immutableCopy(exclude);
        }

        private static List<String> immutableCopy(List<String> values) {
            if (values == null || values.isEmpty()) {
                return Collections.emptyList();
            }
            return Collections.unmodifiableList(new ArrayList<String>(values));
        }
    }

    /** Parses comma or whitespace separated include and exclude terms. */
    public static Query parse(String text) {
        LinkedHashSet<String> include = new LinkedHashSet<String>();
        LinkedHashSet<String> exclude = new LinkedHashSet<String>();
        if (text != null) {
            String trimmed = text.trim();
            if (!trimmed.isEmpty()) {
                String[] tokens = trimmed.split("[,\\s]+");
                for (String token : tokens) {
                    if (token.length() > 1 && token.charAt(0) == '-') {
                        exclude.add(token.substring(1).toLowerCase(Locale.ROOT));
                    } else if (!token.isEmpty()) {
                        include.add(token.toLowerCase(Locale.ROOT));
                    }
                }
            }
        }
        return new Query(new ArrayList<String>(include), new ArrayList<String>(exclude));
    }

    /** Returns whether a block ID satisfies a parsed query. */
    public static boolean matches(Query query, String blockId) {
        if (query == null || blockId == null || blockId.trim().isEmpty()) {
            return false;
        }
        String target = blockId.toLowerCase(Locale.ROOT);
        for (String term : query.exclude) {
            if (target.contains(term)) {
                return false;
            }
        }
        if (query.include.isEmpty()) {
            return true;
        }
        for (String term : query.include) {
            if (target.contains(term)) {
                return true;
            }
        }
        return false;
    }

    /** Parses and evaluates a query in one call. */
    public static boolean matches(String text, String blockId) {
        return matches(parse(text), blockId);
    }
}
