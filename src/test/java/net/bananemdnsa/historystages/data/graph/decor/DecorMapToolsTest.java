package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/** Gesture over several objects, snapping, resizing, aligning and copying. */
class DecorMapToolsTest {

    private static final Function<String, double[]> STAGES = Map.of("g:a", new double[]{10, 10}, "g:b", new double[]{20, 0})::get;

    private static DecorObject img(String id, double x, double y, double w, double h) {
        return DecorObject.image(id, x, y, w, h, "a:textures/b.png");
    }

    // --- gesture ---

    @Test
    void aGestureMovesSeveralAndLeavesTheRest() {
        DecorObject a = img("a", 0, 0, 1, 1), b = img("b", 5, 5, 1, 1), c = img("c", 9, 9, 1, 1);
        DecorGesture g = new DecorGesture(List.of(a, c));
        g.updateAll(o -> o.withPos(o.x() + 1, o.y()));
        g.updateAll(o -> o.withPos(o.x() + 2, o.y())); // always from where they started
        assertEquals(List.of(a.withPos(2, 0), b, c.withPos(11, 9)), g.after(List.of(a, b, c)));
        assertEquals(List.of(a, b, c), g.before(g.after(List.of(a, b, c))));
    }

    @Test
    void anObjectDeletedMeanwhileDoesNotComeBack() {
        DecorObject a = img("a", 0, 0, 1, 1), c = img("c", 9, 9, 1, 1);
        DecorGesture g = new DecorGesture(List.of(a, c));
        g.updateAll(o -> o.withPos(1, 1));
        assertEquals(List.of(c.withPos(1, 1)), g.after(List.of(c)));
    }

    // --- snapping ---

    @Test
    void theCentreSnapsToALine() {
        DecorSnap.Result r = DecorSnap.move(3.05, 7.9, 1, 1, new double[]{3}, new double[]{}, 0.1);
        assertEquals(3, r.x(), 1e-9);
        assertEquals(3, r.guideX(), 1e-9);
        assertEquals(8, r.y(), 1e-9);       // no line near: the quarter grid
        assertTrue(Double.isNaN(r.guideY()));
    }

    @Test
    void anEdgeSnapsToALine() {
        DecorSnap.Result r = DecorSnap.move(4.06, 0, 1, 1, new double[]{3}, new double[]{}, 0.1);
        assertEquals(4, r.x(), 1e-9);
        assertEquals(3, r.guideX(), 1e-9);
    }

    @Test
    void theNearestLineWins() {
        DecorSnap.Result r = DecorSnap.move(3.02, 0, 1, 1, new double[]{2.95, 3.0, 3.08}, new double[]{}, 0.2);
        assertEquals(3.0, r.guideX(), 1e-9);
    }

    // --- resizing ---

    @Test
    void theOppositeSideStaysPut() {
        DecorObject r = DecorResize.apply(img("a", 0, 0, 2, 2), 1, 0, 3, 0, false, 0);
        assertEquals(4, r.w(), 1e-9);
        assertEquals(1, r.x(), 1e-9);
        assertEquals(-1, r.x() - r.w() / 2, 1e-9);
        assertEquals(2, r.h(), 1e-9);
    }

    @Test
    void pastTheLimitTheObjectStopsInsteadOfDrifting() {
        DecorObject r = DecorResize.apply(img("a", 0, 0, 2, 2), 1, 1, 500, 500, false, 0);
        assertEquals(DecorValidator.MAX_SIZE, r.w(), 1e-9);
        assertEquals(-1, r.x() - r.w() / 2, 1e-9);
        assertEquals(-1, r.y() - r.h() / 2, 1e-9);
        DecorObject small = DecorResize.apply(img("a", 0, 0, 2, 2), -1, 0, 50, 0, false, 0);
        assertEquals(DecorValidator.MIN_SIZE, small.w(), 1e-9);
        assertEquals(1, small.x() + small.w() / 2, 1e-9);
    }

    @Test
    void theShapeIsKeptUpToTheLimit() {
        for (int[] handle : new int[][]{{1, 0}, {0, -1}, {1, 1}, {-1, 1}}) {
            for (double far : new double[]{-300, -3, 0.2, 3, 7, 300}) {
                DecorObject r = DecorResize.apply(img("a", 0, 0, 4, 1), handle[0], handle[1],
                        handle[0] * far, handle[1] * far, true, 0.25);
                assertEquals(4, r.w() / r.h(), 1e-6);
                assertTrue(r.w() <= DecorValidator.MAX_SIZE + 1e-9 && r.h() >= DecorValidator.MIN_SIZE - 1e-9);
            }
        }
    }

    @Test
    void anIconStopsAtItsSmallerLimit() {
        DecorObject r = DecorResize.apply(DecorObject.icon("a", DecorObject.Kind.ITEM, 0, 0, 1, "a:b"), 1, 1, 90, 90, true, 0);
        assertEquals(DecorResize.MAX_ICON, r.w(), 1e-9);
        assertEquals(r.w(), r.h(), 1e-9);
    }

    @Test
    void aTurnedObjectKeepsItsOppositeSideToo() {
        DecorObject o = img("a", 0, 0, 2, 2).withRotation(90);
        DecorObject r = DecorResize.apply(o, 1, 0, 3, 0, false, 0);
        assertEquals(0, r.x(), 1e-9);
        assertEquals(1, r.y(), 1e-9);
    }

    // --- aligning ---

    private static List<double[]> boxes(double[]... b) {
        return List.of(b);
    }

    @Test
    void alignsToTheOuterEdge() {
        List<double[]> b = boxes(new double[]{0, 0, 2, 2}, new double[]{5, 5, 6, 6});
        assertArrayEquals(new double[]{-5, 0}, DecorAlign.LEFT.moves(b)[1], 1e-9);
        assertArrayEquals(new double[]{4, 0}, DecorAlign.RIGHT.moves(b)[0], 1e-9);
        assertArrayEquals(new double[]{0, -5}, DecorAlign.TOP.moves(b)[1], 1e-9);
        assertArrayEquals(new double[]{2, 0}, DecorAlign.CENTER.moves(b)[0], 1e-9);
    }

    @Test
    void spreadsAlongTheLongerAxisInOrder() {
        List<double[]> b = boxes(new double[]{9, 0, 11, 1}, new double[]{0, 0, 2, 1}, new double[]{1, 0, 3, 1});
        double[][] m = DecorAlign.SPREAD.moves(b);
        assertArrayEquals(new double[]{0, 0}, m[0], 1e-9);
        assertArrayEquals(new double[]{0, 0}, m[1], 1e-9);
        assertArrayEquals(new double[]{3.5, 0}, m[2], 1e-9);
    }

    // --- copying ---

    @Test
    void aCopyLandsUnderTheMouseAndKeepsItsPins() {
        DecorObject pinned = img("a", 1, 0, 1, 1).withPin("g:a").withLocked(true); // at 11, 10
        DecorObject free = img("b", 13, 10, 1, 1);
        DecorClipboard clip = DecorClipboard.of(List.of(pinned, free), STAGES);
        List<DecorObject> out = clip.at(0, 0, STAGES);
        // Their middle was 12, 10.
        assertArrayEquals(new double[]{-1, 0}, DecorLayout.position(out.get(0), STAGES), 1e-9);
        assertArrayEquals(new double[]{1, 0}, DecorLayout.position(out.get(1), STAGES), 1e-9);
        assertEquals("g:a", out.get(0).pin());
        assertFalse(out.get(0).extra().locked());
    }

    @Test
    void aCopyWithALostStageIsStillVisible() {
        DecorClipboard clip = DecorClipboard.of(List.of(img("a", 1, 0, 1, 1).withPin("g:a")), STAGES);
        DecorObject out = clip.at(5, 6, key -> null).get(0);
        assertNull(out.pin());
        assertArrayEquals(new double[]{5, 6}, new double[]{out.x(), out.y()}, 1e-9);
    }

    @Test
    void copiesGetIdsOfTheirOwn() {
        List<DecorObject> existing = new ArrayList<>(List.of(img("d3", 0, 0, 1, 1), img("own", 0, 0, 1, 1)));
        List<DecorObject> out = DecorClipboard.withFreshIds(List.of(img("x", 0, 0, 1, 1), img("x", 0, 0, 1, 1)), existing);
        assertEquals(List.of("d4", "d5"), out.stream().map(DecorObject::id).toList());
    }
}
