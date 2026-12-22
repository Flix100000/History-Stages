package net.bananemdnsa.historystages.client.editor.graph.preview;

import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The made-up map every look preview draws. Built so that each setting has something to show on:
 * all four states, lines that are done, next and still ahead, two lines that meet (bundling), an
 * OR pair, one long line (shortening), item icons and one creature.
 */
public final class SampleGraph {

    /** The stage a demonstration points at: lines lead into it and out of it. */
    public static final String POINTED_KEY = "look_sample:wheel";

    private static final String LANG = "editor.historystages.look.sample.lines.";
    static final String CREATURE_STAGE = "look_sample_hunt";

    private SampleGraph() {}

    public static StageGraphModel model() {
        return model(null, null, null);
    }

    /** The map with one of its stages renamed or given another icon; null keeps either as it is. */
    static StageGraphModel model(String key, String label, String icon) {
        Map<String, StageGraphModel.Node> nodes = new LinkedHashMap<>();
        node(nodes, "fire", 0, 0, NodeState.UNLOCKED, "campfire");
        node(nodes, "hunt", 1, 0, NodeState.UNLOCKED, "bow");
        node(nodes, "tools", 1, 1, NodeState.UNLOCKED, "stone_pickaxe");
        node(nodes, "copper", 2, 1, NodeState.UNLOCKED, "copper_ingot");
        node(nodes, "wheel", 3, 1, NodeState.REACHABLE, "minecart");
        node(nodes, "tin", 3, 2, NodeState.REACHABLE, "iron_nugget");
        node(nodes, "bronze", 4, 1, NodeState.LOCKED, "gold_ingot");
        node(nodes, "trade", 4, 2, NodeState.LOCKED, "emerald");
        node(nodes, "castle", 5, 0, NodeState.BLOCKED, "stone_bricks");
        List<StageGraphModel.Edge> edges = List.of(
                edge("fire", "hunt", true, false),
                edge("fire", "tools", true, false),
                edge("tools", "copper", true, false),
                edge("copper", "wheel", true, false),
                edge("copper", "tin", true, false),
                edge("wheel", "bronze", false, false),
                edge("tin", "bronze", false, false),
                edge("wheel", "trade", false, true),
                edge("tin", "trade", false, true),
                edge("hunt", "castle", true, false));
        nodes.computeIfPresent(key == null ? "" : key, (k, n) -> new StageGraphModel.Node(n.stageId(), n.individual(), n.pos(),
                n.state(), n.anonymous(), label == null ? n.label() : label, icon == null ? n.icon() : icon));
        return StageGraphModel.of(nodes, edges);
    }

    /** The stage that stands for a state where only one is shown. */
    static String stageIn(NodeState state) {
        return switch (state) {
            case UNLOCKED -> "look_sample:copper";
            case REACHABLE -> POINTED_KEY;
            case LOCKED -> "look_sample:bronze";
            case BLOCKED -> "look_sample:castle";
        };
    }

    /** What a sample stage shows while creature settings are tried out on it. */
    static final String CREATURE = "minecraft:cow";

    /** The creature drawn in a sample stage, or null for its item. */
    public static String creature(String stageId) {
        return CREATURE_STAGE.equals(stageId) ? CREATURE : null;
    }

    static String subtitle() {
        return Component.translatable(LANG + "wheel.subtitle").getString();
    }

    static String description() {
        return Component.translatable(LANG + "wheel.description").getString();
    }

    private static void node(Map<String, StageGraphModel.Node> nodes, String id, int x, int y,
                             NodeState state, String item) {
        // Ids no real stage can carry, so no per-stage style or data ever attaches to them.
        nodes.put("look_sample:" + id, new StageGraphModel.Node("look_sample_" + id, false, new GraphPos(x, y), state,
                false, Component.translatable(LANG + id).getString(), "minecraft:" + item));
    }

    private static StageGraphModel.Edge edge(String from, String to, boolean met, boolean or) {
        return new StageGraphModel.Edge("look_sample:" + from, "look_sample:" + to, met, or);
    }
}
