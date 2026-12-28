package net.bananemdnsa.historystages.client.editor.graph.edge;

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
    /** Samples per rounded corner. */
    static final int CORNER_SAMPLES = 6;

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
     * Like {@link #orthogonal}, with each elbow rounded off. The radius shrinks to whatever the
     * legs leave room for, so a short hop never folds back on itself.
     */
    public static Path orthogonalRounded(float fx, float fy, float tx, float ty, float radius) {
        float midX = (fx + tx) / 2f;
        float r = Math.min(radius, Math.min(Math.abs(midX - fx), Math.abs(ty - fy) / 2f));
        if (r < 0.5f) return orthogonal(fx, fy, tx, ty);
        PathBuilder b = new PathBuilder();
        b.add(fx, fy);
        corner(b, fx, fy, midX, fy, midX, ty, r);
        corner(b, midX, fy, midX, ty, tx, ty, r);
        b.add(tx, ty);
        return b.build();
    }

    /**
     * Horizontal legs joined by one 45° stretch, the way transit maps draw. When the edge is
     * steeper than 45° the legs turn vertical instead, so the diagonal still fits.
     */
    public static Path metro(float fx, float fy, float tx, float ty) {
        float dx = tx - fx, dy = ty - fy;
        float adx = Math.abs(dx), ady = Math.abs(dy);
        if (adx < 0.5f || ady < 0.5f) return straight(fx, fy, tx, ty);
        float sx = Math.signum(dx), sy = Math.signum(dy);
        if (adx >= ady) {
            float midX = (fx + tx) / 2f;
            float half = ady / 2f;
            return new Path(new float[]{fx, midX - sx * half, midX + sx * half, tx},
                    new float[]{fy, fy, ty, ty});
        }
        float leg = (ady - adx) / 2f;
        return new Path(new float[]{fx, fx, tx, tx},
                new float[]{fy, fy + sy * leg, ty - sy * leg, ty});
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

    public static float length(Path p) {
        float sum = 0f;
        for (int i = 0; i < p.size() - 1; i++) sum += dist(p.xs()[i], p.ys()[i], p.xs()[i + 1], p.ys()[i + 1]);
        return sum;
    }

    /**
     * The part of {@code p} between arc lengths {@code from} and {@code to}, clamped to the path.
     * Null when that part is shorter than half a pixel.
     */
    public static Path slice(Path p, float from, float to) {
        float total = length(p);
        from = Math.max(0f, from);
        to = Math.min(total, to);
        if (to - from < 0.5f) return null;
        PathBuilder b = new PathBuilder();
        float walked = 0f;
        for (int i = 0; i < p.size() - 1; i++) {
            float x1 = p.xs()[i], y1 = p.ys()[i], x2 = p.xs()[i + 1], y2 = p.ys()[i + 1];
            float len = dist(x1, y1, x2, y2);
            float s = walked, e = walked + len;
            walked = e;
            if (e < from || s > to || len <= 0f) continue;
            float a = Math.max(0f, (from - s) / len);
            float c = Math.min(1f, (to - s) / len);
            b.add(x1 + (x2 - x1) * a, y1 + (y2 - y1) * a);
            b.add(x1 + (x2 - x1) * c, y1 + (y2 - y1) * c);
        }
        return b.size() < 2 ? null : b.build();
    }

    /**
     * Ends the path where it first enters the box, so a line arriving through a caption stops at
     * the caption instead of running under it. The path is returned unchanged when it never
     * touches the box, or when cutting would leave almost nothing of it.
     */
    public static Path clipEnd(Path p, float minX, float minY, float maxX, float maxY) {
        for (int i = 0; i < p.size() - 1; i++) {
            float t = entry(p.xs()[i], p.ys()[i], p.xs()[i + 1], p.ys()[i + 1], minX, minY, maxX, maxY);
            if (t < 0f) continue;
            float ex = p.xs()[i] + (p.xs()[i + 1] - p.xs()[i]) * t;
            float ey = p.ys()[i] + (p.ys()[i + 1] - p.ys()[i]) * t;
            float[] xs = new float[i + 2];
            float[] ys = new float[i + 2];
            System.arraycopy(p.xs(), 0, xs, 0, i + 1);
            System.arraycopy(p.ys(), 0, ys, 0, i + 1);
            xs[i + 1] = ex;
            ys[i + 1] = ey;
            Path out = new Path(xs, ys);
            return length(out) < 2f ? p : out;
        }
        return p;
    }

    /** The mirror of {@link #clipEnd}: starts the path where it last leaves the box. */
    public static Path clipStart(Path p, float minX, float minY, float maxX, float maxY) {
        Path reversed = clipEnd(reverse(p), minX, minY, maxX, maxY);
        return reversed == null ? p : reverse(reversed);
    }

    public static Path reverse(Path p) {
        int n = p.size();
        float[] xs = new float[n];
        float[] ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = p.xs()[n - 1 - i];
            ys[i] = p.ys()[n - 1 - i];
        }
        return new Path(xs, ys);
    }

    /**
     * Where along the segment it first touches the box, as a fraction in [0, 1], or -1 when it
     * misses (Liang–Barsky).
     */
    static float entry(float x1, float y1, float x2, float y2, float minX, float minY, float maxX, float maxY) {
        float dx = x2 - x1, dy = y2 - y1;
        float t0 = 0f, t1 = 1f;
        float[] p = {-dx, dx, -dy, dy};
        float[] q = {x1 - minX, maxX - x1, y1 - minY, maxY - y1};
        for (int k = 0; k < 4; k++) {
            if (p[k] == 0f) {
                if (q[k] < 0f) return -1f;
                continue;
            }
            float r = q[k] / p[k];
            if (p[k] < 0f) {
                if (r > t1) return -1f;
                if (r > t0) t0 = r;
            } else {
                if (r < t0) return -1f;
                if (r < t1) t1 = r;
            }
        }
        return t0;
    }

    /** Appends a rounded elbow at (cx, cy), between the legs from (ax, ay) and to (bx, by). */
    private static void corner(PathBuilder b, float ax, float ay, float cx, float cy, float bx, float by, float r) {
        float inLen = dist(ax, ay, cx, cy), outLen = dist(cx, cy, bx, by);
        if (inLen < 1.0e-3f || outLen < 1.0e-3f) {
            b.add(cx, cy);
            return;
        }
        float p0x = cx - (cx - ax) / inLen * r, p0y = cy - (cy - ay) / inLen * r;
        float p1x = cx + (bx - cx) / outLen * r, p1y = cy + (by - cy) / outLen * r;
        // A quadratic through the corner is within a few percent of a true quarter circle.
        for (int i = 0; i <= CORNER_SAMPLES; i++) {
            float t = (float) i / CORNER_SAMPLES, u = 1f - t;
            b.add(u * u * p0x + 2 * u * t * cx + t * t * p1x, u * u * p0y + 2 * u * t * cy + t * t * p1y);
        }
    }

    static float cubic(float p0, float p1, float p2, float p3, float t) {
        float u = 1f - t;
        return u * u * u * p0 + 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t * p3;
    }

    public static float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x2 - x1, y2 - y1);
    }

    /** Collects points, dropping a repeat of the last one. */
    private static final class PathBuilder {
        private float[] xs = new float[16];
        private float[] ys = new float[16];
        private int n;

        void add(float x, float y) {
            if (n > 0 && Math.abs(xs[n - 1] - x) < 1.0e-4f && Math.abs(ys[n - 1] - y) < 1.0e-4f) return;
            if (n == xs.length) {
                xs = java.util.Arrays.copyOf(xs, n * 2);
                ys = java.util.Arrays.copyOf(ys, n * 2);
            }
            xs[n] = x;
            ys[n] = y;
            n++;
        }

        int size() {
            return n;
        }

        Path build() {
            return new Path(java.util.Arrays.copyOf(xs, n), java.util.Arrays.copyOf(ys, n));
        }
    }
}
