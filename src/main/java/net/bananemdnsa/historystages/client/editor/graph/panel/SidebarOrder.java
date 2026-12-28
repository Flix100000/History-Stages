package net.bananemdnsa.historystages.client.editor.graph.panel;

import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.look.Look;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Order of the stages inside one sidebar section or folder. */
public final class SidebarOrder {

    /** @param col grid column of the stage's node, null when it has none placed */
    public record Entry(String key, String label, NodeState state, Integer col, Integer row) {}

    private SidebarOrder() {}

    private static final Comparator<Entry> BY_NAME =
            Comparator.comparing(Entry::label, String.CASE_INSENSITIVE_ORDER);

    private static final Comparator<Entry> BY_GRAPH = Comparator
            .comparing((Entry e) -> e.col() == null)
            .thenComparing(e -> e.col() == null ? 0 : e.col())
            .thenComparing(e -> e.row() == null ? 0 : e.row())
            .thenComparing(BY_NAME);

    // Enum order is already unlocked, reachable, locked, blocked.
    private static final Comparator<Entry> BY_STATE =
            Comparator.comparing(Entry::state).thenComparing(BY_NAME);

    public static List<Entry> sort(List<Entry> entries, Look.SidebarSort sort) {
        return order(entries, sort, false);
    }

    /** With {@code groupByState} the state always comes first, so each group's header is one run. */
    public static List<Entry> order(List<Entry> entries, Look.SidebarSort sort, boolean groupByState) {
        Comparator<Entry> c = switch (sort) {
            case NAME -> BY_NAME;
            case GRAPH -> BY_GRAPH;
            case STATE -> BY_STATE;
        };
        if (groupByState) c = Comparator.comparing(Entry::state).thenComparing(c);
        List<Entry> out = new ArrayList<>(entries);
        out.sort(c);
        return out;
    }

    /** Indices where a new state starts, for the group headers. */
    public static List<Integer> groupHeaders(List<Entry> sorted) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            if (i == 0 || sorted.get(i).state() != sorted.get(i - 1).state()) out.add(i);
        }
        return out;
    }
}
