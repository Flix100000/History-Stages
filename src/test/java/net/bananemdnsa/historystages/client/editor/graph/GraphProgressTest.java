package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.NodeState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.bananemdnsa.historystages.data.graph.NodeState.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphProgressTest {

    @Test
    void progressCountsOnlyTheStagesItIsGiven() {
        GraphProgress.Count c = GraphProgress.of(List.of(UNLOCKED, UNLOCKED, UNLOCKED, REACHABLE, LOCKED));
        assertEquals(3, c.unlocked());
        assertEquals(5, c.total());
        assertEquals(0.6f, c.fraction(), 1e-6);
    }

    @Test
    void blockedIsNotUnlocked() {
        assertEquals(0, GraphProgress.of(List.of(BLOCKED)).unlocked());
    }

    @Test
    void anEmptyGraphIsZeroNotNaN() {
        GraphProgress.Count c = GraphProgress.of(List.<NodeState>of());
        assertEquals(0, c.total());
        assertEquals(0f, c.fraction());
    }
}
