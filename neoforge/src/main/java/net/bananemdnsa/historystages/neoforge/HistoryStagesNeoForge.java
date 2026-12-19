package net.bananemdnsa.historystages.neoforge;

import com.mojang.logging.LogUtils;
import net.bananemdnsa.historystages.ConfigHandler;
import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.compat.LockInterceptors;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.config.LegacyConfigMigration;
import net.bananemdnsa.historystages.data.graph.GraphConfigMigration;
import net.bananemdnsa.historystages.events.AutoTriggerEventBridge;
import net.bananemdnsa.historystages.init.ModBlockEntities;
import net.bananemdnsa.historystages.init.ModBlocks;
import net.bananemdnsa.historystages.init.ModCreativeTabs;
import net.bananemdnsa.historystages.init.ModItems;
import net.bananemdnsa.historystages.init.ModMenuTypes;
import net.bananemdnsa.historystages.init.ModRecipes;
import net.bananemdnsa.historystages.neoforge.client.NeoForgeClientSetup;
import net.bananemdnsa.historystages.neoforge.gametest.NeoForgeGameTests;
import net.bananemdnsa.historystages.neoforge.platform.NeoForgePlatform;
import net.bananemdnsa.historystages.platform.AddonRegistrations;
import net.bananemdnsa.historystages.platform.ConfigFiles;
import net.bananemdnsa.historystages.platform.Handlers;
import net.bananemdnsa.historystages.platform.Services;
import net.bananemdnsa.historystages.platform.bus.EventBus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

@Mod(HistoryStages.MOD_ID)
public final class HistoryStagesNeoForge {

    private static final Logger LOGGER = LogUtils.getLogger();

    public HistoryStagesNeoForge(IEventBus modBus) {
        // First: the registers below hand their entries to NeoForge's RegisterEvent on this bus.
        NeoForgePlatform.setModBus(modBus);

        GraphConfigMigration.capture();
        LegacyConfigMigration.capture();

        ModBlocks.register();
        ModItems.register();
        ModBlockEntities.register();
        ModMenuTypes.register();
        ModRecipes.register();
        ModCreativeTabs.register();

        ConfigFiles.loadAll();
        ConfigHandler.setupConfig();
        StageManager.load();

        modBus.addListener(RegisterPayloadHandlersEvent.class, NeoForgeNetworking::register);
        modBus.addListener(RegisterCapabilitiesEvent.class, HistoryStagesNeoForge::registerCapabilities);
        NeoForgeEventSources.register(modBus);
        // Common code reads the server from ServerHolder, which Fabric fills from its lifecycle
        // events. Set before the first datapack load, as NeoForge's own lookup would be.
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerAboutToStartEvent.class,
                event -> net.bananemdnsa.historystages.util.ServerHolder.set(event.getServer()));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStoppedEvent.class,
                event -> net.bananemdnsa.historystages.util.ServerHolder.set(null));

        Handlers.registerCommon();
        EventBus.register(new HistoryStages());
        EventBus.register(new AutoTriggerEventBridge());

        integrate("ftbteams", "FTB Teams",
                net.bananemdnsa.historystages.compat.ftbteams.FTBTeamsIntegration::init);
        // Common setup runs on parallel workers; the registration window fires events into every
        // addon and must run on the main thread, after every mod has been constructed.
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(() -> {
            AddonRegistrations.run();
            optionalIntegrations();
            LockInterceptors.init();
        }));

        if (Services.isClient()) {
            NeoForgeClientSetup.register(modBus);
        }
        if (!FMLEnvironment.production) {
            NeoForgeGameTests.register(modBus);
        }
    }

    private static void optionalIntegrations() {
        integrate("ftbquests", "FTB Quests",
                net.bananemdnsa.historystages.compat.ftbquests.FTBQuestsIntegration::init);
        integrate("curios", "Curios", () -> NeoForge.EVENT_BUS.register(
                net.bananemdnsa.historystages.events.lock.CuriosEquipLockHandler.class));
        integrate("accessories", "Accessories",
                net.bananemdnsa.historystages.events.lock.AccessoriesEquipLockHandler::register);
        // Script bridges. Both mods find their own entry point (KubeJS through kubejs.plugins.txt,
        // CraftTweaker by scanning for @ZenRegister); only the wiring to the stage events is here.
        integrate("kubejs", "KubeJS", () ->
                net.bananemdnsa.historystages.compat.kubejs.StageEventForwarder.register(NeoForge.EVENT_BUS));
        integrate("crafttweaker", "CraftTweaker", () ->
                net.bananemdnsa.historystages.compat.crafttweaker.CTScriptReloadHook.register(NeoForge.EVENT_BUS));
    }

    private static void integrate(String modId, String name, Runnable setup) {
        if (!Services.isModLoaded(modId)) {
            return;
        }
        try {
            setup.run();
            LOGGER.info("[HistoryStages] {} integration loaded.", name);
        } catch (Exception e) {
            LOGGER.error("[HistoryStages] Failed to load the {} integration.", name, e);
        }
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.RESEARCH_PEDESTAL_BE.get(),
                (pedestal, side) -> new PedestalItemHandler(pedestal.getItemHandler()));
    }
}
