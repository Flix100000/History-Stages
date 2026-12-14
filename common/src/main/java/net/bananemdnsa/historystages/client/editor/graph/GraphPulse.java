package net.bananemdnsa.historystages.client.editor.graph;

/**
 * The "breathing" border of reachable stages: a slow brighten-and-fade on the border colour.
 *
 * <p>Plain Java so the timing can be tested; {@code GraphRenderer} feeds it the clock.
 */
public final class GraphPulse {

    public static final long PERIOD_MS = 1800;

    /** How far towards white the border gets at the brightest point. */
    private static final float MAX_LIFT = 0.45f;

    /**
     * Below this radius a one-pixel step in border width is a large share of the node, and at
     * low zoom it reads as flicker rather than breathing; the colour alone carries it there.
     */
    private static final int MIN_RADIUS_FOR_WIDTH = 12;

    private GraphPulse() {}

    /** A drawn prerequisite line, reduced to what the breathing needs. */
    public record Line(String toKey, boolean satisfied) {}

    /** Stages with at least one prerequisite line the viewer has not met yet. */
    public static java.util.Set<String> targetsOfOpenLines(Iterable<Line> lines) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (Line line : lines) if (!line.satisfied()) out.add(line.toKey());
        return out;
    }

    /**
     * Whether a stage breathes. Reachable is not enough: a prerequisite demanded of everyone
     * online cannot be checked on the client, so such a stage reads as reachable while its line
     * is still open. Breathing should only say "you can research this now".
     */
    public static boolean breathes(net.bananemdnsa.historystages.data.graph.NodeState state, String key,
                                   java.util.Set<String> openTargets) {
        return state == net.bananemdnsa.historystages.data.graph.NodeState.REACHABLE && !openTargets.contains(key);
    }

    /** 0 at the start of a period, 1 halfway, back to 0 — a cosine, so it eases at both ends. */
    public static float phase(long timeMs) {
        double t = (double) Math.floorMod(timeMs, PERIOD_MS) / PERIOD_MS;
        return (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * t));
    }

    public static int borderColor(int argb, float phase) {
        float lift = MAX_LIFT * phase;
        int r = lift((argb >> 16) & 0xFF, lift);
        int g = lift((argb >> 8) & 0xFF, lift);
        int b = lift(argb & 0xFF, lift);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static int borderWidth(int bw, int radius, float phase) {
        return radius >= MIN_RADIUS_FOR_WIDTH && phase >= 0.5f ? bw + 1 : bw;
    }

    private static int lift(int channel, float amount) {
        return Math.round(channel + (255 - channel) * amount);
    }
}
