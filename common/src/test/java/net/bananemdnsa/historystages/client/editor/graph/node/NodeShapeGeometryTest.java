package net.bananemdnsa.historystages.client.editor.graph.node;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NodeShapeGeometryTest {

    @Test
    void everyNewShapeHoldsItsCentreAndNotTheFarCorner() {
        assertTrue(NodeShapeGeometry.insideOctagon(0, 0));
        assertTrue(NodeShapeGeometry.insidePentagon(0, 0));
        assertTrue(NodeShapeGeometry.insideShield(0, 0));
        assertTrue(NodeShapeGeometry.insideStar(0, 0));
        assertFalse(NodeShapeGeometry.insideOctagon(0.99, 0.99));
        assertFalse(NodeShapeGeometry.insidePentagon(0.99, 0.99));
        assertFalse(NodeShapeGeometry.insideShield(0.99, 0.99));
        assertFalse(NodeShapeGeometry.insideStar(0.99, 0.99));
    }

    @Test
    void octagonKeepsItsFlatSidesAndCutsItsCorners() {
        assertTrue(NodeShapeGeometry.insideOctagon(0.9, 0));
        assertFalse(NodeShapeGeometry.insideOctagon(0.85, 0.85));
    }

    @Test
    void pentagonPointsUpAndHasNoBottomCorners() {
        assertTrue(NodeShapeGeometry.insidePentagon(0, -0.95));
        assertFalse(NodeShapeGeometry.insidePentagon(-0.95, 0.95));
    }

    @Test
    void shieldIsSquareOnTopAndTapersToATipBelow() {
        assertTrue(NodeShapeGeometry.insideShield(-0.85, -0.85));
        assertFalse(NodeShapeGeometry.insideShield(-0.85, 0.85));
        assertTrue(NodeShapeGeometry.insideShield(0, 0.95));
    }

    @Test
    void badgesDisappearOnSmallNodesAndScaleOnBigOnes() {
        assertEquals(0, NodeShapeGeometry.badgeRadius(3));
        assertEquals(0, NodeShapeGeometry.badgeRadius(7));
        assertEquals(4, NodeShapeGeometry.badgeRadius(8));
        assertEquals(9, NodeShapeGeometry.badgeRadius(20));
        for (int r = NodeShapeGeometry.MIN_BADGE_NODE_RADIUS; r <= 60; r++) {
            assertTrue(NodeShapeGeometry.badgeRadius(r) <= r / 2, "badge wider than half the node at r=" + r);
        }
    }

    @Test
    void badgeShadowGrowsWithTheBadgeButNeverVanishesOrOvershoots() {
        // The shadow replaces the dark ring, which read as a black frame on light canvases.
        assertEquals(1, NodeShapeGeometry.badgeShadowOffset(4));
        assertEquals(1, NodeShapeGeometry.badgeShadowOffset(7));
        assertEquals(2, NodeShapeGeometry.badgeShadowOffset(12));
        for (int br = 4; br <= 30; br++) {
            int off = NodeShapeGeometry.badgeShadowOffset(br);
            assertTrue(off >= 1 && off <= br / 3 + 1, "shadow offset out of range at br=" + br);
        }
    }

    @Test
    void aStageShadowSitsCloseAndMovesAwayWhenTheStageIsLifted() {
        assertEquals(2, NodeShapeGeometry.nodeShadowOffset(18, 0f));
        assertEquals(5, NodeShapeGeometry.nodeShadowOffset(18, 1f));
        assertEquals(1, NodeShapeGeometry.nodeShadowOffset(4, 0f));
        for (int r = 3; r <= 60; r++) {
            int prev = 0;
            for (float t = 0f; t <= 1f; t += 0.25f) {
                int off = NodeShapeGeometry.nodeShadowOffset(r, t);
                assertTrue(off >= prev, "shadow jumped back while lifting at r=" + r);
                assertTrue(off <= Math.max(2, r / 2), "shadow too far from a node of r=" + r);
                prev = off;
            }
        }
    }

    @Test
    void aLiftedStagesShadowGetsFainter() {
        int resting = NodeShapeGeometry.nodeShadowAlpha(0f);
        int lifted = NodeShapeGeometry.nodeShadowAlpha(1f);
        assertTrue(lifted < resting);
        assertTrue(lifted > 0);
    }

    @Test
    void emptyMarkerDisappearsOnSmallNodesAndStaysWithinBounds() {
        assertEquals(0, NodeShapeGeometry.emptyMarkerSize(7));
        assertEquals(6, NodeShapeGeometry.emptyMarkerSize(8));
        assertEquals(12, NodeShapeGeometry.emptyMarkerSize(30));
    }

    @Test
    void anIconOnlyStageBorrowsACircleWhereSomethingMustBeDrawn() {
        assertEquals("CIRCLE", NodeShapeGeometry.standInShape("NONE"));
        assertEquals("STAR", NodeShapeGeometry.standInShape("STAR"));
        assertEquals("RECT", NodeShapeGeometry.standInShape("RECT"));
    }

    @Test
    void linesReachIntoTheStarsNotchesButStopAtItsTips() {
        // Straight up is a tip; 36 degrees off it is the notch between two tips.
        assertTrue(NodeShapeGeometry.edgeInset("STAR", 0, -1) > 0.9);
        double a = Math.toRadians(-90 + 36);
        assertTrue(NodeShapeGeometry.edgeInset("STAR", Math.cos(a), Math.sin(a)) < 0.6);
    }

    @Test
    void roundShapesKeepTheFullRadiusAndAnIconOnlyStageStopsAtTheIcon() {
        assertEquals(1.0, NodeShapeGeometry.edgeInset("CIRCLE", 1, 0));
        assertEquals(1.0, NodeShapeGeometry.edgeInset("RECT", 1, 1));
        assertEquals(0.7, NodeShapeGeometry.edgeInset("NONE", 0, 1));
        assertTrue(NodeShapeGeometry.edgeInset("SHIELD", 0, -1) < 1.0);
    }

    @Test
    void starHasATopTipAndAGapBesideIt() {
        assertTrue(NodeShapeGeometry.insideStar(0, -0.9));
        assertFalse(NodeShapeGeometry.insideStar(0.35, -0.5));
    }

    private static net.bananemdnsa.historystages.data.graph.ResolvedStyle.Extras extras(double iconSize, String aura, double auraSize) {
        var d = net.bananemdnsa.historystages.data.graph.ResolvedStyle.Extras.DEFAULT;
        return new net.bananemdnsa.historystages.data.graph.ResolvedStyle.Extras(iconSize, aura, auraSize, d.auraOpacity(),
                d.auraSpin(), d.auraPulse(), d.tooltipBorder(), d.entityYaw(), d.entityPitch(), d.entityZoom(), d.entityAlive());
    }

    @Test
    void iconSideDefaultIsTheOldOneAndAQuarter() {
        assertEquals(20.0f, NodeShapeGeometry.iconSide(16, 1.0), 1e-6);
    }

    @Test
    void iconSideScalesWithIconSize() {
        assertEquals(50.0f, NodeShapeGeometry.iconSide(16, 2.5), 1e-6);
    }

    @Test
    void visualRadiusTakesTheLargestOfShapeIconAndAura() {
        assertEquals(16, NodeShapeGeometry.visualRadius(16, extras(1.0, "", 2.0)), "default: the shape");
        assertEquals(30, NodeShapeGeometry.visualRadius(16, extras(3.0, "", 2.0)), "a big icon outgrows the shape");
        assertEquals(32, NodeShapeGeometry.visualRadius(16, extras(3.0, "x", 2.0)), "an aura outgrows both");
        assertEquals(30, NodeShapeGeometry.visualRadius(16, extras(3.0, "", 5.0)), "auraSize without an aura counts for nothing");
    }

    @Test
    void aZoomedCreatureCountsTowardsTheVisibleSize() {
        var d = net.bananemdnsa.historystages.data.graph.ResolvedStyle.Extras.DEFAULT;
        var zoomed = new net.bananemdnsa.historystages.data.graph.ResolvedStyle.Extras(d.iconSize(), d.aura(),
                d.auraSize(), d.auraOpacity(), d.auraSpin(), d.auraPulse(), d.tooltipBorder(), d.entityYaw(),
                d.entityPitch(), 8.0, d.entityAlive());
        // icon side 16 * 1.25 = 20, times 8 = 160 across, so 80 from the centre
        assertEquals(80, NodeShapeGeometry.visualRadius(16, zoomed));
        assertEquals(16, NodeShapeGeometry.visualRadius(16, d), "zoom 1 stays inside the shape");
    }
}
