package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.NodeState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Folds stage groups into single nodes for the view.
 *
 * <p>A folded group stands where its leftmost member stood, on its lane's top row, as a card
 * that reaches to its last member's column, and carries their combined state. Lines between two members vanish; lines from outside into
 * the group (or out of it) become one line per outside stage, met only when every line it stands
 * for was.
 */
public final class GroupFolding {

    /** Key prefix of a folded group's node; no stage key starts like this. */
    public static final String PREFIX = "group:";

    private GroupFolding() {}

    public static boolean isGroupKey(String key) {
        return key != null && key.startsWith(PREFIX);
    }

    public static String groupId(String key) {
        return isGroupKey(key) ? key.substring(PREFIX.length()) : null;
    }

    /** One folded group as the view draws it: a card from its first to its last member's column. */
    public record Card(String groupId, int minX, int maxX, List<NodeState> members) {
        public int unlocked() {
            int n = 0;
            for (NodeState s : members) if (s == NodeState.UNLOCKED) n++;
            return n;
        }
    }

    /**
     * The folded view: the model, a card per folded group, and how many rows each shown node was
     * moved up because a lane above it shrank. Dragging works on the real rows, so whoever saves
     * a position adds the shift back.
     */
    public record Result(StageGraphModel model, Map<String, Card> cards, Map<String, Integer> rowShift) {}

    /** As {@link #foldLanes}, the model alone. */
    public static StageGraphModel fold(StageGraphModel model, Map<String, String> groupOf, Set<String> folded,
                                       Map<String, String> labels) {
        return foldLanes(model, groupOf, folded, labels).model();
    }

    /**
     * Folds every group in {@code folded} into one node on its lane's top row, at its leftmost
     * member's column. A lane that holds nothing but its own members shrinks to that one row, and
     * everything below moves up by the rows it gave back; a lane that shares rows with other
     * stages (moved there by hand) keeps its height, so nothing lands on top of anything.
     *
     * @param groupOf graph key → group id, for stages in a group
     * @param folded  ids of the groups to fold
     * @param labels  group id → caption of its folded node
     */
    public static Result foldLanes(StageGraphModel model, Map<String, String> groupOf, Set<String> folded,
                                   Map<String, String> labels) {
        if (folded.isEmpty()) return new Result(model, Map.of(), Map.of());
        Map<String, List<StageGraphModel.Node>> members = new LinkedHashMap<>();
        for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
            String group = groupOf.get(e.getKey());
            if (group != null && folded.contains(group)) {
                members.computeIfAbsent(group, k -> new ArrayList<>()).add(e.getValue());
            }
        }
        if (members.isEmpty()) return new Result(model, Map.of(), Map.of());

        // Rows each folded lane gives back: only where no other stage sits inside its rows.
        Map<String, int[]> rows = new LinkedHashMap<>();
        for (Map.Entry<String, List<StageGraphModel.Node>> e : members.entrySet()) {
            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (StageGraphModel.Node n : e.getValue()) {
                min = Math.min(min, n.pos().y());
                max = Math.max(max, n.pos().y());
            }
            rows.put(e.getKey(), new int[]{min, max});
        }
        List<int[]> shrinking = new ArrayList<>();
        for (Map.Entry<String, int[]> lane : rows.entrySet()) {
            int[] r = lane.getValue();
            boolean alone = r[1] > r[0];
            for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
                if (!alone) break;
                String group = groupOf.get(e.getKey());
                if (lane.getKey().equals(group)) continue;
                int y = e.getValue().pos().y();
                if (y >= r[0] && y <= r[1]) alone = false;
            }
            if (alone) shrinking.add(r);
        }

        Map<String, Integer> shift = new LinkedHashMap<>();
        Map<String, StageGraphModel.Node> nodes = new LinkedHashMap<>();
        Map<String, Card> cards = new LinkedHashMap<>();
        for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
            String group = groupOf.get(e.getKey());
            if (group == null || !members.containsKey(group)) {
                StageGraphModel.Node n = e.getValue();
                int up = rowsAbove(n.pos().y(), shrinking);
                if (up > 0) {
                    shift.put(e.getKey(), up);
                    n = new StageGraphModel.Node(n.stageId(), n.individual(), new GraphPos(n.pos().x(), n.pos().y() - up),
                            n.state(), n.anonymous(), n.label(), n.icon());
                }
                nodes.put(e.getKey(), n);
            } else if (!nodes.containsKey(PREFIX + group)) {
                List<StageGraphModel.Node> list = members.get(group);
                int top = rows.get(group)[0];
                StageGraphModel.Node card = foldedNode(group, list, labels.getOrDefault(group, group), top);
                int up = rowsAbove(top, shrinking);
                if (up > 0) {
                    card = new StageGraphModel.Node(card.stageId(), false, new GraphPos(card.pos().x(), top - up),
                            card.state(), false, card.label(), card.icon());
                }
                nodes.put(PREFIX + group, card);
                cards.put(PREFIX + group, card(group, list));
            }
        }

        Map<String, StageGraphModel.Edge> edges = new LinkedHashMap<>();
        for (StageGraphModel.Edge edge : model.edges()) {
            String from = mapKey(edge.fromKey(), groupOf, members);
            String to = mapKey(edge.toKey(), groupOf, members);
            if (from.equals(to)) continue;
            String id = from + "->" + to;
            StageGraphModel.Edge old = edges.get(id);
            edges.put(id, old == null
                    ? new StageGraphModel.Edge(from, to, edge.satisfied(), edge.orGroup())
                    : new StageGraphModel.Edge(from, to, old.satisfied() && edge.satisfied(),
                            old.orGroup() && edge.orGroup()));
        }
        return new Result(StageGraphModel.of(nodes, new ArrayList<>(edges.values())), cards, shift);
    }

    /** Rows freed by shrunk lanes that lie wholly above {@code y}. */
    private static int rowsAbove(int y, List<int[]> shrinking) {
        int up = 0;
        for (int[] r : shrinking) if (r[1] < y) up += r[1] - r[0];
        return up;
    }

    private static Card card(String group, List<StageGraphModel.Node> list) {
        List<StageGraphModel.Node> sorted = new ArrayList<>(list);
        sorted.sort(java.util.Comparator.comparingInt((StageGraphModel.Node n) -> n.pos().x())
                .thenComparingInt(n -> n.pos().y()));
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        List<NodeState> states = new ArrayList<>();
        for (StageGraphModel.Node n : sorted) {
            minX = Math.min(minX, n.pos().x());
            maxX = Math.max(maxX, n.pos().x());
            states.add(n.state());
        }
        return new Card(group, minX, maxX, List.copyOf(states));
    }

    private static String mapKey(String key, Map<String, String> groupOf,
                                 Map<String, List<StageGraphModel.Node>> members) {
        String group = groupOf.get(key);
        return group != null && members.containsKey(group) ? PREFIX + group : key;
    }

    private static StageGraphModel.Node foldedNode(String group, List<StageGraphModel.Node> nodes, String label, int row) {
        int minX = Integer.MAX_VALUE;
        String icon = "";
        for (StageGraphModel.Node n : nodes) {
            if (n.pos().x() < minX) {
                minX = n.pos().x();
                icon = n.icon();
            }
        }
        return new StageGraphModel.Node("#" + PREFIX + group, false, new GraphPos(minX, row), state(nodes),
                false, label, icon);
    }

    /**
     * Done when every member is, next up when any member is researchable, otherwise blocked when
     * any member is blocked, otherwise locked.
     */
    static NodeState state(List<StageGraphModel.Node> nodes) {
        boolean allUnlocked = true, anyReachable = false, anyBlocked = false;
        for (StageGraphModel.Node n : nodes) {
            allUnlocked &= n.state() == NodeState.UNLOCKED;
            anyReachable |= n.state() == NodeState.REACHABLE;
            anyBlocked |= n.state() == NodeState.BLOCKED;
        }
        if (allUnlocked) return NodeState.UNLOCKED;
        if (anyReachable) return NodeState.REACHABLE;
        return anyBlocked ? NodeState.BLOCKED : NodeState.LOCKED;
    }
}
