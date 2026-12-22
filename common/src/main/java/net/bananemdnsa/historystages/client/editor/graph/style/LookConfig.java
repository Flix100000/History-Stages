package net.bananemdnsa.historystages.client.editor.graph.style;

import net.bananemdnsa.historystages.data.graph.GraphConfigCodec;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;

/**
 * The synced look, resolved once and kept until {@code graph.toml} changes.
 *
 * <p>Screens compare the returned instance with the one they last applied; a different instance
 * means the server sent new values and the components need the new look.
 */
public final class LookConfig {

    private static volatile LookResolver.Resolved cached;

    private LookConfig() {}

    public static LookResolver.Resolved get() {
        LookResolver.Resolved r = cached;
        if (r == null) {
            r = LookResolver.resolve(GraphConfigCodec.collect());
            cached = r;
        }
        return r;
    }

    /** Called whenever graph.toml values change on this client. */
    public static void invalidate() {
        cached = null;
    }
}
