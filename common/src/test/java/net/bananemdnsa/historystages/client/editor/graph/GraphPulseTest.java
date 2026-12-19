package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.NodeState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GraphPulseTest {

    @Test
    void phaseRisesToOneAtHalfPeriodAndFallsBack() {
        assertEquals(0f, GraphPulse.phase(0), 1e-3);
        assertEquals(1f, GraphPulse.phase(900), 1e-3);
        assertEquals(0f, GraphPulse.phase(1800), 1e-3);
    }

    @Test
    void borderColourBrightensTowardsWhiteAndKeepsAlpha() {
        assertEquals(0xFF000000, GraphPulse.borderColor(0xFF000000, 0f));
        int lit = GraphPulse.borderColor(0xFF000000, 1f);
        int expected = Math.round(255 * 0.45f);
        assertEquals(expected, (lit >> 16) & 0xFF);
        assertEquals(expected, (lit >> 8) & 0xFF);
        assertEquals(expected, lit & 0xFF);
        assertEquals(0x80, GraphPulse.borderColor(0x80DDBB44, 1f) >>> 24);
    }

    @Test
    void borderOnlyThickensOnNodesBigEnoughNotToFlicker() {
        assertEquals(2, GraphPulse.borderWidth(2, 8, 1f));
        assertEquals(2, GraphPulse.borderWidth(2, 20, 0.4f));
        assertEquals(3, GraphPulse.borderWidth(2, 20, 0.6f));
    }

    @Test
    void onlyAReachableStageWithNoOpenLineBreathes() {
        // L reads as reachable because "all online" cannot be checked here, but its line from G
        // is still open: it must not breathe. O has no prerequisites at all and does.
        Set<String> open = GraphPulse.targetsOfOpenLines(List.of(
                new GraphPulse.Line("i:l", false), new GraphPulse.Line("i:m", true)));

        assertEquals(Set.of("i:l"), open);
        assertFalse(GraphPulse.breathes(NodeState.REACHABLE, "i:l", open));
        assertTrue(GraphPulse.breathes(NodeState.REACHABLE, "i:o", open));
        assertTrue(GraphPulse.breathes(NodeState.REACHABLE, "i:m", open));
        assertFalse(GraphPulse.breathes(NodeState.LOCKED, "i:o", open));
        assertFalse(GraphPulse.breathes(NodeState.UNLOCKED, "i:o", open));
        assertFalse(GraphPulse.breathes(NodeState.BLOCKED, "i:o", open));
    }
}
