package net.bananemdnsa.historystages.client.editor.graph.edge;

import net.bananemdnsa.historystages.data.graph.look.Look;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which lines stay bright while a stage is pointed at. Called once per edge per frame, so it
 * compares and returns primitives only.
 */
public final class EdgeFocus {

    /** Alpha of a line that has nothing to do with the hovered stage. */
    public static final float FADED = 0.2f;
    /** The same in chain mode: the chain is lit in its own colour, so the rest may stay legible. */
    public static final float CHAIN_FADED = 0.4f;

    private EdgeFocus() {}

    public static float alpha(String fromKey, String toKey, String hoveredKey, Look.HoverLines mode) {
        return alpha(fromKey, toKey, hoveredKey, mode, Set.of());
    }

    /**
     * @param chain the hovered stage and every stage it needs, directly or not; only read in
     *              {@link Look.HoverLines#CHAIN} mode (see {@link #chain})
     */
    public static float alpha(String fromKey, String toKey, String hoveredKey, Look.HoverLines mode,
                              Set<String> chain) {
        return alpha(fromKey, toKey, hoveredKey, mode, chain, Set.of());
    }

    /**
     * @param down the hovered stage and every stage that needs it, directly or not; a line
     *             belongs to the chain when it leads into {@code chain} or out of {@code down}
     */
    public static float alpha(String fromKey, String toKey, String hoveredKey, Look.HoverLines mode,
                              Set<String> chain, Set<String> down) {
        return switch (mode) {
            case NOTHING -> 1f;
            case HIGHLIGHT -> hoveredKey == null || touchesHovered(fromKey, toKey, hoveredKey) ? 1f : FADED;
            case ONLY_ON_HOVER -> hoveredKey != null && touchesHovered(fromKey, toKey, hoveredKey) ? 1f : 0f;
            case CHAIN -> hoveredKey == null || touchesHovered(fromKey, toKey, hoveredKey)
                    || chain.contains(toKey) || down.contains(fromKey) ? 1f : CHAIN_FADED;
        };
    }

    public static boolean touches(String fromKey, String toKey, String hoveredKey, Look.HoverLines mode) {
        return touches(fromKey, toKey, hoveredKey, mode, Set.of());
    }

    /** True for a line that is lit up by the hover; such lines get drawn wider. */
    public static boolean touches(String fromKey, String toKey, String hoveredKey, Look.HoverLines mode,
                                  Set<String> chain) {
        return touches(fromKey, toKey, hoveredKey, mode, chain, Set.of());
    }

    public static boolean touches(String fromKey, String toKey, String hoveredKey, Look.HoverLines mode,
                                  Set<String> chain, Set<String> down) {
        if (hoveredKey == null || mode == Look.HoverLines.NOTHING) return false;
        if (touchesHovered(fromKey, toKey, hoveredKey)) return true;
        return mode == Look.HoverLines.CHAIN && (chain.contains(toKey) || down.contains(fromKey));
    }

    private static boolean touchesHovered(String fromKey, String toKey, String hoveredKey) {
        return hoveredKey.equals(fromKey) || hoveredKey.equals(toKey);
    }

    /**
     * {@code key} and every stage it depends on, directly or through others. A line belongs to
     * the chain exactly when the stage it leads into does.
     *
     * @param prerequisites stage key → keys of the stages it depends on
     */
    public static Set<String> chain(String key, Map<String, ? extends Collection<String>> prerequisites) {
        return reach(key, prerequisites);
    }

    /**
     * {@code key} and every stage that depends on it, directly or through others.
     *
     * @param dependents stage key → keys of the stages that depend on it
     */
    public static Set<String> dependents(String key, Map<String, ? extends Collection<String>> dependents) {
        return reach(key, dependents);
    }

    private static Set<String> reach(String key, Map<String, ? extends Collection<String>> links) {
        Set<String> out = new HashSet<>();
        if (key == null) return out;
        ArrayDeque<String> queue = new ArrayDeque<>(List.of(key));
        out.add(key);
        while (!queue.isEmpty()) {
            Collection<String> deps = links.get(queue.poll());
            if (deps == null) continue;
            for (String dep : deps) {
                if (out.add(dep)) queue.add(dep);
            }
        }
        return out;
    }
}
