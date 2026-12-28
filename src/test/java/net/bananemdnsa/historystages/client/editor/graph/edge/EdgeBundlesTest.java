package net.bananemdnsa.historystages.client.editor.graph.edge;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EdgeBundlesTest {

    private static final Map<String, float[]> POS = Map.of(
            "a", new float[]{0, 0}, "b", new float[]{0, 100}, "c", new float[]{200, 50},
            "d", new float[]{400, 0}, "e", new float[]{400, 100});

    private static final EdgeBundles.Positions P = new EdgeBundles.Positions() {
        @Override
        public float x(String key) {
            return POS.get(key)[0];
        }

        @Override
        public float y(String key) {
            return POS.get(key)[1];
        }

        @Override
        public float reach(String key) {
            return 30f;
        }
    };

    @Test
    void linesIntoOneStageMergeOnTheSideTheyComeFrom() {
        // a -> c, b -> c, c -> d
        EdgeBundles.Result r = EdgeBundles.compute(List.of("a", "b", "c"), List.of("c", "c", "d"), P, true, false);
        assertEquals(1, r.trunks().size());
        EdgeBundles.Trunk t = r.trunks().get(0);
        assertEquals("c", t.nodeKey());
        assertTrue(t.atTarget());
        assertEquals(170f, t.jx());
        assertEquals(50f, t.jy());
        assertTrue(r.endsAtJunction(0) && r.endsAtJunction(1));
        assertFalse(r.endsAtJunction(2));
        assertFalse(r.startsAtJunction(0));
    }

    @Test
    void linesOutOfOneStageShareATrunk() {
        EdgeBundles.Result r = EdgeBundles.compute(List.of("c", "c"), List.of("d", "e"), P, true, true);
        assertEquals(1, r.trunks().size());
        EdgeBundles.Trunk t = r.trunks().get(0);
        assertFalse(t.atTarget());
        assertEquals(230f, t.jx());
        assertTrue(r.startsAtJunction(0) && r.startsAtJunction(1));
    }

    @Test
    void aSingleLineIsNeverBundled() {
        EdgeBundles.Result r = EdgeBundles.compute(List.of("a"), List.of("c"), P, true, true);
        assertTrue(r.trunks().isEmpty());
        assertFalse(r.endsAtJunction(0));
    }

    @Test
    void aShiftedResultMovesEveryJunctionAndKeepsTheRest() {
        EdgeBundles.Result r = EdgeBundles.compute(List.of("a", "b", "c"), List.of("c", "c", "d"), P, true, false);
        EdgeBundles.Result s = r.shifted(10f, -4f);

        for (int i = 0; i < 3; i++) {
            assertEquals(r.endsAtJunction(i), s.endsAtJunction(i));
            assertEquals(r.startsAtJunction(i), s.startsAtJunction(i));
            if (r.endsAtJunction(i)) {
                assertEquals(r.endX()[i] + 10f, s.endX()[i], 1e-4);
                assertEquals(r.endY()[i] - 4f, s.endY()[i], 1e-4);
            }
        }
        assertEquals(r.trunks().size(), s.trunks().size());
        EdgeBundles.Trunk before = r.trunks().get(0), after = s.trunks().get(0);
        assertEquals(before.jx() + 10f, after.jx(), 1e-4);
        assertEquals(before.jy() - 4f, after.jy(), 1e-4);
        assertEquals(before.nodeKey(), after.nodeKey());
        assertSame(r, r.shifted(0f, 0f));
    }
}
