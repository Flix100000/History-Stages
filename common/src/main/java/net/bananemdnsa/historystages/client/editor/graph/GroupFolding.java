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
 * <p>A folded group stands where its leftmost member stood, at the average row of its members,
 * and carries their combined state. Lines between two members vanish; lines from outside into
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

    /**
     * @param groupOf graph key → group id, for stages in a group
     * @param folded  ids of the groups to fold
     * @param labels  group id → caption of its folded node
     */
    public static StageGraphModel fold(StageGraphModel model, Map<String, String> groupOf, Set<String> folded,
                                       Map<String, String> labels) {
        if (folded.isEmpty()) return model;
        Map<String, List<StageGraphModel.Node>> members = new LinkedHashMap<>();
        for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
            String group = groupOf.get(e.getKey());
            if (group != null && folded.contains(group)) {
                members.computeIfAbsent(group, k -> new ArrayList<>()).add(e.getValue());
            }
        }
        if (members.isEmpty()) return model;

        Map<String, StageGraphModel.Node> nodes = new LinkedHashMap<>();
        for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
            String group = groupOf.get(e.getKey());
            if (group == null || !members.containsKey(group)) {
                nodes.put(e.getKey(), e.getValue());
            } else if (!nodes.containsKey(PREFIX + group)) {
                nodes.put(PREFIX + group, foldedNode(group, members.get(group), labels.getOrDefault(group, group)));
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
        return StageGraphModel.of(nodes, new ArrayList<>(edges.values()));
    }

    private static String mapKey(String key, Map<String, String> groupOf,
                                 Map<String, List<StageGraphModel.Node>> members) {
        String group = groupOf.get(key);
        return group != null && members.containsKey(group) ? PREFIX + group : key;
    }

    private static StageGraphModel.Node foldedNode(String group, List<StageGraphModel.Node> nodes, String label) {
        int minX = Integer.MAX_VALUE;
        long sumY = 0;
        String icon = "";
        for (StageGraphModel.Node n : nodes) {
            if (n.pos().x() < minX) {
                minX = n.pos().x();
                icon = n.icon();
            }
            sumY += n.pos().y();
        }
        int y = Math.round((float) sumY / nodes.size());
        return new StageGraphModel.Node("#" + PREFIX + group, false, new GraphPos(minX, y), state(nodes),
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
