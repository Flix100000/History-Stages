package net.bananemdnsa.historystages.client.editor.graph;

/**
 * The shape of a dependency line in screen space, for every routing, plus the cutting the
 * renderer does on it afterwards (stubs, caption clipping). Pure arithmetic on floats so it runs
 * under plain JUnit.
 */
public final class EdgePaths {

    /** A polyline: {@code xs[i], ys[i]} for i in [0, xs.length). Always at least two points. */
    public record Path(float[] xs, float[] ys) {
        public int size() {
            return xs.length;
        }
    }

    /** About one sample every this many pixels of curve. */
    static final float SEGMENT_PX = 8f;
    static final int MIN_SEGMENTS = 4;
    static final int MAX_SEGMENTS = 64;

    /**
     * An edge counts as running forward while it gains at least this much x per unit of y. Below
     * that (same column, steep, or pointing left) it is drawn as an arc instead of an S.
     */
    static final float FORWARD_SLOPE = 0.2f;
    /** Height of the arc drawn for a non-forward edge, as a share of its length. */
    static final float ARC_BOW = 0.3f;
    /** A forward curve's handles reach at least this share of the straight distance. */
    static final float CURVE_REACH = 0.3f;

    private EdgePaths() {}

    public static Path straight(float fx, float fy, float tx, float ty) {
        return new Path(new float[]{fx, tx}, new float[]{fy, ty});
    }

    /** Two horizontal legs joined by one vertical leg at the x-midpoint. */
    public static Path orthogonal(float fx, float fy, float tx, float ty) {
        float midX = (fx + tx) / 2f;
        return new Path(new float[]{fx, midX, midX, tx}, new float[]{fy, fy, ty, ty});
    }

    /**
     * A cubic Bezier whose handles grow with the whole distance, not just the horizontal span.
     *
     * <p>An edge running forward leaves and enters horizontally, with handles that never reach
     * past the other end's x, so it cannot overshoot into an S. Anything else (a stage in the same
     * column, or one to the left) bends into an arc off the straight line instead; the straight
     * line is exactly where the stages between the two ends sit.
     */
    public static Path curved(float fx, float fy, float tx, float ty) {
        float dx = tx - fx, dy = ty - fy;
        float dist = (float) Math.hypot(dx, dy);
        if (dist < 1f) return straight(fx, fy, tx, ty);

        float c1x, c1y, c2x, c2y;
        if (isForward(dx, dy)) {
            float off = Math.min(dx, Math.max(dx / 2f, dist * CURVE_REACH));
            c1x = fx + off;
            c1y = fy;
            c2x = tx - off;
            c2y = ty;
        } else {
            // Left-hand normal of the direction, flipped so the arc bows to the right (or, for a
            // purely horizontal backward edge, downward) — always the same side, so two lines
            // between the same pair of columns do not cross each other.
            float nx = -dy / dist, ny = dx / dist;
            if (nx < -1.0e-3f || (Math.abs(nx) <= 1.0e-3f && ny < 0f)) {
                nx = -nx;
                ny = -ny;
            }
            // A cubic with both handles pushed out by h peaks at 0.75 h.
            float h = dist * ARC_BOW / 0.75f;
            c1x = fx + dx * 0.25f + nx * h;
            c1y = fy + dy * 0.25f + ny * h;
            c2x = fx + dx * 0.75f + nx * h;
            c2y = fy + dy * 0.75f + ny * h;
        }
        float hull = dist(fx, fy, c1x, c1y) + dist(c1x, c1y, c2x, c2y) + dist(c2x, c2y, tx, ty);
        int n = segmentsFor(hull);
        float[] xs = new float[n + 1];
        float[] ys = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float t = (float) i / n;
            xs[i] = cubic(fx, c1x, c2x, tx, t);
            ys[i] = cubic(fy, c1y, c2y, ty, t);
        }
        return new Path(xs, ys);
    }

    static boolean isForward(float dx, float dy) {
        return dx > 0f && dx >= FORWARD_SLOPE * Math.abs(dy);
    }

    /** How far a curved edge can stray from the straight line, for culling. */
    public static float maxBow(float dx, float dy) {
        float dist = (float) Math.hypot(dx, dy);
        return Math.max(Math.abs(dx) * 0.5f, dist * Math.max(ARC_BOW, CURVE_REACH));
    }

    /** Sample count for a curve whose control polygon is {@code hullLength} pixels long. */
    static int segmentsFor(float hullLength) {
        int n = (int) Math.ceil(hullLength / SEGMENT_PX);
        return Math.max(MIN_SEGMENTS, Math.min(MAX_SEGMENTS, n));
    }

    static float cubic(float p0, float p1, float p2, float p3, float t) {
        float u = 1f - t;
        return u * u * u * p0 + 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t * p3;
    }

    static float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x2 - x1, y2 - y1);
    }
}
