package net.bananemdnsa.historystages.client.editor.graph.edge;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Remembers where a line meets a star, shield or polygon, per shape and direction. Working it out
 * takes a short search, and the answer depends on nothing but those two, so doing it every frame
 * for every line end was wasted work: it changes only when a stage moves or changes shape.
 *
 * <p>Directions are bucketed to half a degree, far finer than a pixel at any node size. Graph
 * lines run mostly straight across, so in practice each shape fills a handful of buckets.
 * Render thread only.
 */
public final class EdgeInsetCache {

    @FunctionalInterface
    public interface Inset {
        double of(String shape, double dx, double dy);
    }

    private static final int BUCKETS = 720;
    /** The shapes whose edge depends on the direction; every other one keeps the full radius. */
    private static final Set<String> SHAPED = Set.of("OCTAGON", "PENTAGON", "SHIELD", "STAR", "NONE");

    private final Inset compute;
    private final Map<String, float[]> byShape = new HashMap<>();

    public EdgeInsetCache(Inset compute) {
        this.compute = compute;
    }

    public float inset(String shape, double dx, double dy) {
        if (!SHAPED.contains(shape)) return 1f;
        double len = Math.hypot(dx, dy);
        if (len < 1e-9) return 1f;
        // Rounded to the nearest half degree rather than floored, so the straight-across directions
        // most graph lines take are worked out exactly, not half a bucket off.
        double step = 2 * Math.PI / BUCKETS;
        int bucket = Math.floorMod((int) Math.round(Math.atan2(dy, dx) / step), BUCKETS);
        float[] table = byShape.computeIfAbsent(shape, k -> {
            float[] t = new float[BUCKETS];
            Arrays.fill(t, Float.NaN);
            return t;
        });
        float cached = table[bucket];
        if (Float.isNaN(cached)) {
            double a = bucket * step;
            cached = (float) compute.of(shape, Math.cos(a), Math.sin(a));
            table[bucket] = cached;
        }
        return cached;
    }
}
