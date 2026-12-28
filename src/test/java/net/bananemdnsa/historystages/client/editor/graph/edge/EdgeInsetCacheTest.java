package net.bananemdnsa.historystages.client.editor.graph.edge;

import net.bananemdnsa.historystages.client.editor.graph.node.NodeShapeGeometry;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EdgeInsetCacheTest {

    @Test
    void theSameShapeAndDirectionIsWorkedOutOnlyOnce() {
        AtomicInteger calls = new AtomicInteger();
        EdgeInsetCache cache = new EdgeInsetCache((shape, dx, dy) -> {
            calls.incrementAndGet();
            return NodeShapeGeometry.edgeInset(shape, dx, dy);
        });

        float first = cache.inset("STAR", 0, -40);
        float again = cache.inset("STAR", 0, -7); // same direction, other length

        assertEquals(1, calls.get());
        assertEquals(first, again);
        assertEquals((float) NodeShapeGeometry.edgeInset("STAR", 0, -1), first, 1e-6);
    }

    @Test
    void otherShapesAndDirectionsAreWorkedOutSeparately() {
        AtomicInteger calls = new AtomicInteger();
        EdgeInsetCache cache = new EdgeInsetCache((shape, dx, dy) -> {
            calls.incrementAndGet();
            return NodeShapeGeometry.edgeInset(shape, dx, dy);
        });

        cache.inset("STAR", 0, -1);
        cache.inset("SHIELD", 0, -1);
        cache.inset("STAR", 1, 0);

        assertEquals(3, calls.get());
    }

    @Test
    void roundShapesNeverNeedWorkingOut() {
        AtomicInteger calls = new AtomicInteger();
        EdgeInsetCache cache = new EdgeInsetCache((shape, dx, dy) -> {
            calls.incrementAndGet();
            return 0.5;
        });

        assertEquals(1f, cache.inset("CIRCLE", 3, 4));
        assertEquals(1f, cache.inset("RECT", 3, 4));
        assertEquals(0, calls.get());
    }
}
