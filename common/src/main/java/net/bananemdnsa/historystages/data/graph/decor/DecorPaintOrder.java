package net.bananemdnsa.historystages.data.graph.decor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tells when batched pictures have to be drawn before the next one is added. A batch draws
 * texture by texture, in the order the textures first appeared, so a picture whose texture is
 * already open lands under everything opened later. That only matters where the two overlap.
 */
public final class DecorPaintOrder {

    private final Map<Object, List<double[]>> open = new LinkedHashMap<>();

    public boolean needsFlush(Object texture, double[] bounds) {
        boolean later = false;
        for (Map.Entry<Object, List<double[]>> e : open.entrySet()) {
            if (later) {
                for (double[] b : e.getValue()) if (overlap(b, bounds)) return true;
            }
            if (e.getKey().equals(texture)) later = true;
        }
        return false;
    }

    public void add(Object texture, double[] bounds) {
        open.computeIfAbsent(texture, t -> new ArrayList<>()).add(bounds);
    }

    public void clear() {
        open.clear();
    }

    /** Both as {@code {minX, minY, maxX, maxY}}; touching edges do not count. */
    public static boolean overlap(double[] a, double[] b) {
        return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
    }
}
