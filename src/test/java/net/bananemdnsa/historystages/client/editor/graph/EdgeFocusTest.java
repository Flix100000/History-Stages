package net.bananemdnsa.historystages.client.editor.graph;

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
}
