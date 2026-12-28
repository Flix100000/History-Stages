package net.bananemdnsa.historystages.client.editor.graph.style;

import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;

/**
 * Where the map, the sidebar and the legend get a stage's style and creature from. The real graph
 * uses {@link #SAVED}; a preview hands in the values being edited.
 */
public interface GraphStyleSource {

    ResolvedStyle style(String stageId, boolean individual, NodeState state);

    /** The entity type drawn in the stage, or null for its item icon. */
    String creature(String stageId, boolean individual);

    GraphStyleSource SAVED = new GraphStyleSource() {
        @Override
        public ResolvedStyle style(String stageId, boolean individual, NodeState state) {
            return StageGraphConfig.styleFor(stageId, individual, state);
        }

        @Override
        public String creature(String stageId, boolean individual) {
            return GraphStageData.get().entityIcon(stageId, individual);
        }
    };
}
