package net.bananemdnsa.historystages.client.editor.graph.edge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EdgePathsTest {

    private static float maxDistanceFromLine(EdgePaths.Path p) {
        float fx = p.xs()[0], fy = p.ys()[0];
        float tx = p.xs()[p.size() - 1], ty = p.ys()[p.size() - 1];
        float len = (float) Math.hypot(tx - fx, ty - fy);
        float max = 0f;
        for (int i = 0; i < p.size(); i++) {
            float d = Math.abs((tx - fx) * (fy - p.ys()[i]) - (fx - p.xs()[i]) * (ty - fy)) / len;
            max = Math.max(max, d);
        }
        return max;
    }

    @Test
    void forwardCurveStaysBetweenItsEnds() {
        EdgePaths.Path p = EdgePaths.curved(0, 0, 100, 400);
        for (float x : p.xs()) assertTrue(x >= -0.01f && x <= 100.01f, "overshoot to x=" + x);
        assertEquals(0f, p.xs()[0]);
        assertEquals(400f, p.ys()[p.size() - 1]);
    }

    @Test
    void sameColumnEdgeBendsAwayFromTheStagesInBetween() {
        EdgePaths.Path p = EdgePaths.curved(50, 0, 50, 300);
        float bow = maxDistanceFromLine(p);
        assertTrue(bow > 300 * 0.25f, "bow " + bow);
    }

    @Test
    void backwardEdgeIsAnArcNotAnS() {
        EdgePaths.Path p = EdgePaths.curved(300, 0, 0, 0);
        // An S would cross the straight line; an arc stays on one side of it.
        boolean below = false, above = false;
        for (int i = 1; i < p.size() - 1; i++) {
            if (p.ys()[i] > 0.5f) below = true;
            if (p.ys()[i] < -0.5f) above = true;
        }
        assertTrue(below ^ above);
        assertTrue(maxDistanceFromLine(p) > 300 * 0.25f);
    }

    @Test
    void longerCurvesGetMoreSegments() {
        int shortCurve = EdgePaths.curved(0, 0, 40, 10).size();
        int longCurve = EdgePaths.curved(0, 0, 1200, 300).size();
        assertTrue(longCurve > shortCurve);
        assertTrue(shortCurve - 1 >= EdgePaths.MIN_SEGMENTS);
        assertTrue(longCurve - 1 <= EdgePaths.MAX_SEGMENTS);
    }

    @Test
    void maxBowCoversTheCurve() {
        float[][] cases = {{0, 0, 100, 400}, {50, 0, 50, 300}, {300, 0, 0, 0}, {0, 0, 500, 20}};
        for (float[] c : cases) {
            EdgePaths.Path p = EdgePaths.curved(c[0], c[1], c[2], c[3]);
            assertTrue(maxDistanceFromLine(p) <= EdgePaths.maxBow(c[2] - c[0], c[3] - c[1]) + 0.5f);
        }
    }

    @Test
    void roundedElbowsStayInsideTheRightAngledBox() {
        EdgePaths.Path p = EdgePaths.orthogonalRounded(0, 0, 200, 100, 12);
        assertTrue(p.size() > 4);
        for (int i = 0; i < p.size(); i++) {
            assertTrue(p.xs()[i] >= 0 && p.xs()[i] <= 200);
            assertTrue(p.ys()[i] >= 0 && p.ys()[i] <= 100);
        }
        // The radius shrinks to what a short hop leaves room for.
        EdgePaths.Path tight = EdgePaths.orthogonalRounded(0, 0, 10, 4, 50);
        assertEquals(10f, tight.xs()[tight.size() - 1]);
    }

    @Test
    void metroUsesOnlyHorizontalVerticalAndDiagonalLegs() {
        for (float[] c : new float[][]{{0, 0, 300, 100}, {0, 0, 50, 200}, {300, 50, 0, 0}}) {
            EdgePaths.Path p = EdgePaths.metro(c[0], c[1], c[2], c[3]);
            for (int i = 0; i < p.size() - 1; i++) {
                float dx = Math.abs(p.xs()[i + 1] - p.xs()[i]), dy = Math.abs(p.ys()[i + 1] - p.ys()[i]);
                assertTrue(dx < 0.01f || dy < 0.01f || Math.abs(dx - dy) < 0.01f, "leg " + dx + "/" + dy);
            }
            assertEquals(c[2], p.xs()[p.size() - 1], 0.01f);
            assertEquals(c[3], p.ys()[p.size() - 1], 0.01f);
        }
    }

    @Test
    void sliceCutsByArcLength() {
        EdgePaths.Path p = EdgePaths.orthogonal(0, 0, 100, 100);
        EdgePaths.Path s = EdgePaths.slice(p, 10, 70);
        assertEquals(60f, EdgePaths.length(s), 0.01f);
        assertEquals(10f, s.xs()[0], 0.01f);
        assertEquals(50f, s.xs()[s.size() - 1], 0.01f);
        assertEquals(20f, s.ys()[s.size() - 1], 0.01f);
        assertEquals(null, EdgePaths.slice(p, 50, 50.2f));
    }

    @Test
    void aLineArrivingThroughACaptionStopsAtIt() {
        // Target at (0,0), its caption below it from y=20 to y=30; the line comes up from below.
        EdgePaths.Path p = EdgePaths.straight(0, 200, 0, 15);
        EdgePaths.Path clipped = EdgePaths.clipEnd(p, -30, 20, 30, 30);
        assertEquals(30f, clipped.ys()[clipped.size() - 1], 0.01f);
        // A line from the side never touches the caption and is left alone.
        EdgePaths.Path side = EdgePaths.straight(-200, 0, -15, 0);
        assertTrue(side == EdgePaths.clipEnd(side, -30, 20, 30, 30));
        // The same at the start of a line leaving downwards.
        EdgePaths.Path out = EdgePaths.clipStart(EdgePaths.straight(0, 15, 0, 200), -30, 20, 30, 30);
        assertEquals(30f, out.ys()[0], 0.01f);
    }
}
