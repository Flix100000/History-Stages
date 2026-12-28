package net.bananemdnsa.historystages.data.graph.decor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * The saves this client has sent and not seen come back yet. The server answers every save with
 * a full sync, so after three quick edits the answers to the first two still show older states;
 * taking those over would make the object jump back.
 */
public final class DecorPending {

    public static final DecorPending CLIENT = new DecorPending();

    /** Only reached when the server keeps answering with something else than what was sent. */
    private static final int LIMIT = 100;

    private final Deque<List<DecorObject>> sent = new ArrayDeque<>();

    public void sent(List<DecorObject> list) {
        sent.add(List.copyOf(list));
        if (sent.size() > LIMIT) sent.removeFirst();
    }

    /**
     * Whether a synced list should replace the local one: not while it answers a save that newer
     * ones have already followed. A list nobody here sent is somebody else's change and is taken.
     */
    public boolean accept(List<DecorObject> incoming) {
        if (!sent.contains(incoming)) return true;
        while (!sent.removeFirst().equals(incoming)) {
            // answers that never came; this one is newer
        }
        return sent.isEmpty();
    }

    public void clear() {
        sent.clear();
    }
}
