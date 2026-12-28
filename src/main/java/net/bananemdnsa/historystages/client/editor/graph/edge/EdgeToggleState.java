package net.bananemdnsa.historystages.client.editor.graph.edge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * What the lines popup shows and changes for one stage: every line into or out of it, each
 * with a tick for "drawn".
 *
 * <p>A hidden line is stored on its target stage only. So unticking an outgoing line writes into
 * the <em>other</em> stage's list, and {@link #changedTargets} hands back the full new list of
 * every stage that is affected.
 */
public final class EdgeToggleState {

    public record Row(String otherKey, boolean incoming, boolean visible) {}

    private final String nodeKey;
    private final List<Row> initial;
    private final List<Row> rows;

    private EdgeToggleState(String nodeKey, List<Row> rows) {
        this.nodeKey = nodeKey;
        this.initial = List.copyOf(rows);
        this.rows = new ArrayList<>(rows);
    }

    /**
     * @param edges  every line in the graph as {fromKey, toKey}
     * @param hidden (fromKey, toKey) → true when that line is currently not drawn
     */
    public static EdgeToggleState of(String nodeKey, List<String[]> edges, BiPredicate<String, String> hidden) {
        List<Row> rows = new ArrayList<>();
        for (String[] edge : edges) {
            String from = edge[0], to = edge[1];
            if (to.equals(nodeKey)) rows.add(new Row(from, true, !hidden.test(from, to)));
            else if (from.equals(nodeKey)) rows.add(new Row(to, false, !hidden.test(from, to)));
        }
        rows.sort(Comparator.comparing((Row r) -> !r.incoming()).thenComparing(Row::otherKey));
        return new EdgeToggleState(nodeKey, rows);
    }

    public List<Row> rows() {
        return List.copyOf(rows);
    }

    public void toggle(int index) {
        Row row = rows.get(index);
        rows.set(index, new Row(row.otherKey(), row.incoming(), !row.visible()));
    }

    public void setGroup(boolean incoming, boolean visible) {
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (row.incoming() == incoming) rows.set(i, new Row(row.otherKey(), incoming, visible));
        }
    }

    /**
     * Target graph key → that stage's complete new hidden list, for each stage whose list differs
     * from {@code currentHiddenFrom}. Empty when nothing changed.
     */
    public Map<String, List<String>> changedTargets(Function<String, List<String>> currentHiddenFrom) {
        Map<String, List<String>> lists = new LinkedHashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            Row now = rows.get(i);
            if (now.visible() == initial.get(i).visible()) continue;
            String target = now.incoming() ? nodeKey : now.otherKey();
            String from = now.incoming() ? now.otherKey() : nodeKey;
            List<String> list = lists.computeIfAbsent(target, k -> new ArrayList<>(currentHiddenFrom.apply(k)));
            if (now.visible()) list.remove(from);
            else if (!list.contains(from)) list.add(from);
        }
        lists.entrySet().removeIf(e -> e.getValue().equals(currentHiddenFrom.apply(e.getKey())));
        return lists;
    }
}
