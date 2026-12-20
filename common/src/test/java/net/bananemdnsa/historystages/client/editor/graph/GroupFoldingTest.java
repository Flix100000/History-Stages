package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.NodeState;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupFoldingTest {

    private static StageGraphModel.Node node(String id, int x, int y, NodeState state) {
        return new StageGraphModel.Node(id, false, new GraphPos(x, y), state, false, id, "");
    }

    /** start -> a -> b -> end, start -> b; a and b form "mid". */
    private static StageGraphModel model() {
        Map<String, StageGraphModel.Node> nodes = new LinkedHashMap<>();
        nodes.put("g:start", node("start", 0, 0, NodeState.UNLOCKED));
        nodes.put("g:a", node("a", 2, 0, NodeState.UNLOCKED));
        nodes.put("g:b", node("b", 4, 2, NodeState.REACHABLE));
        nodes.put("g:end", node("end", 6, 0, NodeState.LOCKED));
        return StageGraphModel.of(nodes, List.of(
                new StageGraphModel.Edge("g:start", "g:a", true, false),
                new StageGraphModel.Edge("g:a", "g:b", true, false),
                new StageGraphModel.Edge("g:start", "g:b", true, true),
                new StageGraphModel.Edge("g:b", "g:end", false, false)));
    }

    private static final Map<String, String> GROUPS = Map.of("g:a", "mid", "g:b", "mid");

    @Test
    void aFoldedGroupIsOneNodeWithMergedLines() {
        StageGraphModel folded = GroupFolding.fold(model(), GROUPS, Set.of("mid"), Map.of("mid", "Middle (2)"));

        assertEquals(Set.of("g:start", "group:mid", "g:end"), folded.nodes().keySet());
        StageGraphModel.Node group = folded.nodes().get("group:mid");
        assertEquals("Middle (2)", group.label());
        assertEquals(2, group.pos().x(), "at its leftmost member");
        assertEquals(0, group.pos().y(), "on its lane's top row");
        assertEquals(NodeState.REACHABLE, group.state());

        assertEquals(2, folded.edges().size(), "the inner line is gone, the two lines in are one");
        StageGraphModel.Edge in = folded.edges().get(0);
        assertEquals("g:start", in.fromKey());
        assertEquals("group:mid", in.toKey());
        assertTrue(in.satisfied());
        assertFalse(in.orGroup(), "OR only while every merged line was OR");
        assertEquals("group:mid", folded.edges().get(1).fromKey());
    }

    @Test
    void nothingFoldedLeavesTheModelAlone() {
        StageGraphModel m = model();
        assertSame(m, GroupFolding.fold(m, GROUPS, Set.of(), Map.of()));
        assertSame(m, GroupFolding.fold(m, GROUPS, Set.of("other"), Map.of()));
    }

    @Test
    void groupKeysAreRecognised() {
        assertTrue(GroupFolding.isGroupKey("group:mid"));
        assertFalse(GroupFolding.isGroupKey("g:mid"));
        assertEquals("mid", GroupFolding.groupId("group:mid"));
        assertEquals(null, GroupFolding.groupId(null));
    }

    @Test
    void stateIsDoneOnlyWhenEveryMemberIs() {
        assertEquals(NodeState.UNLOCKED, GroupFolding.state(List.of(node("x", 0, 0, NodeState.UNLOCKED))));
        assertEquals(NodeState.BLOCKED, GroupFolding.state(List.of(
                node("x", 0, 0, NodeState.UNLOCKED), node("y", 0, 0, NodeState.BLOCKED))));
        assertEquals(NodeState.LOCKED, GroupFolding.state(List.of(
                node("x", 0, 0, NodeState.UNLOCKED), node("y", 0, 0, NodeState.LOCKED))));
    }

    @Test
    void aLaneOfItsOwnShrinksAndWhatIsBelowMovesUp() {
        // Lane "mid" holds rows 2..4 alone; "end" sits below it on row 6.
        Map<String, StageGraphModel.Node> nodes = new LinkedHashMap<>();
        nodes.put("g:start", node("start", 0, 0, NodeState.UNLOCKED));
        nodes.put("g:a", node("a", 2, 2, NodeState.UNLOCKED));
        nodes.put("g:b", node("b", 6, 4, NodeState.LOCKED));
        nodes.put("g:end", node("end", 8, 6, NodeState.LOCKED));
        StageGraphModel m = StageGraphModel.of(nodes, List.of());

        GroupFolding.Result r = GroupFolding.foldLanes(m, GROUPS, Set.of("mid"), Map.of());
        assertEquals(2, r.model().nodes().get("group:mid").pos().y());
        assertEquals(4, r.model().nodes().get("g:end").pos().y(), "two rows given back");
        assertEquals(2, r.rowShift().get("g:end"));
        assertEquals(0, r.model().nodes().get("g:start").pos().y());
        GroupFolding.Card card = r.cards().get("group:mid");
        assertEquals(2, card.minX());
        assertEquals(6, card.maxX());
        assertEquals(1, card.unlocked());
        assertEquals(2, card.members().size());
    }

    @Test
    void aLaneSharedWithOtherStagesKeepsItsHeight() {
        Map<String, StageGraphModel.Node> nodes = new LinkedHashMap<>();
        nodes.put("g:a", node("a", 2, 2, NodeState.UNLOCKED));
        nodes.put("g:x", node("x", 4, 3, NodeState.LOCKED));
        nodes.put("g:b", node("b", 6, 4, NodeState.LOCKED));
        nodes.put("g:end", node("end", 8, 6, NodeState.LOCKED));
        GroupFolding.Result r = GroupFolding.foldLanes(StageGraphModel.of(nodes, List.of()), GROUPS,
                Set.of("mid"), Map.of());
        assertEquals(6, r.model().nodes().get("g:end").pos().y());
        assertTrue(r.rowShift().isEmpty());
    }
}
