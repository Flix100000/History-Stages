package net.bananemdnsa.historystages.client.editor.graph.style;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.editor.graph.edge.EdgeSettings;

import java.util.function.Function;

/**
 * The {@code [canvas]} settings the map draws with, apart from the background itself. Like
 * {@link EdgeSettings}: from the config, or from a look editor's unsaved values.
 */
public record CanvasSettings(boolean animations, boolean pulseReachable, int gridSize, boolean imageGrid,
                             int backgroundTileSize, GraphConfig.BackgroundFit backgroundFit) {

    public static CanvasSettings fromConfig() {
        GraphConfig.Graph c = GraphConfig.GRAPH;
        return new CanvasSettings(c.animations.get(), c.pulseReachable.get(), c.gridSize.get(), c.imageGrid.get(),
                c.backgroundTileSize.get(), c.backgroundFit.get());
    }

    /**
     * From editor values keyed by their {@code canvas.*} path; a missing or broken value falls
     * back to what the config holds.
     */
    public static CanvasSettings from(Function<String, String> value) {
        CanvasSettings c = fromConfig();
        return new CanvasSettings(
                EdgeSettings.boolOr(value.apply("canvas.animations"), c.animations()),
                EdgeSettings.boolOr(value.apply("canvas.pulseReachable"), c.pulseReachable()),
                // A cell of no size would divide by zero in the camera.
                Math.max(1, EdgeSettings.intOr(value.apply("canvas.gridSize"), c.gridSize())),
                EdgeSettings.boolOr(value.apply("canvas.imageGrid"), c.imageGrid()),
                EdgeSettings.intOr(value.apply("canvas.backgroundTileSize"), c.backgroundTileSize()),
                EdgeSettings.enumOr(GraphConfig.BackgroundFit.class, value.apply("canvas.backgroundFit"), c.backgroundFit()));
    }
}
