package net.bananemdnsa.historystages.client.editor.graph.style;

import net.bananemdnsa.historystages.data.graph.CanvasBackgroundStyle;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.StageStyle;
import net.bananemdnsa.historystages.data.graph.StageStyleFields;
import net.bananemdnsa.historystages.data.graph.StateStyles;

import java.util.List;
import java.util.Set;

/** The levels a node style value can be set on, and which of them the style editors offer. */
public final class StyleLevels {

    /** From the widest reach to the narrowest; the one further down wins. */
    public enum Level { ALL, PRESET, STAGE }

    /** Where a value comes from that a row shows but does not set itself. */
    public enum Origin { OWN_ALL_STATES, PRESET, ALL_STAGES, GRAPH_VIEW }

    /**
     * What the editor was opened for. Travels along when switching levels, so every level can lead
     * to the others. {@code stageId} is null when it was opened for a preset.
     */
    public record Trail(String stageId, boolean individual, String presetId) {}

    private StyleLevels() {}

    public static List<Level> levels(Trail trail) {
        return trail.stageId() == null ? List.of(Level.ALL, Level.PRESET) : List.of(Level.values());
    }

    /** False only for a preset that is not picked, or was deleted meanwhile. */
    public static boolean clickable(Level level, Trail trail, Set<String> knownPresets) {
        return level != Level.PRESET || trail.presetId() != null && knownPresets.contains(trail.presetId());
    }

    /** The state "all stages" opens on, which has neither an all-states nor a background tab. */
    public static String stateFor(String tab) {
        return "all".equals(tab) || "background".equals(tab) ? "unlocked" : tab;
    }

    public static Origin originOnState(boolean ownAllStates, boolean preset) {
        if (ownAllStates) return Origin.OWN_ALL_STATES;
        return preset ? Origin.PRESET : Origin.ALL_STAGES;
    }

    /** Null when the preset covers only some of the states: then there is no one source to name. */
    public static Origin originOnAllStates(int statesFromPreset, int states) {
        if (statesFromPreset == 0) return Origin.ALL_STAGES;
        return statesFromPreset == states ? Origin.PRESET : null;
    }

    /** How many values a stage or a preset sets itself. Every argument may be null. */
    public static int ownValues(StageStyle allStates, StateStyles states, CanvasBackgroundStyle background) {
        int count = count(allStates);
        if (states != null) {
            for (NodeState state : NodeState.values()) count += count(states.get(state));
        }
        if (background != null) {
            if (background.mode != null) count++;
            if (background.texture != null) count++;
            if (background.color != null) count++;
        }
        return count;
    }

    private static int count(StageStyle style) {
        if (style == null) return 0;
        int count = 0;
        for (String leaf : StageStyleFields.LEAVES) {
            if (StageStyleFields.get(style, leaf) != null) count++;
        }
        return count;
    }
}
