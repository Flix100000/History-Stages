package net.bananemdnsa.historystages.client.editor.graph.edge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where lines that share an end merge into one trunk.
 *
 * <p>Several lines into the same stage meet at a junction just before it and arrive as one line
 * with one arrowhead; several lines out of the same stage leave it as one trunk and fan out at a
 * junction after it. The junction sits on the side the other ends are on, snapped to the nearer
 * axis so it lines up with every routing, right-angled ones included.
 *
 * <p>Pure arithmetic on keys and screen positions, so it runs under plain JUnit.
 */
public final class EdgeBundles {

    /** Screen position and junction distance of a stage. */
    public interface Positions {
        float x(String key);

        float y(String key);

        /** Distance from the stage's centre to its junction: the stage's radius plus the trunk. */
        float reach(String key);
    }

    /**
     * One shared trunk between a stage and its junction.
     *
     * @param atTarget true when the lines merge into {@code nodeKey}, false when they leave it
     * @param members  indexes into the edge list of the lines that share it
     */
    public record Trunk(String nodeKey, boolean atTarget, float jx, float jy, int[] members) {}

    /**
     * Per edge, the junction its own part starts or ends at instead of the stage (NaN where it
     * runs to the stage itself), and the trunks to draw on top.
     */
    public record Result(float[] startX, float[] startY, float[] endX, float[] endY, List<Trunk> trunks) {
        public boolean startsAtJunction(int edge) {
            return !Float.isNaN(startX[edge]);
        }

        public boolean endsAtJunction(int edge) {
            return !Float.isNaN(endX[edge]);
        }

        /**
         * The same bundles moved by ({@code dx}, {@code dy}). Bundling only depends on where the
         * stages sit relative to each other, so a result worked out once can follow the camera
         * while it pans instead of being worked out again every frame.
         */
        public Result shifted(float dx, float dy) {
            if (dx == 0f && dy == 0f) return this;
            List<Trunk> moved = new java.util.ArrayList<>(trunks.size());
            for (Trunk t : trunks) {
                moved.add(new Trunk(t.nodeKey(), t.atTarget(), t.jx() + dx, t.jy() + dy, t.members()));
            }
            return new Result(shift(startX, dx), shift(startY, dy), shift(endX, dx), shift(endY, dy), moved);
        }

        private static float[] shift(float[] values, float d) {
            float[] out = new float[values.length];
            for (int i = 0; i < values.length; i++) out[i] = values[i] + d; // NaN stays NaN
            return out;
        }
    }

    private EdgeBundles() {}

    public static Result compute(List<String> fromKeys, List<String> toKeys, Positions pos,
                                 boolean bundleTargets, boolean bundleSources) {
        int n = fromKeys.size();
        float[] sx = nan(n), sy = nan(n), ex = nan(n), ey = nan(n);
        List<Trunk> trunks = new ArrayList<>();
        if (bundleTargets) bundle(toKeys, fromKeys, pos, true, ex, ey, trunks);
        if (bundleSources) bundle(fromKeys, toKeys, pos, false, sx, sy, trunks);
        return new Result(sx, sy, ex, ey, trunks);
    }

    private static void bundle(List<String> shared, List<String> other, Positions pos, boolean atTarget,
                               float[] jxOut, float[] jyOut, List<Trunk> trunks) {
        Map<String, List<Integer>> byNode = new LinkedHashMap<>();
        for (int i = 0; i < shared.size(); i++) {
            byNode.computeIfAbsent(shared.get(i), k -> new ArrayList<>()).add(i);
        }
        for (Map.Entry<String, List<Integer>> e : byNode.entrySet()) {
            List<Integer> members = e.getValue();
            if (members.size() < 2) continue;
            String key = e.getKey();
            float cx = pos.x(key), cy = pos.y(key);
            float mx = 0f, my = 0f;
            for (int i : members) {
                mx += pos.x(other.get(i));
                my += pos.y(other.get(i));
            }
            mx = mx / members.size() - cx;
            my = my / members.size() - cy;
            float dirX, dirY;
            if (Math.abs(mx) < 1.0e-3f && Math.abs(my) < 1.0e-3f) {
                // Nothing to lean towards: the graph reads left to right.
                dirX = atTarget ? -1f : 1f;
                dirY = 0f;
            } else if (Math.abs(mx) >= Math.abs(my)) {
                dirX = Math.signum(mx);
                dirY = 0f;
            } else {
                dirX = 0f;
                dirY = Math.signum(my);
            }
            float reach = pos.reach(key);
            float jx = cx + dirX * reach, jy = cy + dirY * reach;
            int[] idx = new int[members.size()];
            for (int k = 0; k < idx.length; k++) {
                idx[k] = members.get(k);
                jxOut[idx[k]] = jx;
                jyOut[idx[k]] = jy;
            }
            trunks.add(new Trunk(key, atTarget, jx, jy, idx));
        }
    }

    private static float[] nan(int n) {
        float[] out = new float[n];
        java.util.Arrays.fill(out, Float.NaN);
        return out;
    }
}
