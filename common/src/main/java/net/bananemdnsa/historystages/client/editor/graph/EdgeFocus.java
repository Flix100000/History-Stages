package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.look.Look;

/**
 * Which lines stay bright while a stage is pointed at. Called once per edge per frame, so it
 * compares and returns primitives only.
 */
public final class EdgeFocus {

    /** Alpha of a line that has nothing to do with the hovered stage. */
    public static final float FADED = 0.2f;

    private EdgeFocus() {}

    public static float alpha(String fromKey, String toKey, String hoveredKey, Look.HoverLines mode) {
        if (hoveredKey == null || mode != Look.HoverLines.HIGHLIGHT) return 1f;
        return hoveredKey.equals(fromKey) || hoveredKey.equals(toKey) ? 1f : FADED;
    }

    /** True for a line of the hovered stage while highlighting is on; such lines get drawn wider. */
    public static boolean touches(String fromKey, String toKey, String hoveredKey, Look.HoverLines mode) {
        return hoveredKey != null && mode == Look.HoverLines.HIGHLIGHT
                && (hoveredKey.equals(fromKey) || hoveredKey.equals(toKey));
    }
}
