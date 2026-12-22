package net.bananemdnsa.historystages.data.graph.decor;

/** Pulls a dragged object onto nearby lines, or onto the quarter grid. All lengths are grid cells. */
public final class DecorSnap {

    public static final double GRID = 0.25;

    private DecorSnap() {}

    /** The new centre, and the line it stuck to on each axis, NaN for none. */
    public record Result(double x, double y, double guideX, double guideY) {}

    /**
     * @param halfW half the width of the object's box on the map, turned or not
     * @param xs    vertical lines to stick to: centres and edges of what is around
     * @param reach how close a centre or an edge has to come
     */
    public static Result move(double x, double y, double halfW, double halfH, double[] xs, double[] ys, double reach) {
        double[] sx = axis(x, halfW, xs, reach), sy = axis(y, halfH, ys, reach);
        return new Result(sx[0], sy[0], sx[1], sy[1]);
    }

    private static double[] axis(double centre, double half, double[] lines, double reach) {
        double best = reach, at = grid(centre), guide = Double.NaN;
        for (double line : lines) {
            for (int side = -1; side <= 1; side++) {
                double off = line - (centre + side * half);
                if (Math.abs(off) >= best) continue;
                best = Math.abs(off);
                at = centre + off;
                guide = line;
            }
        }
        return new double[]{at, guide};
    }

    public static double grid(double v) {
        return Math.round(v / GRID) * GRID;
    }
}
