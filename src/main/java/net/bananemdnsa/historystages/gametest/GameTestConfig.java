package net.bananemdnsa.historystages.gametest;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.file.FileWatcher;
import net.bananemdnsa.historystages.Config;
import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.HistoryStages;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;

/**
 * Gives every test run the default config and keeps Forge from reloading it halfway through.
 *
 * <p>Tests switch config values for a moment and put them back. Each of those writes goes to the
 * file, and Forge's file watcher reads the file again on its own thread, sometimes only after the
 * value has moved on. That put an old value back in the middle of an unrelated test, or left it in
 * the file for the next run.
 */
@Mod.EventBusSubscriber(modid = HistoryStages.MOD_ID)
public final class GameTestConfig {

    private GameTestConfig() {}

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        if (!(event.getServer() instanceof GameTestServer)) return;

        for (ModConfig config : ConfigTracker.INSTANCE.fileMap().values()) {
            if (config.getModId().equals(HistoryStages.MOD_ID) && config.getConfigData() != null) {
                FileWatcher.defaultInstance().removeWatch(config.getFullPath());
            }
        }
        for (ForgeConfigSpec spec : new ForgeConfigSpec[] {
                Config.VISUAL_SPEC, Config.GAMEPLAY_SPEC, GraphConfig.GRAPH_SPEC}) {
            resetToDefaults(spec.getValues());
        }
    }

    private static void resetToDefaults(UnmodifiableConfig values) {
        for (Object value : values.valueMap().values()) {
            if (value instanceof UnmodifiableConfig section) {
                resetToDefaults(section);
            } else if (value instanceof ForgeConfigSpec.ConfigValue<?> entry) {
                reset(entry);
            }
        }
    }

    private static <T> void reset(ForgeConfigSpec.ConfigValue<T> entry) {
        if (!entry.get().equals(entry.getDefault())) entry.set(entry.getDefault());
    }
}
