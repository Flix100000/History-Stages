package net.bananemdnsa.historystages.client;

import net.bananemdnsa.historystages.client.editor.tab.ClientCategoryEditorSetup;
import net.bananemdnsa.historystages.client.scroll.ScrollPaperColors;
import net.bananemdnsa.historystages.init.ModBlocks;
import net.bananemdnsa.historystages.init.ModItems;
import net.bananemdnsa.historystages.init.ModMenuTypes;
import net.bananemdnsa.historystages.screen.ResearchPedestalScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.gui.screens.MenuScreens;

/**
 * The client half of startup.
 *
 * <p>Runs after the common initializer, which is what the editor registrations depend on: a lock
 * category has to exist before a tab can be attached to it.
 */
@Environment(EnvType.CLIENT)
public class HistoryStagesFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        net.bananemdnsa.historystages.fabric.FabricClientNetworking.register();
        ClientEventSources.register();
        ClientHandlers.register();
        // The client commands are per loader: Fabric's tree has its own source type.
        net.bananemdnsa.historystages.platform.bus.EventBus.register(net.bananemdnsa.historystages.commands.ClientDebugCommand.class);
        net.bananemdnsa.historystages.platform.bus.EventBus.register(net.bananemdnsa.historystages.commands.ClientScreenCommand.class);

        // Which screen belongs to the pedestal's menu. The menu type itself was registered on the
        // common side; only the screen is client business.
        MenuScreens.register(ModMenuTypes.RESEARCH_MENU.get(), ResearchPedestalScreen::new);

        ColorProviderRegistry.ITEM.register(ScrollPaperColors::item,
                ModItems.RESEARCH_SCROLL.get(), ModItems.RESEARCH_SCROLL_OPEN.get());
        ModBlocks.SCROLL_SHELVES.values().forEach(shelf ->
                ColorProviderRegistry.BLOCK.register(ScrollPaperColors::shelf, shelf.get()));

        // The window in which an addon gives its own additions a face in the editor.
        ClientCategoryEditorSetup.run();

        net.bananemdnsa.historystages.client.editor.graph.style.LookReloadListener.register();
    }
}
