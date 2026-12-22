package net.bananemdnsa.historystages.client.editor.graph.edge;

import net.bananemdnsa.historystages.data.graph.look.Look;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EdgeFocusTest {

    @Test
    void onlyLinesOfTheHoveredStageStayFull() {
        assertEquals(1f, EdgeFocus.alpha("g:a", "g:b", "g:b", Look.HoverLines.HIGHLIGHT));
        assertEquals(1f, EdgeFocus.alpha("g:b", "g:c", "g:b", Look.HoverLines.HIGHLIGHT));
        assertEquals(EdgeFocus.FADED, EdgeFocus.alpha("g:a", "g:c", "g:b", Look.HoverLines.HIGHLIGHT));
    }

    @Test
    void nothingHoveredOrFeatureOffLeavesEveryLineFull() {
        assertEquals(1f, EdgeFocus.alpha("g:a", "g:c", null, Look.HoverLines.HIGHLIGHT));
        assertEquals(1f, EdgeFocus.alpha("g:a", "g:c", "g:b", Look.HoverLines.NOTHING));
    }

    @Test
    void touchesIsTrueOnlyWhileHighlighting() {
        assertTrue(EdgeFocus.touches("g:a", "g:b", "g:a", Look.HoverLines.HIGHLIGHT));
        assertFalse(EdgeFocus.touches("g:a", "g:b", "g:a", Look.HoverLines.NOTHING));
        assertFalse(EdgeFocus.touches("g:a", "g:b", null, Look.HoverLines.HIGHLIGHT));
    }

    /** The renderer calls this once per edge per frame; on a 300-stage graph garbage would show. */
    @Test
    void hoverCheckDoesNotAllocate() {
        Runtime rt = Runtime.getRuntime();
        float sink = 0;
        for (int i = 0; i < 200_000; i++) sink += EdgeFocus.alpha("g:a", "g:c", "g:b", Look.HoverLines.HIGHLIGHT);
        long before = rt.totalMemory() - rt.freeMemory();
        for (int i = 0; i < 1_000_000; i++) sink += EdgeFocus.alpha("g:a", "g:c", "g:b", Look.HoverLines.HIGHLIGHT);
        long grown = (rt.totalMemory() - rt.freeMemory()) - before;
        assertTrue(grown < 1_000_000, "allocated " + grown + " bytes; sink " + sink);
    }

    @Test
    void onlyOnHoverHidesEveryLineUntilAStageIsPointedAt() {
        assertEquals(0f, EdgeFocus.alpha("g:a", "g:b", null, Look.HoverLines.ONLY_ON_HOVER));
        assertEquals(0f, EdgeFocus.alpha("g:a", "g:c", "g:b", Look.HoverLines.ONLY_ON_HOVER));
        assertEquals(1f, EdgeFocus.alpha("g:a", "g:b", "g:b", Look.HoverLines.ONLY_ON_HOVER));
    }

    @Test
    void chainKeepsEveryLineLeadingUpToTheStageBright() {
        java.util.Map<String, java.util.List<String>> prereqs = java.util.Map.of(
                "g:d", java.util.List.of("g:c"),
                "g:c", java.util.List.of("g:a", "g:b"),
                "g:x", java.util.List.of("g:a"));
        java.util.Set<String> chain = EdgeFocus.chain("g:d", prereqs);
        assertEquals(java.util.Set.of("g:a", "g:b", "g:c", "g:d"), chain);
        assertEquals(1f, EdgeFocus.alpha("g:a", "g:c", "g:d", Look.HoverLines.CHAIN, chain));
        assertTrue(EdgeFocus.touches("g:b", "g:c", "g:d", Look.HoverLines.CHAIN, chain));
        assertEquals(EdgeFocus.CHAIN_FADED, EdgeFocus.alpha("g:a", "g:x", "g:d", Look.HoverLines.CHAIN, chain));
        // Outgoing lines of the hovered stage stay bright as in HIGHLIGHT.
        assertEquals(1f, EdgeFocus.alpha("g:d", "g:e", "g:d", Look.HoverLines.CHAIN, chain));
    }

    @Test
    void chainAlsoKeepsEverythingThatNeedsTheStageBright() {
        java.util.Map<String, java.util.List<String>> dependents = java.util.Map.of(
                "g:d", java.util.List.of("g:e"),
                "g:e", java.util.List.of("g:f"));
        java.util.Set<String> down = EdgeFocus.dependents("g:d", dependents);
        assertEquals(java.util.Set.of("g:d", "g:e", "g:f"), down);
        java.util.Set<String> up = java.util.Set.of("g:d");
        assertEquals(1f, EdgeFocus.alpha("g:e", "g:f", "g:d", Look.HoverLines.CHAIN, up, down));
        assertTrue(EdgeFocus.touches("g:e", "g:f", "g:d", Look.HoverLines.CHAIN, up, down));
        assertEquals(EdgeFocus.CHAIN_FADED, EdgeFocus.alpha("g:x", "g:f", "g:d", Look.HoverLines.CHAIN, up, down));
    }

    @Test
    void chainSurvivesACycle() {
        java.util.Map<String, java.util.List<String>> prereqs = java.util.Map.of(
                "g:a", java.util.List.of("g:b"), "g:b", java.util.List.of("g:a"));
        assertEquals(java.util.Set.of("g:a", "g:b"), EdgeFocus.chain("g:a", prereqs));
    }
}
