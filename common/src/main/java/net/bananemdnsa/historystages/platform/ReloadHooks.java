package net.bananemdnsa.historystages.platform;

import java.util.List;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.PreparableReloadListener;

/** What a loader adds around a datapack reload, for the targeted reload that replays one. */
public final class ReloadHooks {

    private ReloadHooks() {}

    /**
     * Before replaying {@code listeners}: NeoForge hands its context-aware listeners the
     * reload's condition context. Fabric has nothing to hand over.
     */

    /** After the replay, finished or failed: takes the context away again, as a real reload does. */

    /**
     * Tells mods the server's tags are loaded (NeoForge {@code TagsUpdatedEvent}, Fabric
     * {@code CommonLifecycleEvents.TAGS_LOADED}). Some build their recipe caches there.
     */
    /** Before a replay: whatever the loader's listeners need to run outside a real reload. */
    public static void beginReplay(MinecraftServer server, List<PreparableReloadListener> listeners) {
        Services.PLATFORM.beginReplay(server, listeners);
    }

    /** After a replay, failed or not: undoes {@link #beginReplay}. */
    public static void endReplay(List<PreparableReloadListener> listeners) {
        Services.PLATFORM.endReplay(listeners);
    }

    public static void tagsReloaded(MinecraftServer server) {
        Services.PLATFORM.tagsReloaded(server);
    }
}
