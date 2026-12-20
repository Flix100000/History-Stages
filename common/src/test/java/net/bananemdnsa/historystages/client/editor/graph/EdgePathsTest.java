package net.bananemdnsa.historystages.client.editor.graph;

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
}
