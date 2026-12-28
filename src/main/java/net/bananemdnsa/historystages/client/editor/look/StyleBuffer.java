package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels;
import net.bananemdnsa.historystages.data.graph.CanvasBackgroundStyle;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.StageStyle;
import net.bananemdnsa.historystages.data.graph.StageStyleFields;
import net.bananemdnsa.historystages.data.graph.StateStyles;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * The style values one stage or one preset sets itself, while they are edited, and what the unset
 * ones take from the levels below.
 *
 * <p>Every value has a key, the tab it is listed on and its name: {@code all.shape},
 * {@code locked.fill}, {@code background.backgroundColor}. The stage's preset is {@code preset}.
 * Null means the value is not set.
 */
final class StyleBuffer {

    /** The values that count in every state. */
    static final String ALL = "all";
    /** The map background the stage brings along once it is unlocked. */
    static final String BACKGROUND = "background";
    static final String PRESET = "preset";

    static final List<String> BACKGROUND_LEAVES = List.of("background", "backgroundTexture", "backgroundColor");

    private final GraphStageData.Entry entry;
    private final boolean presetMode;
    private final String collection;

    private Function<String, String> graph = path -> null;
    private BiFunction<String, NodeState, StageStyle> presets = (id, state) -> new StageStyle();
    /** The picked preset per state; asked for once, as every row reads it in every frame. */
    private final Map<NodeState, StageStyle> presetLayers = new EnumMap<>(NodeState.class);
    private String json;

    /** @param loaded copied, never written into; may be null */
    StyleBuffer(GraphStageData.Entry loaded, boolean individual, boolean presetMode) {
        this.entry = loaded == null ? new GraphStageData.Entry() : loaded.copyStyles();
        this.presetMode = presetMode;
        this.collection = individual ? "individual" : "global";
        if (entry.style == null) entry.style = new StageStyle();
        if (entry.styles == null) entry.styles = new StateStyles();
        for (NodeState state : NodeState.values()) {
            if (entry.styles.get(state) == null) entry.styles.set(state, new StageStyle());
        }
        if (entry.background == null) entry.background = new CanvasBackgroundStyle();
    }

    /**
     * What unset values follow.
     *
     * @param graph   graph.toml's values by path
     * @param presets a preset's look in one state; an empty style for none or an unknown one
     */
    void follow(Function<String, String> graph, BiFunction<String, NodeState, StageStyle> presets) {
        this.graph = graph;
        this.presets = presets;
        presetLayers.clear();
    }

    // --- Own values ----------------------------------------------------------------------------

    String get(String key) {
        if (PRESET.equals(key)) return entry.preset;
        String tab = tabOf(key), leaf = leafOf(key);
        if (!BACKGROUND.equals(tab)) return StageStyleFields.get(block(tab), leaf);
        return switch (leaf) {
            case "background" -> entry.background.mode;
            case "backgroundTexture" -> entry.background.texture;
            case "backgroundColor" -> entry.background.color;
            default -> null;
        };
    }

    /** Null or blank unsets. The stored text may be written differently, so ask {@link #get} for it. */
    void set(String key, String value) {
        json = null;
        String text = value == null || value.isBlank() ? null : value.trim();
        if (PRESET.equals(key)) {
            entry.preset = text;
            presetLayers.clear();
            return;
        }
        String tab = tabOf(key), leaf = leafOf(key);
        if (!BACKGROUND.equals(tab)) {
            StageStyleFields.set(block(tab), leaf, text);
            return;
        }
        switch (leaf) {
            case "background" -> entry.background.mode = text;
            case "backgroundTexture" -> entry.background.texture = text;
            case "backgroundColor" -> entry.background.color = text;
            default -> { }
        }
    }

    String preset() {
        return entry.preset;
    }

    /** Every value set here by key, the preset aside. */
    Map<String, String> values() {
        Map<String, String> out = new LinkedHashMap<>();
        for (String leaf : StageStyleFields.LEAVES) collect(out, ALL + "." + leaf);
        for (NodeState state : NodeState.values()) {
            for (String leaf : StageStyleFields.LEAVES) collect(out, tab(state) + "." + leaf);
        }
        for (String leaf : BACKGROUND_LEAVES) collect(out, BACKGROUND + "." + leaf);
        return out;
    }

    private void collect(Map<String, String> out, String key) {
        String value = get(key);
        if (value != null) out.put(key, value);
    }

    int count() {
        return StyleLevels.ownValues(entry.style, entry.styles, presetMode ? null : entry.background);
    }

    /** This look as a preset of its own, {@code base} being the one it builds on. */
    GraphStageData.Preset flatten(String name, GraphStageData.Preset base) {
        return GraphStageData.Preset.flatten(name, base, entry.style, entry.styles);
    }

    /** What gets saved: the blocks that carry nothing left out, so equal looks give equal text. */
    String json() {
        if (json != null) return json;
        GraphStageData.Entry out = new GraphStageData.Entry();
        out.style = entry.style.isEmpty() ? null : entry.style;
        if (!entry.styles.isEmpty()) {
            out.styles = new StateStyles();
            for (NodeState state : NodeState.values()) {
                StageStyle block = entry.styles.get(state);
                out.styles.set(state, block.isEmpty() ? null : block);
            }
        }
        out.background = entry.background.isEmpty() ? null : entry.background;
        out.preset = entry.preset;
        json = GraphStageData.entryToJson(out);
        return json;
    }

    // --- What unset values show ----------------------------------------------------------------

    /**
     * What a value shows while it is not set. Null on the all-states tab where the states differ:
     * naming one of them there would be wrong for the others.
     */
    String inherited(String tab, String leaf) {
        if (BACKGROUND.equals(tab)) return graph.apply("canvas." + leaf);
        if (ALL.equals(tab)) {
            String first = null;
            for (NodeState state : NodeState.values()) {
                String value = below(state, leaf);
                if (first == null) first = value;
                else if (!first.equals(value)) return null;
            }
            return first;
        }
        String allStates = StageStyleFields.get(entry.style, leaf);
        return allStates != null ? allStates : below(state(tab), leaf);
    }

    /** What to start from when an unset value gets one: the inherited, or else the unlocked state's. */
    String seed(String tab, String leaf, String fallback) {
        String inherited = inherited(tab, leaf);
        if (inherited == null && !BACKGROUND.equals(tab)) inherited = below(NodeState.UNLOCKED, leaf);
        return inherited != null ? inherited : fallback;
    }

    /** The level {@link #inherited} comes from, or null when there is no single one. */
    StyleLevels.Origin origin(String tab, String leaf) {
        if (BACKGROUND.equals(tab)) return StyleLevels.Origin.GRAPH_VIEW;
        if (ALL.equals(tab)) {
            int fromPreset = 0;
            for (NodeState state : NodeState.values()) {
                if (StageStyleFields.get(presetLayer(state), leaf) != null) fromPreset++;
            }
            return StyleLevels.originOnAllStates(fromPreset, NodeState.values().length);
        }
        return StyleLevels.originOnState(StageStyleFields.get(entry.style, leaf) != null,
                StageStyleFields.get(presetLayer(state(tab)), leaf) != null);
    }

    /** The value the map draws in this state, or null for one graph.toml does not have. */
    String effective(NodeState state, String leaf) {
        String own = StageStyleFields.get(entry.styles.get(state), leaf);
        return own != null ? own : inherited(tab(state), leaf);
    }

    /** Preset and own values together, as they lie over graph.toml. */
    StageStyle override(NodeState state) {
        return StageStyle.overlay(presetLayer(state), StageStyle.overlay(entry.style, entry.styles.get(state)));
    }

    /** Preset, or else graph.toml. */
    private String below(NodeState state, String leaf) {
        String fromPreset = StageStyleFields.get(presetLayer(state), leaf);
        return fromPreset != null ? fromPreset : graph.apply("style." + collection + "." + tab(state) + "." + leaf);
    }

    private StageStyle presetLayer(NodeState state) {
        if (presetMode) return new StageStyle();
        return presetLayers.computeIfAbsent(state, s -> presets.apply(entry.preset, s));
    }

    // --- Keys ----------------------------------------------------------------------------------

    private StageStyle block(String tab) {
        return ALL.equals(tab) ? entry.style : entry.styles.get(state(tab));
    }

    static String tab(NodeState state) {
        return state.name().toLowerCase(Locale.ROOT);
    }

    static NodeState state(String tab) {
        return NodeState.valueOf(tab.toUpperCase(Locale.ROOT));
    }

    private static String tabOf(String key) {
        return key.substring(0, key.indexOf('.'));
    }

    private static String leafOf(String key) {
        return key.substring(key.indexOf('.') + 1);
    }
}
