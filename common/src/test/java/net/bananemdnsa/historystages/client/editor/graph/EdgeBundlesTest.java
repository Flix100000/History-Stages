package net.bananemdnsa.historystages.client.editor.graph;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
