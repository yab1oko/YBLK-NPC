package com.ksorgh.yblknpc.client.gui.editor.search;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Immutable, language-independent search data. No Minecraft state is touched while matching. */
public final class SettingsSearch {
    public record Document(int id, List<String> names, String details) {
        public Document {
            names = names.stream().map(SettingsSearch::normalize).filter(s -> !s.isEmpty()).distinct().toList();
            details = normalize(details);
        }
    }

    public record Match(int id, int score, boolean similar) { }

    private record Word(String text, String stem, boolean russian) {
        Word(String text) { this(text, SettingsSearch.stem(text), text.chars().anyMatch(c -> c >= 'а' && c <= 'я')); }
    }

    private record Text(String text, List<Word> words) {
        Text(String text) { this(text, SettingsSearch.words(text).stream().map(Word::new).toList()); }
    }

    private record Indexed(int id, List<Text> names, Text details) { }
    private record Query(Text text, List<Text> aliases) { }

    private final List<Indexed> documents;
    private final List<List<Text>> synonyms;

    public SettingsSearch(List<Document> documents, List<List<String>> synonyms) {
        this.documents = documents.stream().map(document -> new Indexed(document.id(), document.names().stream()
                .map(Text::new).toList(), new Text(document.details()))).toList();
        this.synonyms = synonyms.stream().map(group -> group.stream().map(SettingsSearch::normalize).map(Text::new).toList()).toList();
    }

    public List<Match> find(String input, int limit) {
        String query = normalize(input);
        if (query.isBlank()) {
            return List.of();
        }
        List<Query> queries = variants(input).stream().map(variant -> {
            Text text = new Text(variant);
            List<Text> aliases = new ArrayList<>();
            for (List<Text> group : synonyms) {
                if (group.stream().anyMatch(alias -> alias.text().equals(variant) || stem(alias.text()).equals(stem(variant)))) aliases.addAll(group);
            }
            return new Query(text, aliases);
        }).toList();
        List<Match> matches = new ArrayList<>();
        for (Indexed document : documents) {
            int score = Integer.MAX_VALUE;
            for (Query variant : queries) {
                score = Math.min(score, score(document, variant));
            }
            if (score < 1000) {
                matches.add(new Match(document.id(), score, score >= 300));
            }
        }
        matches.sort(Comparator.comparingInt(Match::score).thenComparingInt(Match::id));
        return matches.stream().limit(limit).toList();
    }

    public List<String> highlightTerms(String input) {
        Set<String> terms = new LinkedHashSet<>();
        for (String variant : variants(input)) {
            terms.addAll(words(variant));
            for (List<Text> group : synonyms) {
                if (group.stream().anyMatch(alias -> alias.text().equals(variant))) {
                    group.forEach(alias -> terms.addAll(words(alias.text())));
                }
            }
        }
        return List.copyOf(terms);
    }

    /** Suggestions are deliberately separate from matches, so a poor match is never presented as a good one. */
    public List<Match> closest(String input, int limit) {
        if (normalize(input).isBlank()) return List.of();
        List<String> queries = variants(input);
        List<Match> suggestions = new ArrayList<>();
        for (Indexed document : documents) {
            int best = 1000;
            for (String query : queries) {
                for (Text name : document.names()) {
                    if (!name.text().isEmpty()) best = Math.min(best, 1000 * distance(query, name.text()) / Math.max(query.length(), name.text().length()));
                }
            }
            suggestions.add(new Match(document.id(), 1000 + best, true));
        }
        suggestions.sort(Comparator.comparingInt(Match::score).thenComparingInt(Match::id));
        return suggestions.stream().limit(limit).toList();
    }

    private static List<String> variants(String input) {
        // Translate the physical keys before dropping punctuation: ';' is the Russian letter 'ж', for example.
        String source = Normalizer.normalize(input, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        Set<String> variants = new LinkedHashSet<>();
        variants.add(normalize(source));
        variants.add(normalize(layout(source, false)));
        variants.add(normalize(layout(source, true)));
        variants.remove("");
        return List.copyOf(variants);
    }

    private static int score(Indexed document, Query query) {
        int best = 1000;
        String value = query.text().text();
        for (Text name : document.names()) {
            if (name.text().equals(value)) return 0;
            if (name.text().startsWith(value)) best = Math.min(best, 20);
            for (Word word : name.words()) if (word.text().startsWith(value)) best = Math.min(best, 40);
            if (name.text().contains(value)) best = Math.min(best, 60);
            if (tokenCost(query.text(), name, false) == 0) best = Math.min(best, 80);
        }
        if (best <= 80) return best;
        if (document.details().text().contains(value)) best = Math.min(best, 150);
        if (tokenCost(query.text(), document.details(), false) == 0) best = Math.min(best, 180);
        // Expand only an entire query token/group, never substrings ("hp" must not match unrelated words).
        for (Text alias : query.aliases()) {
            for (Text name : document.names()) {
                if (tokenCost(alias, name, false) == 0) best = Math.min(best, 120);
            }
            if (tokenCost(alias, document.details(), false) == 0) best = Math.min(best, 200);
        }
        if (best < 300) return best;
        for (Text name : document.names()) {
            int cost = tokenCost(query.text(), name, true);
            if (cost < 1000) best = Math.min(best, 300 + cost);
        }
        if (best == 1000 && value.length() >= 4 && tokenCost(query.text(), document.details(), true) < 1000) best = 500;
        return best;
    }

    private static int tokenCost(Text query, Text text, boolean fuzzy) {
        if (query.words().isEmpty() || text.words().isEmpty()) return 1000;
        int total = 0;
        for (Word q : query.words()) {
            int best = 1000;
            for (Word candidate : text.words()) {
                if (q.russian() != candidate.russian()) continue;
                if (candidate.text().equals(q.text()) || candidate.stem().equals(q.stem())
                        || (q.text().length() >= 3 && candidate.text().startsWith(q.text()))) {
                    best = 0;
                    break;
                }
                if (!fuzzy || Math.min(q.text().length(), candidate.text().length()) < 4) continue;
                int tolerance = Math.min(q.text().length(), candidate.text().length()) >= 8 ? 2 : 1;
                if (Math.abs(q.text().length() - candidate.text().length()) <= tolerance) {
                    int cost = distance(q.text(), candidate.text());
                    if (cost <= tolerance) best = Math.min(best, cost);
                }
                if (Math.min(q.stem().length(), candidate.stem().length()) >= 4
                        && Math.abs(q.stem().length() - candidate.stem().length()) <= tolerance) {
                    int cost = distance(q.stem(), candidate.stem());
                    if (cost <= tolerance) best = Math.min(best, cost);
                }
            }
            if (best == 1000) return 1000;
            total += best;
        }
        return total;
    }

    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replace('ё', 'е')
                .replaceAll("[^\\p{L}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }

    private static List<String> words(String text) {
        return text.isBlank() ? List.of() : List.of(text.split(" "));
    }

    private static String stem(String word) {
        if (word.length() < 5) return word;
        String[] endings = word.matches(".*[а-я].*")
                ? new String[]{"иями", "ение", "ения", "ость", "ости", "ами", "ого", "ему", "ыми", "ий", "ый", "ая", "ое", "ые", "ов", "ев", "ам", "ям", "ах", "ях", "ом", "ем", "ой", "ей", "ы", "и", "а", "я", "у", "ю", "е", "о", "ь"}
                : new String[]{"ments", "ment", "ing", "ies", "ed", "es", "s"};
        for (String ending : endings) {
            if (word.endsWith(ending) && word.length() - ending.length() >= 3) {
                return word.substring(0, word.length() - ending.length());
            }
        }
        return word;
    }

    /** Optimal string alignment Damerau distance: a swapped pair is one typo. */
    public static int distance(String a, String b) {
        int[] previousPrevious = new int[b.length() + 1];
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) previous[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(previous[j] + 1, current[j - 1] + 1), previous[j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    current[j] = Math.min(current[j], previousPrevious[j - 2] + 1);
                }
            }
            int[] spare = previousPrevious;
            previousPrevious = previous;
            previous = current;
            current = spare;
        }
        return previous[b.length()];
    }

    private static String layout(String text, boolean russianToEnglish) {
        String english = "`qwertyuiop[]asdfghjkl;'zxcvbnm,.";
        String russian = "ёйцукенгшщзхъфывапролджэячсмитьбю";
        String from = russianToEnglish ? russian : english;
        String to = russianToEnglish ? english : russian;
        StringBuilder result = new StringBuilder();
        for (char c : text.toCharArray()) {
            int index = from.indexOf(c);
            result.append(index < 0 ? c : to.charAt(index));
        }
        return result.toString();
    }
}
