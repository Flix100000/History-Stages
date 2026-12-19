package net.bananemdnsa.historystages.platform;

import net.bananemdnsa.historystages.api.HistoryStagesClientPlugin;
import net.bananemdnsa.historystages.api.HistoryStagesPlugin;

import java.util.function.BiConsumer;

/**
 * How addons join the registration window on each loader.
 *
 * <p>NeoForge: every class another mod marks with the platform {@code @EventBusSubscriber} is found
 * in NeoForge's scan data and registered on the platform bus with that mod as its owner
 * ({@link #discoverSubscribers}). Fabric: the {@code historystages} and
 * {@code historystages:client} entrypoints.
 */
public final class AddonEntrypoints {

    private AddonEntrypoints() {}

    /** Registers other mods' subscriber classes on the platform bus. Nothing to do on Fabric. */
    public static void discoverSubscribers() {
        Services.PLATFORM.discoverSubscribers();
    }

    /** Calls {@code body} for each {@code historystages} entrypoint with its mod id. None on NeoForge. */
    public static void forEachPlugin(BiConsumer<String, HistoryStagesPlugin> body) {
        Services.PLATFORM.forEachPlugin(body);
    }

    /** As {@link #forEachPlugin}, for {@code historystages:client}. Client only. */
    public static void forEachClientPlugin(BiConsumer<String, HistoryStagesClientPlugin> body) {
        Services.PLATFORM.forEachClientPlugin(body);
    }
}
