package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.NodeState;

import java.util.Collection;

/** "3 / 5 unlocked" for the title bar, counted over the stages the player can actually see. */
public final class GraphProgress {

    public record Count(int unlocked, int total) {
        public float fraction() {
            return total == 0 ? 0f : (float) unlocked / total;
        }
    }

    private GraphProgress() {}

    public static Count of(Collection<NodeState> visible) {
        int unlocked = 0;
        for (NodeState s : visible) if (s == NodeState.UNLOCKED) unlocked++;
        return new Count(unlocked, visible.size());
    }
}
