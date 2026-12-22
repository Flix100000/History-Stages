package net.bananemdnsa.historystages.client.editor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Finds config rows by what is written on them. Free of Minecraft classes, so it can be tested. */
public final class ConfigSearch {

    /**
     * @param section every heading above the row, without the tab's name
     * @param key     the technical key, searchable for people who know the toml file
     * @param group   rows sharing one are the same setting several times over and count as one hit;
     *                null for a row of its own
     */
    public record Row(int tab, String section, String label, String key, String group) {}

    private ConfigSearch() {}

    public static boolean isSearch(String query) {
        return query != null && !query.isBlank();
    }

    /** The rows holding every word of the query, in their given order. */
    public static List<Row> find(String query, List<Row> rows) {
        List<Row> out = new ArrayList<>();
        if (!isSearch(query)) return out;
        String[] words = words(query);
        Set<String> groups = new HashSet<>();
        for (Row row : rows) {
            String text = (row.section() + "\n" + row.label() + "\n" + row.key()).toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String word : words) all &= text.contains(word);
            if (all && (row.group() == null || groups.add(row.group()))) out.add(row);
        }
        return out;
    }

    public static int[] countPerTab(List<Row> hits, int tabs) {
        int[] out = new int[tabs];
        for (Row hit : hits) if (hit.tab() < tabs) out[hit.tab()]++;
        return out;
    }

    /** Where the query's words stand in a label, as {start, end} pairs in reading order. */
    public static List<int[]> marks(String label, String query) {
        List<int[]> out = new ArrayList<>();
        if (!isSearch(query)) return out;
        boolean[] marked = new boolean[label.length()];
        for (String word : words(query)) {
            for (int i = 0; i + word.length() <= label.length(); i++) {
                // Compared in place: lower-casing the label first could change its length.
                if (!label.regionMatches(true, i, word, 0, word.length())) continue;
                for (int k = 0; k < word.length(); k++) marked[i + k] = true;
            }
        }
        for (int i = 0; i < marked.length; i++) {
            if (!marked[i]) continue;
            int start = i;
            while (i < marked.length && marked[i]) i++;
            out.add(new int[]{start, i});
        }
        return out;
    }

    private static String[] words(String query) {
        return query.trim().toLowerCase(Locale.ROOT).split("\\s+");
    }
}
