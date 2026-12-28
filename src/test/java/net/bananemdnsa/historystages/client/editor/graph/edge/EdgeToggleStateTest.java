package net.bananemdnsa.historystages.client.editor.graph.edge;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class EdgeToggleStateTest {

    private static final List<String[]> EDGES = List.of(
            new String[]{"g:stone", "g:iron"},
            new String[]{"g:copper", "g:iron"},
            new String[]{"g:iron", "g:steel"},
            new String[]{"g:iron", "g:rails"},
            new String[]{"g:wood", "g:stone"});

    private static EdgeToggleState state() {
        return EdgeToggleState.of("g:iron", EDGES,
                (from, to) -> from.equals("g:iron") && to.equals("g:rails"));
    }

    private static final Function<String, List<String>> NOTHING_HIDDEN_YET = key ->
            key.equals("g:rails") ? List.of("g:iron") : List.of();

    private static int indexOf(EdgeToggleState state, String other) {
        List<EdgeToggleState.Row> rows = state.rows();
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).otherKey().equals(other)) return i;
        throw new AssertionError(other);
    }

    @Test
    void incomingRowsComeFirstAndHiddenLinesStartUnticked() {
        List<EdgeToggleState.Row> rows = state().rows();

        assertEquals(4, rows.size(), "lines not touching this stage stay out");
        assertEquals(List.of("g:copper", "g:stone", "g:rails", "g:steel"),
                rows.stream().map(EdgeToggleState.Row::otherKey).toList());
        assertTrue(rows.get(0).incoming());
        assertFalse(rows.get(2).incoming());
        assertFalse(rows.get(2).visible());
        assertTrue(rows.get(3).visible());
    }

    @Test
    void hidingAnIncomingLineWritesToThisStage() {
        EdgeToggleState state = state();
        state.toggle(indexOf(state, "g:stone"));

        assertEquals(Map.of("g:iron", List.of("g:stone")), state.changedTargets(NOTHING_HIDDEN_YET));
    }

    @Test
    void hidingAnOutgoingLineWritesToTheOtherStageAndKeepsWhatItHid() {
        EdgeToggleState state = state();
        state.toggle(indexOf(state, "g:steel"));

        Map<String, List<String>> changed = state.changedTargets(
                key -> key.equals("g:steel") ? List.of("g:other") : List.of());
        assertEquals(Map.of("g:steel", List.of("g:other", "g:iron")), changed);
    }

    @Test
    void showingAGroupAgainRemovesThisStageFromTheOtherList() {
        EdgeToggleState state = state();
        state.setGroup(false, true);

        assertTrue(state.rows().get(indexOf(state, "g:rails")).visible());
        assertEquals(Map.of("g:rails", List.of()), state.changedTargets(NOTHING_HIDDEN_YET));
    }

    @Test
    void togglingTwiceChangesNothing() {
        EdgeToggleState state = state();
        int stone = indexOf(state, "g:stone");
        state.toggle(stone);
        state.toggle(stone);

        assertTrue(state.changedTargets(NOTHING_HIDDEN_YET).isEmpty());
    }
}
