package net.bananemdnsa.historystages.client.editor.graph.node;

/**
 * Coverage tests for the node shapes added after the first five, in the same [-1, 1] space
 * (y pointing down) that {@link NodeTextures} supersamples.
 *
 * <p>Kept apart from {@code NodeTextures} because that class touches the texture manager in its
 * static setup, and the test classpath has no Minecraft. The geometry is the part worth testing.
 */
public final class NodeShapeGeometry {

    private static final double[][] PENTAGON = polygon(5, 0.97, 0.97);
    private static final double[][] STAR = polygon(10, 0.98, 0.42);

    /**
     * Below this node radius the tick, no-entry and "locks nothing" badges are left out. They used
     * to keep a minimum size while the node shrank on, so zoomed out they covered the nodes.
     */
    public static final int MIN_BADGE_NODE_RADIUS = 8;

    private NodeShapeGeometry() {}

    /**
     * The shape to draw where something has to show even for an icon-only stage: the selection
     * ring, style previews and swatches. Everywhere else NONE stays invisible.
     */
    public static String standInShape(String shape) {
        return "NONE".equals(shape) ? "CIRCLE" : shape;
    }

    /** An icon is drawn 1.25 radii wide; a line to an icon-only stage stops just past its edge. */
    private static final double ICON_ONLY_INSET = 0.7;

    /**
     * Where a line toward direction {@code (dx, dy)} meets the shape, as a fraction of the node
     * radius. Round and boxy shapes keep the old full radius; the star, shield and polygons are
     * probed, so a line does not stop in mid-air beside a star's tip.
     */
    public static double edgeInset(String shape, double dx, double dy) {
        java.util.function.BiPredicate<Double, Double> inside = switch (shape) {
            case "NONE" -> null;
            case "OCTAGON" -> NodeShapeGeometry::insideOctagon;
            case "PENTAGON" -> NodeShapeGeometry::insidePentagon;
            case "SHIELD" -> NodeShapeGeometry::insideShield;
            case "STAR" -> NodeShapeGeometry::insideStar;
            default -> (x, y) -> true;
        };
        if (inside == null) return ICON_ONLY_INSET;
        double len = Math.hypot(dx, dy);
        if (len < 1e-9 || inside.test(dx / len, dy / len)) return 1.0;
        double ux = dx / len, uy = dy / len;
        // Shapes are star-shaped around the centre, so the first crossing is found by halving.
        double lo = 0.0, hi = 1.0;
        for (int i = 0; i < 16; i++) {
            double mid = (lo + hi) / 2;
            if (inside.test(ux * mid, uy * mid)) lo = mid; else hi = mid;
        }
        return lo;
    }

    /** Radius of a corner badge on a node of {@code nodeRadius}; 0 = do not draw one. */
    /** Side of the item or creature icon: 1.25× the radius fits a diamond, iconSize scales it from there. */
    public static float iconSide(int radius, double iconSize) {
        return radius * 1.25f * (float) iconSize;
    }

    /**
     * How far from the centre the node visibly reaches: shape, icon or aura, whichever is
     * largest. For culling; clicks still go by the shape alone.
     */
    public static int visualRadius(int radius, net.bananemdnsa.historystages.data.graph.ResolvedStyle.Extras e) {
        // A creature fills the icon square times its own zoom. Counted even when the stage has no
        // creature: the zoom then only makes the stage stay drawn a little longer at the edge.
        float icon = iconSide(radius, e.iconSize()) * (float) Math.max(1.0, e.entityZoom());
        int out = Math.max(radius, Math.round(icon / 2f));
        if (!e.aura().isEmpty()) out = Math.max(out, (int) Math.round(radius * e.auraSize()));
        return out;
    }

    public static int badgeRadius(int nodeRadius) {
        if (nodeRadius < MIN_BADGE_NODE_RADIUS) return 0;
        return Math.max(4, Math.round(nodeRadius * 0.45f));
    }

    /**
     * How far a badge's soft shadow sits down and to the right. A shadow instead of a dark ring:
     * the ring had one fixed colour and read as a black frame on stone, wood and light canvases.
     */
    public static int badgeShadowOffset(int badgeRadius) {
        return Math.max(1, Math.round(badgeRadius * 0.15f));
    }

    /**
     * How far a stage's shadow falls down and to the right. {@code lift} is the eased hover
     * progress, 0..1: a lifted stage throws its shadow further, so the hover reads as lifting.
     */
    public static int nodeShadowOffset(int nodeRadius, float lift) {
        int base = Math.max(1, Math.round(nodeRadius * 0.12f));
        int extra = Math.round(Math.max(0f, Math.min(1f, lift)) * Math.max(1f, nodeRadius * 0.17f));
        return base + extra;
    }

    /** Alpha of a stage's shadow; a lifted stage is further from the canvas, so its shadow fades. */
    public static int nodeShadowAlpha(float lift) {
        return Math.round(0x60 - Math.max(0f, Math.min(1f, lift)) * 0x20);
    }

    /** Side of the "locks nothing" marker; 0 = do not draw one. */
    public static int emptyMarkerSize(int nodeRadius) {
        if (nodeRadius < MIN_BADGE_NODE_RADIUS) return 0;
        return Math.max(6, Math.min(12, Math.round(nodeRadius * 0.8f)));
    }

    public static boolean insideOctagon(double x, double y) {
        double ax = Math.abs(x);
        double ay = Math.abs(y);
        return ax <= 0.95 && ay <= 0.95 && ax + ay <= 1.35;
    }

    public static boolean insidePentagon(double x, double y) {
        return insidePolygon(PENTAGON, x, y);
    }

    /** Straight top half, then a rounded taper to a point near the bottom edge. */
    public static boolean insideShield(double x, double y) {
        double ax = Math.abs(x);
        if (y < -0.9 || y > 0.97) return false;
        if (y <= 0.05) return ax <= 0.85;
        double t = (y - 0.05) / 0.92;
        return ax <= 0.85 * (1.0 - t * t);
    }

    public static boolean insideStar(double x, double y) {
        return insidePolygon(STAR, x, y);
    }

    /**
     * Vertices on a circle starting straight up, alternating between two radii. Equal radii give
     * a regular polygon, unequal ones a star.
     */
    private static double[][] polygon(int count, double outer, double inner) {
        double[][] points = new double[count][2];
        for (int i = 0; i < count; i++) {
            double angle = -Math.PI / 2 + i * 2 * Math.PI / count;
            double r = i % 2 == 0 ? outer : inner;
            points[i][0] = r * Math.cos(angle);
            points[i][1] = r * Math.sin(angle);
        }
        return points;
    }

    /** Even-odd rule; the star is concave, so a convexity shortcut would not do. */
    private static boolean insidePolygon(double[][] points, double x, double y) {
        boolean inside = false;
        for (int i = 0, j = points.length - 1; i < points.length; j = i++) {
            double xi = points[i][0], yi = points[i][1];
            double xj = points[j][0], yj = points[j][1];
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
                inside = !inside;
            }
        }
        return inside;
    }
}
